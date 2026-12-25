package com.keida.ctl;

import java.awt.Component;
import java.awt.Dimension;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextArea;

/** Shared sidebar component setup. */
final class Ui {
    private Ui(){}
    static void column(JComponent c){c.setLayout(new BoxLayout(c,BoxLayout.Y_AXIS));}
    /** Full width, limited height. */
    static void height(JComponent c,int most){c.setMaximumSize(new Dimension(Integer.MAX_VALUE,most));}
    static void readOnly(JTextArea text){text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(true);}
    static JLabel label(String text,java.awt.Color color){var l=new JLabel(text);l.setForeground(color);return l;}
    static void alignLeft(java.awt.Container panel){for(var c:panel.getComponents())if(c instanceof JComponent)((JComponent)c).setAlignmentX(Component.LEFT_ALIGNMENT);}
}
