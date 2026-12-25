package com.keida.ctl;

import java.awt.Component;
import java.beans.PropertyChangeListener;
import javax.swing.*;

/** EDT-confined snapshot dialogs. Logout/disable invalidates the owner
 * and closes any dialog holding its old equipment or supply snapshot. */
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
    static void message(Component parent,Object content,String title,int message){
        confirm(parent,content,title,JOptionPane.DEFAULT_OPTION,message);
    }
}
