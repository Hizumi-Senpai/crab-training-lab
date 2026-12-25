package com.keida.ctl;

import java.awt.*;
import java.awt.event.*;
import java.util.*;
import javax.swing.*;

/** Search frozen owned/direct-price gear. Ready quantities are explicit scenario
 * inputs, scoped to individual equipped item IDs for internal pools. */
final class AfkGearDialog {
    interface Calculate {AfkGearSearch.Result run(AfkTraining.Inputs inputs,double target,long budget);}
    private AfkGearDialog(){}
    static void open(Component parent,int prayer,EquipmentSnapshot snapshot,Calculate calculate){
        var panel=new JPanel();panel.setLayout(new BoxLayout(panel,BoxLayout.Y_AXIS));
        panel.add(new JLabel("<html><b>Experimental: search AFK equipment</b><br>"+snapshot.bankLabel()+"<br>Currently legal gear, selected attack/spell filters, enabled boosts or off.<br>Optional direct GE equipment only; no crafting, resale or supply purchases.<br>Unknown ready supplies exclude affected profiles.<br>All health/durability limits are assumptions for every candidate.<br>Modeled mechanics only; unverified effects may change results.</html>"));
        var reset=new JSpinner(new SpinnerNumberModel(10.0,0.0,10.0,.5));
        var points=new JSpinner(new SpinnerNumberModel(Math.max(-1,prayer),-1,99,1));
        var target=new JSpinner(new SpinnerNumberModel(5.0,.5,10.0,.5));
        var other=new JSpinner(new SpinnerNumberModel(10.0,0.0,10.0,.5));
        var budget=new JSpinner(new SpinnerNumberModel(0L,0L,100_000_000_000L,100_000L));
        panel.add(new JLabel("Equipment GP budget (0 = owned only; supplies separate)"));panel.add(budget);
        var confirmed=new JCheckBox("Confirmed other limit for every candidate");
        panel.add(new JLabel("Minutes until crab relocation (assumed)"));panel.add(reset);
        panel.add(new JLabel("Starting Prayer points"));panel.add(points);
        panel.add(new JLabel("Desired uninterrupted minutes"));panel.add(target);
        panel.add(new JLabel("Health / durability / other limit in minutes"));panel.add(other);panel.add(confirmed);
        panel.add(new JLabel("<html>Ready quantities, one per line: item:882=1000 for arrows,<br>pool:weapon:11905=200 for trident casts.<br>Also pool:darts:weaponID:dartID, pool:scales:ID,<br>pool:tome:ID, pool:quiver:ID, pool:crystal:ID.<br>Leave unknowns blank. No bank, recovery or hidden charge credit.</html>"));
        var ready=new JTextArea(5,32);panel.add(new JScrollPane(ready));
        var hint=new JTextArea(observed(snapshot),4,32);hint.setEditable(false);hint.setLineWrap(true);hint.setWrapStyleWord(true);
        panel.add(new JLabel("Observed quantities (reference only; enter what will be ready)"));panel.add(new JScrollPane(hint));
        var scroll=new JScrollPane(panel);scroll.setPreferredSize(new Dimension(460,580));
        if(SessionDialogs.confirm(parent,scroll,"AFK gear search",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)!=JOptionPane.OK_OPTION)return;
        final Map<String,Long> values;
        try{values=parse(ready.getText());}catch(IllegalArgumentException ex){JOptionPane.showMessageDialog(parent,"Invalid or duplicate ready quantity. Check the item/pool examples, including dart type.");return;}
        var in=new AfkTraining.Inputs(((Number)reset.getValue()).doubleValue(),((Number)points.getValue()).intValue(),
            ((Number)other.getValue()).doubleValue(),confirmed.isSelected(),values);
        double goal=((Number)target.getValue()).doubleValue();long cap=((Number)budget.getValue()).longValue();
        var dialog=new JDialog(SwingUtilities.getWindowAncestor(parent),"AFK gear search",Dialog.ModalityType.APPLICATION_MODAL);
        var text=new JTextArea("Evaluating bounded equipment combinations…",18,48);
        text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(true);
        var close=new JButton("Close");dialog.add(new JScrollPane(text),BorderLayout.CENTER);dialog.add(close,BorderLayout.SOUTH);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        var worker=new SwingWorker<AfkGearSearch.Result,Void>(){
            protected AfkGearSearch.Result doInBackground(){return calculate.run(in,goal,cap);}
            protected void done(){
                if(!dialog.isDisplayable())return;
                try{text.setText(describe(get()));text.setCaretPosition(0);}
                catch(java.util.concurrent.CancellationException ex){text.setText("Cancelled.");}
                catch(InterruptedException ex){Thread.currentThread().interrupt();text.setText("Interrupted.");}
                catch(java.util.concurrent.ExecutionException ex){text.setText("Search failed; check scenario inputs.");}
            }
        };
        close.addActionListener(e->dialog.dispose());
        dialog.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){worker.cancel(true);}});
        dialog.pack();dialog.setLocationRelativeTo(parent);worker.execute();SessionDialogs.show(parent,dialog,()->worker.cancel(true));
    }
    static String observed(EquipmentSnapshot snap){
        var lines=new ArrayList<String>();
        if(snap.carriedSuppliesKnown){
            var ids=new TreeSet<>(snap.carriedSupplies.keySet());
            for(int id:ids){
                var item=OtherStyleOptimizer.ITEMS.get(id);
                if(OtherStyleOptimizer.SUPPLIES.contains(id)||item!=null&&item.gear.getSlot()==com.bestdps.data.GearSlot.AMMO)
                    lines.add("Carried item:"+id+"="+snap.carriedSupplies.get(id));
            }
        }
        if(snap.observations.pouchKnown)new TreeMap<>(snap.observations.pouch).forEach((id,n)->lines.add("Pouch item:"+id+"="+n));
        if(snap.observations.quiverKnown)new TreeMap<>(snap.observations.quiver).forEach((id,n)->lines.add("Quiver item:"+id+"="+n));
        return lines.isEmpty()?"No relevant observed quantities.":String.join("\n",lines);
    }
    static Map<String,Long> parse(String text){
        var out=new TreeMap<String,Long>();
        for(var row:text.split("\\R")){
            if(row.isBlank())continue;
            String[] pair=row.trim().split("=",-1);
            if(pair.length!=2||!pair[0].trim().matches("(item:[1-9][0-9]*|pool:(weapon|scales|tome|quiver|crystal):[1-9][0-9]*|pool:darts:[1-9][0-9]*:[1-9][0-9]*)"))
                throw new IllegalArgumentException("invalid key");
            long count=Long.parseLong(pair[1].trim());
            if(count<0||count>100_000_000||out.putIfAbsent(pair[0].trim(),count)!=null)throw new IllegalArgumentException("invalid quantity");
        }
        return Map.copyOf(out);
    }
    static String describe(AfkGearSearch.Result r){
        if(!r.complete)return "Search limit reached ("+r.visited+" visits). No optimal setup claimed. Narrow the budget, selected spell or ammo, or use the same-kit preview.";
        var b=new StringBuilder("Experimental modeled comparison; not a guaranteed window.\n"+r.scored+" profiles evaluated; "+r.unknown+" excluded due to unknown limits.\n\n");
        append(b,"Fastest meeting requested window",r.fastest);append(b,"Longest modeled window",r.longest);
        return b.toString();
    }
    private static void append(StringBuilder b,String label,AfkTraining.Result r){
        b.append(label).append("\n");
        if(r==null)b.append("No fully specified positive-XP profile qualifies.\n\n");
        else b.append(r.profile.label).append(String.format(Locale.US,"\n%,.0f active XP/hr · %.2f min · %,.0f XP/window\n",r.profile.xp,r.minutes,r.xpPerWindow()))
            .append("First limit: ").append(String.join(", ",r.limiting)).append("\n");
        if(r!=null)for(String note:r.profile.ledger.caveats())if(note.startsWith("Unverified:"))b.append(note).append("\n");
        b.append("\n");
    }
}
