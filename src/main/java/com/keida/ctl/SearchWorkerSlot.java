package com.keida.ctl;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.SwingWorker;

/** One background task at a time. Starting or cancelling lets go of the old one, so it can't show anything afterwards. */
final class SearchWorkerSlot<T> {
    private SwingWorker<?,Void> current;
    boolean active(){return current!=null;}
    void cancel(){
        var old=current;current=null;
        if(old!=null)old.cancel(true);
    }
    /** Works in the background. Then, back on the Swing thread, runs after and either show or failed. */
    <R extends T> void start(Callable<R> work,Runnable after,Consumer<R> show,Consumer<Throwable> failed){
        cancel();
        current=new SwingWorker<R,Void>(){
            @Override protected R doInBackground() throws Exception {return work.call();}
            @Override protected void done(){
                if(current!=this)return;
                current=null;after.run();
                R result;
                try{result=get();}
                catch(InterruptedException|ExecutionException ex){failed.accept(ex.getCause());return;}
                show.accept(result);
            }
        };
        current.execute();
    }
}
