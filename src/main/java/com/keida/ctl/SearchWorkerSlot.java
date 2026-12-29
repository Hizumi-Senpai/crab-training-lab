package com.keida.ctl;

import javax.swing.SwingWorker;

/**
 * One background task at a time. The old one is let go before it's cancelled, so it can't publish or clear anything
 * afterwards.
 */
final class SearchWorkerSlot<T> {
    private SwingWorker<T,Void> current;
    boolean active(){return current!=null;}
    boolean isCurrent(SwingWorker<T,Void> task){return current==task;}
    boolean finish(SwingWorker<T,Void> task){
        if(!isCurrent(task))return false;
        current=null;return true;
    }
    void cancel(){
        var old=current;current=null;
        if(old!=null)old.cancel(true);
    }
    void start(SwingWorker<T,Void> task){
        cancel();current=task;task.execute();
    }
}
