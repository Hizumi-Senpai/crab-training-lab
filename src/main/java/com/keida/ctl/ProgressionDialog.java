package com.keida.ctl;

import com.keida.ctl.ProgressionPreview.Result;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import javax.swing.*;

/** Opt-in snapshot preview, with a cancellable worker and bounded result.
 * The dialog is advisory and has no access to game input or trade actions.
 */
final class ProgressionDialog {
    interface Calculate {Result run(long cash,boolean buy,boolean credit,boolean sell,Map<Integer,Double> loaded);}
    private ProgressionDialog(){}
    static void open(Component parent,int xp,int target,long suggestedCash,String source,Calculate calculation){
        var input=new JPanel();input.setLayout(new BoxLayout(input,BoxLayout.Y_AXIS));
        var cash=new JSpinner(new SpinnerNumberModel(Math.max(0,Math.min(100_000_000_000L,suggestedCash)),0L,100_000_000_000L,100_000L));
        var buy=new JCheckBox("Include known purchases and supported recipes");
        var credit=new JCheckBox("Credit observed carried supplies");
        var sell=new JCheckBox("Allow modeled resale of unused gear (after GE fee)");
        sell.setEnabled(false);buy.addActionListener(e->{sell.setEnabled(buy.isSelected());if(!buy.isSelected())sell.setSelected(false);});
        input.add(new JLabel("Level "+LevelProjection.levelForXp(xp)+" → "+target+" · "+source));
        input.add(new JLabel("Total available GP (gear AND expected supplies)"));input.add(cash);input.add(buy);input.add(credit);input.add(sell);
        input.add(new JLabel(Text.of("experimental-snapshot-only")));
        var loaded=new JTextArea(3,32);
        input.add(new JLabel(Text.of("optional-prepaid-loaded")));
        input.add(new JScrollPane(loaded));
        var scroll=new JScrollPane(input);scroll.setPreferredSize(new Dimension(540,440));
        if(SessionDialogs.confirm(parent,scroll,"Training progression preview",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)!=JOptionPane.OK_OPTION)return;
                final Map<Integer,Double> charges;
        try{charges=PrepaidCharges.parse(loaded.getText());}
        catch(IllegalArgumentException ex){JOptionPane.showMessageDialog(parent,"Unsupported, duplicate or invalid charge entry.");return;}
        long budget=((Number)cash.getValue()).longValue();boolean purchases=buy.isSelected(),carried=credit.isSelected(),resale=sell.isSelected();
        var dialog=new JDialog(SwingUtilities.getWindowAncestor(parent),"Training progression preview",Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        var text=new JTextArea("Calculating modeled routes…",18,52);text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(true);
        var button=new JButton("Close");
        dialog.add(new JScrollPane(text),BorderLayout.CENTER);dialog.add(button,BorderLayout.SOUTH);
        var worker=new SwingWorker<Result,Void>(){
            protected Result doInBackground(){return calculation.run(budget,purchases,carried,resale,charges);}
            protected void done(){
                if(!dialog.isDisplayable())return;
                try{text.setText(describe(get()));text.setCaretPosition(0);}
                catch(java.util.concurrent.CancellationException e){text.setText("Cancelled.");}
                catch(InterruptedException e){Thread.currentThread().interrupt();text.setText("Interrupted.");}
                catch(java.util.concurrent.ExecutionException e){text.setText(Text.of("unable-calculate-check"));}
            }
        };
        button.addActionListener(e->dialog.dispose());
        dialog.addWindowListener(new WindowAdapter(){@Override public void windowClosed(WindowEvent e){worker.cancel(true);}});
        dialog.pack();dialog.setLocationRelativeTo(parent);worker.execute();SessionDialogs.show(parent,dialog,()->worker.cancel(true));
    }
    static String describe(Result result){
        var b=new StringBuilder(Text.of("experimental-snapshot-preview"));
        if(!result.catalog.complete)return b.append(Text.of("candidate-limit-reached")).toString();
        b.append(result.catalog.kits.size()).append(" modeled candidate setups\n");
        var route=result.route;
        if(route==null||route.status==ProgressionSearch.Status.LIMIT)return b.append("Route limit reached"+(route==null?"":": "+route.limitReason)+". No optimal route claimed.").toString();
        if(route.excludedUnknown)b.append(Text.of("some-alternatives-were"));
        var best=route.fastest();
        if(best.isEmpty())return b.append("No affordable supported route under these assumptions.").toString();
        var r=best.get();
        b.append(String.format(Locale.US,"Fastest within this modeled pool: %.2f hours · %,.0f GP remaining\n\n",r.hours,r.cash));
        for(int start=0;start<r.steps.size();){
            var first=r.steps.get(start);int end=start+1;double hours=first.hours,spend=first.spend,acquisition=first.acquisition;
            while(end<r.steps.size()&&r.steps.get(end).kit.equals(first.kit)&&r.steps.get(end).bought.isEmpty()&&r.steps.get(end).sold.isEmpty()&&first.supplyRecipe.isEmpty()&&r.steps.get(end).supplyRecipe.isEmpty()){
                var s=r.steps.get(end++);hours+=s.hours;spend+=s.spend;acquisition+=s.acquisition;
            }
            b.append("Level ").append(first.fromLevel).append(" → ").append(r.steps.get(end-1).fromLevel+1).append("\n");
            b.append(friendly(first.kit)).append("\n");
            if(!first.bought.isEmpty()){
                var names=new ArrayList<String>();
                for(int id:new TreeSet<>(first.bought))names.add(name(id));
                b.append("Acquire: ").append(String.join(", ",names)).append("\n");
                first.acquisitions.forEach((id,label)->b.append("  ").append(name(id)).append(": ").append(label).append("\n"));
            }
            if(!first.sold.isEmpty()){
                var names=new ArrayList<String>();
                for(int id:new TreeSet<>(first.sold))names.add(name(id));
                b.append("Sell (assumed): ").append(String.join(", ",names)).append(String.format(Locale.US," · %,.0f GP net",first.proceeds)).append("\n");
            }
            if(!first.supplyRecipe.isEmpty())b.append(first.supplyRecipe).append("\n");
            b.append(String.format(Locale.US,"%.2f h · %,.0f GP gear · %,.0f GP supplies\n\n",hours,acquisition,spend));
            start=end;
        }
        if(!r.loaded.isEmpty()){
            b.append("Remaining prepaid charges (expected):\n");
            new TreeMap<>(r.loaded).forEach((id,n)->b.append(PrepaidCharges.progress(id)?name(PrepaidCharges.owner(id))+" / passive progress (attacks)":id<0?name(PrepaidCharges.owner(id))+" / "+name(PrepaidCharges.material(id)):name(id)).append(String.format(Locale.US,": %,.2f\n",n)));
        }
        var materials=new TreeMap<Integer,Double>();
        for(int id:new int[]{31111,560,562,23959,23956,4207,25859,23962})
            if(r.stock.getOrDefault(id,0.0)>0)materials.put(id,r.stock.get(id));
        if(!materials.isEmpty()){
            b.append("Remaining credited recipe materials (expected):\n");
            materials.forEach((id,n)->b.append(materialName(id)).append(String.format(Locale.US,": %,.2f\n",n)));
        }
        return b.toString();
    }
    private static String materialName(int id){
        switch(id){
            case 31111:return "Demon tears";
            case 560:return "Death runes";
            case 562:return "Chaos runes";
            case 23959:return "Enhanced crystal teleport seeds";
            case 23956:return "Crystal armour seeds";
            case 4207:return "Crystal weapon seeds";
            case 25859:return "Enhanced crystal weapon seeds";
            case 23962:return "Crystal shards";
            default:return name(id);
        }
    }
    private static String name(int id){
        var item=OtherStyleOptimizer.ITEMS.get(id);return item!=null?item.gear.getName():GearCatalog.ITEMS.containsKey(id)?GearCatalog.ITEMS.get(id).name:Integer.toString(id);
    }
    private static String friendly(String kit){
        // Generator identifiers encode actual slot IDs; preserve spell/stance.
        var matcher=java.util.regex.Pattern.compile("([A-Z]+)=([0-9]+)").matcher(kit);
        var b=new StringBuilder();
        while(matcher.find()){
            if(b.length()>0)b.append(", ");
            b.append(name(Integer.parseInt(matcher.group(2))));
        }
        int close=kit.indexOf('}');
        if(close>=0)b.append(" · ").append(kit.substring(close+1).trim().replace("null ","").replace('_',' '));
        return b.length()==0?kit:b.toString();
    }
}
