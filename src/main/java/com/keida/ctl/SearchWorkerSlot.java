package com.keida.ctl;

import javax.swing.SwingWorker;

/** EDT-owned single current task. Detach before cancel: SwingWorker.done()
 * may execute synchronously on the EDT during cancellation. Stale tasks
 * cannot publish, clear replacements or restore obsolete controls.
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
