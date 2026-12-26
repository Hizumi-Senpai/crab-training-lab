package com.keida.ctl;

import java.awt.Component;
import java.awt.Dimension;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.function.BiConsumer;
import javax.swing.*;

/** Shared sidebar component setup. */
final class Ui {
    private Ui(){}
    static void column(JComponent c){c.setLayout(new BoxLayout(c,BoxLayout.Y_AXIS));}
    /** Full width, limited height. */
    static void height(JComponent c,int most){c.setMaximumSize(new Dimension(Integer.MAX_VALUE,most));}
    static void readOnly(JTextArea text){text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(true);}
    static JLabel label(String text,java.awt.Color color){var l=new JLabel(text);l.setForeground(color);return l;}
    /** What the gear borders mean. Two rows, since four names do not fit side by side. */
    static JPanel legend(String unknown){
        var keys=new JPanel(new java.awt.GridLayout(2,2,4,0));
        keys.add(label("Owned",EquipmentGrid.OWNED));keys.add(label("Buy / charge",EquipmentGrid.PURCHASE));
        keys.add(label(unknown,EquipmentGrid.UNKNOWN));keys.add(label("Locked",EquipmentGrid.LOCKED));
        for(var key:keys.getComponents())((JLabel)key).setHorizontalAlignment(JLabel.CENTER);
        keys.setBorder(BorderFactory.createEmptyBorder(2,0,3,0));height(keys,42);
        return keys;
    }
    /** Every row of a column and of the columns inside it. One centred row would push the others aside. */
    static void alignLeft(java.awt.Container panel){
        for(var c:panel.getComponents())if(c instanceof JComponent){
            var row=(JComponent)c;row.setAlignmentX(Component.LEFT_ALIGNMENT);
            if(row.getLayout() instanceof BoxLayout)alignLeft(row);
        }
    }
    /** Fill a panel with the winners of a finished whole-kit comparison. */
    static <W> void comparison(JPanel results,SwingWorker<WholeKitWinners<W>,?> task,String advice,String scope,boolean prayer,BiConsumer<String,Optional<W>> add){
        try{
            var result=task.get();
            if(!result.complete)results.add(new JLabel("<html>Comparison stopped: "+result.limitReason+advice+"</html>"));
            else if(result.empty)results.add(new JLabel("No supported positive-XP kits."));
            else{
                results.add(new JLabel("<html><b>Best eligible modeled kits</b><br>"+scope+"</html>"));
                add.accept("Maximum XP",result.best(TrainingEconomics.Order.XP));
                add.accept("Lowest known GP/hr",result.best(TrainingEconomics.Order.UPKEEP));
                add.accept("Lowest known GP/1m XP",result.best(TrainingEconomics.Order.GP_PER_XP));
                if(prayer)add.accept("Longest prayer duration",result.longestPrayer());
            }
        }catch(CancellationException|InterruptedException|ExecutionException ex){results.add(new JLabel(problem(ex,"Comparison failed.")));}
        results.revalidate();results.repaint();
    }
    /** What to show when a search did not finish. */
    static String problem(Exception ex,String failed){
        if(ex instanceof InterruptedException){Thread.currentThread().interrupt();return "Interrupted.";}
        return ex instanceof CancellationException?"Cancelled.":failed;
    }
}
