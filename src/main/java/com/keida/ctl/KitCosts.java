package com.keida.ctl;

import com.keida.ctl.TrainingEconomics.Order;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.BiConsumer;
import javax.swing.*;

/** The "Compare kit costs" tool: a button with its options, and up to four winners. W is a winner. */
final class KitCosts<W> {
    final JButton button=new JButton("Compare kit costs");
    final JPanel results=new JPanel();
    private final JComponent[] options;
    private final SearchWorkerSlot<WholeKitWinners<W>> worker=new SearchWorkerSlot<>();

    KitCosts(String style,String tip,Runnable compare,JComponent... options){
        this.options=options;
        button.setName(style+" economic comparison");button.setToolTipText(tip);button.addActionListener(e->compare.run());
        results.setName(style+" economic results");Ui.column(results);show(false);
    }
    boolean active(){return worker.active();}
    void show(boolean possible){button.setVisible(possible);for(var option:options)option.setVisible(possible);}
    private void enable(boolean on){button.setEnabled(on);for(var option:options)option.setEnabled(on);}
    void clear(){worker.cancel();results.removeAll();refresh();enable(true);}
    private void refresh(){results.revalidate();results.repaint();}
    void compare(Callable<WholeKitWinners<W>> search,String advice,String scope,boolean prayer,BiConsumer<String,W> add){
        clear();enable(false);results.add(new JLabel("Comparing whole kits…"));refresh();
        worker.start(search,()->{enable(true);results.removeAll();refresh();},found->{
            if(!found.complete)results.add(new JLabel("<html>Comparison stopped: "+found.limitReason+advice+"</html>"));
            else if(found.empty)results.add(new JLabel("No supported positive-XP kits."));
            else{
                results.add(new JLabel("<html><b>Best eligible modeled kits</b><br>"+scope+"</html>"));
                var titles=new String[]{"Maximum XP","Lowest known GP/hr","Lowest known GP/1m XP","Longest prayer duration"};
                for(int i=0;i<(prayer?4:3);i++){
                    var winner=i<3?found.best(Order.values()[i]):found.longestPrayer();String title=titles[i];
                    winner.ifPresentOrElse(w->add.accept(title,w),()->results.add(new JLabel(title+": unavailable")));
                }
            }
        },ex->results.add(new JLabel("Comparison failed.")));
    }
    /** One winner. Clicking it shows the kit. minutes is how long prayer lasts, NaN to leave it out. */
    void add(String title,String weapon,double xp,String attack,double upkeep,String unverified,long cost,double minutes,Runnable preview){
        String supplies=Double.isFinite(upkeep)?String.format(Locale.US,"%,.0f GP/hr · %,.0f GP/1m XP",upkeep,TrainingEconomics.costPerMillion(xp,upkeep)):"Supply price unavailable";
        var kit=new JButton(String.format(Locale.US,"<html><b>%s</b><br>%s · %,.0f XP/hr<br>%s<br>%s%s<br>%,d GP equipment%s</html>",title,weapon,xp,attack,supplies,
            unverified.isEmpty()?"":"<br>Unverified: "+unverified,cost,Double.isFinite(minutes)?String.format(Locale.US," · %.1f min prayer",minutes):""));
        kit.setHorizontalAlignment(SwingConstants.LEFT);kit.setToolTipText("Preview only; no equipment or gameplay actions.");
        kit.addActionListener(e->preview.run());results.add(kit);
    }
}
