package com.keida.ctl;

import java.util.*;
import java.util.function.*;
import javax.swing.SwingWorker;
import javax.swing.Timer;

/** Works out complete budget ranges before they are asked for, one at a time and
 * most useful first, while the panel is on screen. EDT-owned; only the search
 * itself runs in the background. */
final class Preload {
    private final ResultCache cache;
    private final BooleanSupplier visible;
    private final Supplier<List<ResultCache.Query<?>>> wanted;
    private final Runnable ready;
    private final SearchWorkerSlot<ResultCache.Entry> worker=new SearchWorkerSlot<>();
    /** Started before for the present inputs. Never repeated, even if the
     * search was too large or its result no longer fits in memory. */
    private final Set<ResultCache.Query<?>> tried=new HashSet<>();
    private final Timer settle=new Timer(400,e->next());
    private Object running;
    /** @param ready called after each finished range, so that a waiting view can use it */
    Preload(ResultCache cache,BooleanSupplier visible,Supplier<List<ResultCache.Query<?>>> wanted,Runnable ready){
        this.cache=cache;this.visible=visible;this.wanted=wanted;this.ready=ready;settle.setRepeats(false);
    }
    /** Inputs may have changed. Repeated calls do not push the start further back. */
    void refresh(){if(!settle.isRunning())settle.start();}
    void stop(){settle.stop();worker.cancel();running=null;tried.clear();}
    boolean active(){return worker.active();}
    void next(){
        if(!visible.getAsBoolean())return; // a search that already started may finish
        var queries=wanted.get();
        tried.retainAll(new HashSet<>(queries));
        for(var query:queries){
            if(cache.lookup(query,range(query))!=null)continue;
            if(worker.active()&&query.equals(running))return;
            if(!tried.add(query))continue;
            if(worker.active())tried.remove(running); // interrupted, so not finished
            start(query);return;
        }
        worker.cancel();running=null;
    }
    private static long range(ResultCache.Query<?> query){return query.purchases()?Long.MAX_VALUE:0;}
    private <T extends ResultCache.Entry> void start(ResultCache.Query<T> query){
        running=query;
        worker.start(new SwingWorker<>(){
            T result;
            @Override protected ResultCache.Entry doInBackground(){
                var thread=Thread.currentThread();int normal=thread.getPriority();
                thread.setPriority(Thread.MIN_PRIORITY);
                try{return result=query.calculate(range(query));}finally{thread.setPriority(normal);}
            }
            @Override protected void done(){
                if(!worker.finish(this))return;
                // Without a result (too large for one search), each budget is searched when chosen.
                if(result!=null)cache.remember(query,result);
                ready.run();next();
            }
        });
    }
}
