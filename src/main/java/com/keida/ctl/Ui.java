package com.keida.ctl;

import java.awt.Component;
import java.awt.Dimension;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.function.BiConsumer;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;

/** Shared sidebar component setup. */
final class Ui {
    private Ui(){}
    static void column(JComponent c){c.setLayout(new BoxLayout(c,BoxLayout.Y_AXIS));}
    /** Full width, limited height. */
    static void height(JComponent c,int most){c.setMaximumSize(new Dimension(Integer.MAX_VALUE,most));}
    static void readOnly(JTextArea text){text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(true);}
    static JLabel label(String text,java.awt.Color color){var l=new JLabel(text);l.setForeground(color);return l;}
    static void alignLeft(java.awt.Container panel){for(var c:panel.getComponents())if(c instanceof JComponent)((JComponent)c).setAlignmentX(Component.LEFT_ALIGNMENT);}
    /** Fill a panel with the winners of a finished whole-kit comparison. */
    static <W> void comparison(javax.swing.JPanel results,SwingWorker<WholeKitWinners<W>,?> task,String advice,String scope,boolean prayer,BiConsumer<String,Optional<W>> add){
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
