package com.keida.ctl;

import java.awt.*;
import java.beans.PropertyChangeListener;
import java.util.concurrent.Callable;
import javax.swing.*;

/** Windows that show a snapshot. Logging out closes them. */
final class SessionDialogs {
    private static final String KEY="ctl.snapshot.session";
    private SessionDialogs(){}
    static void invalidate(JComponent parent){
        parent.putClientProperty(KEY,new Object());
    }
    static final class Scope implements AutoCloseable {
        private final JComponent parent;
        private final PropertyChangeListener listener;
        Scope(JComponent parent,Runnable cancel){
            this.parent=parent;
            listener=e->cancel.run();
            parent.addPropertyChangeListener(KEY,listener);
        }
        @Override public void close(){parent.removePropertyChangeListener(KEY,listener);}
    }
    static void show(Component parent,JDialog dialog,Runnable cancel){
        if(!(parent instanceof JComponent)){try{dialog.setVisible(true);}finally{cancel.run();dialog.dispose();}return;}
        try(var scope=new Scope((JComponent)parent,()->{cancel.run();dialog.dispose();})){
            dialog.setVisible(true);
        }finally{cancel.run();dialog.dispose();}
    }
    static int confirm(Component parent,Object content,String title,int option,int message){
        var pane=new JOptionPane(content,message,option);
        var dialog=pane.createDialog(parent,title);
        Object generation=parent instanceof JComponent?((JComponent)parent).getClientProperty(KEY):null;
        show(parent,dialog,()->{});
        if(parent instanceof JComponent&&generation!=((JComponent)parent).getClientProperty(KEY))return JOptionPane.CLOSED_OPTION;
        var value=pane.getValue();
        return value instanceof Integer?(Integer)value:JOptionPane.CLOSED_OPTION;
    }
    /** Asks for the inputs of a form; false if the player closed it. */
    static boolean ask(Component parent,JPanel form,String title,int width,int height){
        var scroll=new JScrollPane(form);scroll.setPreferredSize(new Dimension(width,height));
        return confirm(parent,scroll,title,JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION;
    }
    /** A window whose text is worked out in the background. Closing it stops the work. */
    static void results(Component parent,String title,String waiting,String failed,Callable<String> work){
        var dialog=new JDialog(SwingUtilities.getWindowAncestor(parent),title,Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        var text=new JTextArea(waiting,18,50);Ui.readOnly(text);
        var close=new JButton("Close");close.addActionListener(e->dialog.dispose());
        dialog.add(new JScrollPane(text),BorderLayout.CENTER);dialog.add(close,BorderLayout.SOUTH);
        var worker=new SearchWorkerSlot<String>();
        worker.start(work,()->{},result->{text.setText(result);text.setCaretPosition(0);},ex->text.setText(failed));
        dialog.pack();dialog.setLocationRelativeTo(parent);show(parent,dialog,worker::cancel);
    }
    static void message(Component parent,Object content,String title,int message){
        confirm(parent,content,title,JOptionPane.DEFAULT_OPTION,message);
    }
}
