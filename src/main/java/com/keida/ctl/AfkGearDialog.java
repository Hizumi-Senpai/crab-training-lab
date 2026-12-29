package com.keida.ctl;

import com.keida.ctl.AfkGearSearch.Result;
import java.awt.Component;
import java.util.*;
import javax.swing.*;

/** Finds owned or directly priced gear for longer AFK time, with the supplies the player says are ready. */
final class AfkGearDialog {
    interface Calculate {Result run(AfkTraining.Inputs inputs,double target,long budget);}
    private AfkGearDialog(){}
    static void open(Component parent,int prayer,EquipmentSnapshot snapshot,Calculate calculate){
        var panel=new JPanel();Ui.column(panel);
        panel.add(new JLabel(Text.of("experimental-search-afk")+snapshot.bankLabel()+Text.of("currently-legal-gear")));
        var budget=Ui.ask(panel,Text.of("equipment-gp-budget"),Ui.whole(0L,0L,100_000_000_000L,100_000L));
        var reset=Ui.ask(panel,"Minutes until crab relocation (assumed)",Ui.decimal(10,0,10,.5));
        var points=Ui.ask(panel,"Starting Prayer points",new JSpinner(new SpinnerNumberModel(Math.max(-1,prayer),-1,99,1)));
        var target=Ui.ask(panel,"Desired uninterrupted minutes",Ui.decimal(5,.5,10,.5));
        var other=Ui.ask(panel,"Health / durability / other limit in minutes",Ui.decimal(10,0,10,.5));
        var confirmed=new JCheckBox("Confirmed other limit for every candidate");panel.add(confirmed);
        var ready=new JTextArea(5,32);Ui.ask(panel,Text.of("ready-quantities-one"),new JScrollPane(ready));
        var hint=new JTextArea(observed(snapshot),4,32);Ui.readOnly(hint);Ui.ask(panel,Text.of("observed-quantities-reference"),new JScrollPane(hint));
        if(!SessionDialogs.ask(parent,panel,"AFK gear search",460,580))return;
        final Map<String,Long> values;
        try{values=parse(ready.getText());}catch(IllegalArgumentException ex){JOptionPane.showMessageDialog(parent,Text.of("invalid-or-duplicate"));return;}
        var in=new AfkTraining.Inputs(Ui.number(reset),Ui.integer(points),Ui.number(other),confirmed.isSelected(),values);
        double goal=Ui.number(target);long cap=Ui.amount(budget);
        SessionDialogs.results(parent,"AFK gear search","Evaluating bounded equipment combinations…","Search failed; check scenario inputs.",()->describe(calculate.run(in,goal,cap)));
    }
    static String observed(EquipmentSnapshot snap){
        var lines=new ArrayList<String>();
        if(snap.carriedSuppliesKnown){
            var ids=new TreeSet<>(snap.carriedSupplies.keySet());
            for(int id:ids){
                var item=OtherStyleOptimizer.ITEMS.get(id);
                if(OtherStyleOptimizer.SUPPLIES.contains(id)||item!=null&&item.slot==com.bestdps.data.GearSlot.AMMO)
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
    static String describe(Result r){
        if(!r.complete)return "Search limit reached ("+r.visited+Text.of("visits-no-optimal");
        var b=new StringBuilder("Experimental modeled comparison; not a guaranteed window.\n"+r.scored+" profiles evaluated; "+r.unknown+" excluded due to unknown limits.\n\n");
        append(b,"Fastest meeting requested window",r.fastest);append(b,"Longest modeled window",r.longest);
        return b.toString();
    }
    private static void append(StringBuilder b,String label,AfkTraining.Result r){
        b.append(label).append("\n");
        if(r==null)b.append(Text.of("no-fully-specified"));
        else b.append(r.profile.label).append(String.format(Locale.US,"\n%,.0f active XP/hr · %.2f min · %,.0f XP/window\n",r.profile.xp,r.minutes,r.xpPerWindow()))
            .append("First limit: ").append(String.join(", ",r.limiting)).append("\n");
        if(r!=null)for(String note:r.profile.ledger.caveats())if(note.startsWith("Unverified:"))b.append(note).append("\n");
        b.append("\n");
    }
}
