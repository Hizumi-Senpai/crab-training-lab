package com.keida.ctl;

import java.awt.*;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.function.BiConsumer;
import javax.swing.*;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;

/** Shared sidebar component setup. */
final class Ui {
    private Ui(){}
    static void column(JComponent c){c.setLayout(new BoxLayout(c,BoxLayout.Y_AXIS));}
    /** Full width, limited height. */
    static void height(JComponent c,int most){c.setMaximumSize(new Dimension(Integer.MAX_VALUE,most));}
    static void readOnly(JTextArea text){text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(true);}
    static JLabel label(String text,java.awt.Color color){var l=new JLabel(text);l.setForeground(color);return l;}
    /** For GP and other large amounts. Plain long arguments would select the decimal model, whose arrows reject whole numbers. */
    static JSpinner whole(long value,long least,long most,long step){return new JSpinner(new SpinnerNumberModel(Long.valueOf(value),Long.valueOf(least),Long.valueOf(most),Long.valueOf(step)));}
    /** A button that appears only when its action is possible. */
    static void tool(JButton b,String name,Runnable action){b.setName(name);b.setVisible(false);b.addActionListener(e->action.run());}
    /** A folded part of the sidebar. The title says whether it opens or closes. */
    static JToggleButton section(String title,JComponent body){
        var b=new JToggleButton("+ "+title);b.setName(title);b.setHorizontalAlignment(JButton.LEFT);height(b,30);body.setVisible(false);
        b.addItemListener(e->{body.setVisible(b.isSelected());b.setText((b.isSelected()?"– ":"+ ")+title);body.revalidate();});
        return b;
    }
    /** The item's picture instead of a name, once it has loaded. Without pictures the name stays. */
    static void icon(JButton b,ItemManager images,int id){
        if(images==null)return;
        var image=images.getImage(id);var icon=new ImageIcon(image);
        b.setText("");b.setIcon(icon);b.setDisabledIcon(icon);image.onLoaded(()->SwingUtilities.invokeLater(b::repaint));
    }
    /** One alternative for a slot. In the worn view it can only be previewed. */
    static JPanel card(ItemManager images,int id,String name,double gain,String details,boolean worn,Runnable use){
        var card=new JPanel(new BorderLayout(4,0));card.setBackground(ColorScheme.DARKER_GRAY_COLOR);card.setBorder(BorderFactory.createEmptyBorder(3,3,3,3));
        if(images!=null){var icon=new JLabel();images.getImage(id).addTo(icon);card.add(icon,BorderLayout.WEST);}
        var button=new JButton(worn?"Try":"Use");button.setName("Use "+id);button.setMargin(new Insets(0,8,0,8));
        button.setToolTipText(Text.of("use-item"));button.addActionListener(e->use.run());
        var row=new JPanel(new BorderLayout());row.setOpaque(false);row.add(button,BorderLayout.EAST);
        row.add(label(String.format(Locale.US,"%+,.0f XP/hr",gain),gain>1e-7?EquipmentGrid.OWNED:gain< -1e-7?EquipmentGrid.LOCKED:EquipmentGrid.UNKNOWN),BorderLayout.WEST);
        var text=new JPanel(new BorderLayout());text.setOpaque(false);card.add(text,BorderLayout.CENTER);
        text.add(new JLabel("<html><body width=160><b>"+name+"</b></body></html>"),BorderLayout.NORTH);text.add(row,BorderLayout.CENTER);
        text.add(new JLabel("<html><body width=160>"+details+"</body></html>"),BorderLayout.SOUTH);
        height(card,card.getPreferredSize().height);return card;
    }
    /** XP gained, time saved and cost next to each other. */
    static String tiles(double gain,double hours,double cost){
        String good="#8fd397",bad="#d98585";
        return "<html><table width=211 cellspacing=2 cellpadding=4><tr>"+tile(gain<0?bad:good,String.format(Locale.US,"%+,.0f",gain),"XP/hr")
            +tile(hours<0?bad:good,Double.isFinite(hours)?String.format(Locale.US,"%.1f",Math.abs(hours)):"—",hours<0?"hrs lost":"hrs saved")
            +tile("#e2b85e",BudgetScale.compact(cost),"GP cost")+"</tr></table>";
    }
    private static String tile(String color,String value,String label){
        return "<td bgcolor=#1e1e1e align=center width=33%><font color="+color+"><b>"+value+"</b></font><br>"+label+"</td>";
    }
    /** Explains the only gear borders that need attention. */
    static String attention(int buy,int locked,boolean hint){
        String text=buy>0?"<font color=#d5a64b>"+buy+" to buy</font>":"";
        if(locked>0)text+=(buy>0?" · ":"")+"<font color=#d98585>"+locked+" not usable yet</font>";
        return text+(hint?(text.isEmpty()?"":"<br>")+"<font color=#e2b85e>Glowing: click for a better one</font>":"");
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
