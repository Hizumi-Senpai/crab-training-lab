package com.keida.ctl;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.event.ChangeListener;

/** Explicit scenario, never a live timer or game interaction. */
final class AfkDialog {
    private AfkDialog(){}
    static void open(Component parent,List<AfkTraining.Profile> profiles,EquipmentSnapshot snapshot,int prayer){
        if(profiles.isEmpty()){JOptionPane.showMessageDialog(parent,"No legal modeled setup for this scenario.");return;}
        var panel=new JPanel();Ui.column(panel);
        panel.add(new JLabel(Text.of("experimental-compare-interruption")));
        var reset=Ui.ask(panel,"Assumed minutes until crab relocation",Ui.decimal(10,0,10,.5));
        var points=Ui.ask(panel,Text.of("starting-prayer-points"),new JSpinner(new SpinnerNumberModel(Math.max(-1,prayer),-1,99,1)));
        var target=Ui.ask(panel,"Desired uninterrupted minutes",Ui.decimal(5,0,10,.5));
        var confirmed=new JCheckBox("I have checked health, durability and other limits");panel.add(confirmed);
        var other=Ui.ask(panel,"Minutes until other intervention (enter estimate)",Ui.decimal(10,0,10,.5));
        var inputs=new LinkedHashMap<String,JSpinner>();
        for(var profile:profiles)for(var line:profile.ledger.readyLines()){
            if(inputs.containsKey(line.key))continue;
            // A carried stack may not be what's equipped, so the player confirms it.
            long observed=line.physical?snapshot.carriedCount(line.itemId):-1;
            var spin=Ui.whole(-1L,-1L,100_000_000L,1L);
            panel.add(new JLabel(line.label+" · ready quantity (-1 unknown)"));
            if(observed>=0)panel.add(new JLabel("Carried observed: "+observed+" (enter usable amount)"));
            panel.add(spin);inputs.put(line.key,spin);
        }
        var output=new JTextArea(12,36);Ui.readOnly(output);
        panel.add(new JScrollPane(output));
        Runnable refresh=()->{
            var quantities=new HashMap<String,Long>();inputs.forEach((key,spin)->quantities.put(key,Ui.amount(spin)));
            var in=new AfkTraining.Inputs(Ui.number(reset),Ui.integer(points),Ui.number(other),confirmed.isSelected(),quantities);
            var results=new ArrayList<AfkTraining.Result>();profiles.forEach(p->results.add(AfkTraining.evaluate(p,in)));
            output.setText(describe(results,Ui.number(target)));output.setCaretPosition(0);
        };
        ChangeListener change=e->refresh.run();
        for(var spin:List.of(reset,points,target,other))spin.addChangeListener(change);
        inputs.values().forEach(spin->spin.addChangeListener(change));confirmed.addActionListener(e->refresh.run());
        refresh.run();var scroll=new JScrollPane(panel);scroll.setPreferredSize(new Dimension(460,580));
        SessionDialogs.message(parent,scroll,"AFK scenario preview",JOptionPane.PLAIN_MESSAGE);
    }
    static String describe(List<AfkTraining.Result> results,double target){
        var b=new StringBuilder();
        var best=AfkTraining.fastestMeeting(results,target);
        b.append(best.isPresent()?"Fastest meeting entered window: "+best.get().profile.label:
            "No fully specified profile meets the entered window.").append("\n\n");
        AfkTraining.longest(results).ifPresent(r->b.append(String.format(Locale.US,"Longest modeled window: %s · %.2f min\n\n",r.profile.label,r.minutes)));
        for(var r:results){
            b.append(r.profile.label).append(String.format(Locale.US," · %,.0f active XP/hr\n",r.profile.xp));
            b.append(String.format(Locale.US,"Modeled %s %.2f min · %,.0f XP/window\n",
                r.unknown.isEmpty()?"window":"known upper limit",r.minutes,r.xpPerWindow()));
            b.append("First modeled limit: ").append(String.join(", ",r.limiting)).append("\n");
            if(!r.unknown.isEmpty())b.append("Unknown: ").append(String.join(", ",r.unknown)).append("\n");
            for(String note:r.profile.ledger.caveats())if(note.startsWith("Unverified:"))b.append(note).append("\n");
            b.append("\n");
        }
        return b.toString();
    }
}
