package com.keida.ctl;

import java.awt.*;
import java.util.Locale;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.text.JTextComponent;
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
    /** For large amounts. A plain long would get arrows that reject whole numbers. */
    static JSpinner whole(long value,long least,long most,long step){return new JSpinner(new SpinnerNumberModel(Long.valueOf(value),Long.valueOf(least),Long.valueOf(most),Long.valueOf(step)));}
    /** A button that appears only when its action is possible. */
    static void tool(JButton b,String name,Runnable action){b.setName(name);b.setVisible(false);b.addActionListener(e->action.run());}
    /** A folded part of the sidebar. The title says whether it opens or closes. */
    static JToggleButton section(String title,JComponent body){
        var b=new JToggleButton("+ "+title);b.setName(title);b.setHorizontalAlignment(JButton.LEFT);height(b,30);body.setVisible(false);
        b.addItemListener(e->{body.setVisible(b.isSelected());b.setText((b.isSelected()?"– ":"+ ")+title);body.revalidate();});
        return b;
    }
    /** The item's picture instead of its name, once it has loaded. */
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
    /** Left-aligns every row, also in columns inside this one. */
    static void alignLeft(java.awt.Container panel){
        for(var c:panel.getComponents())if(c instanceof JComponent){
            var row=(JComponent)c;row.setAlignmentX(Component.LEFT_ALIGNMENT);
            if(row.getLayout() instanceof BoxLayout)alignLeft(row);
        }
    }
    /** A labelled input in a form. */
    static <C extends JComponent> C ask(JPanel form,String label,C input){form.add(new JLabel(label));form.add(input);return input;}
    static JSpinner decimal(double value,double least,double most,double step){return new JSpinner(new SpinnerNumberModel(value,least,most,step));}
    static double number(JSpinner field){return ((Number)field.getValue()).doubleValue();}
    static int integer(JSpinner field){return ((Number)field.getValue()).intValue();}
    static long amount(JSpinner field){return ((Number)field.getValue()).longValue();}
    static void onEdit(JTextComponent text,Runnable changed){
        text.getDocument().addDocumentListener(new DocumentListener(){
            @Override public void insertUpdate(DocumentEvent e){changed.run();}
            @Override public void removeUpdate(DocumentEvent e){changed.run();}
            @Override public void changedUpdate(DocumentEvent e){changed.run();}
        });
    }
}
