package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import java.util.*;
import java.util.concurrent.*;

/** No Swing or live inputs. Include full per-weapon reconstruction and key lookup. */
final class CacheBench {
    static void run() throws Exception {
        var cache=new ResultCache();
        var prices=XpBenchmark.quotes();
        for(boolean r:new boolean[]{true,false}){
            var q=new StyleQuery(r,XpBenchmark.MAX,Set.of(),prices,true,false,PrayerBonuses.NONE,.9,0,null,false);
            long before=System.nanoTime();
            var frontier=q.calculate(Long.MAX_VALUE);
            double cold=(System.nanoTime()-before)/1e6;
            cache.remember(q,frontier);
            long[] ns=new long[500];long count=0;
            for(int n=-30;n<ns.length;n++){
                long budget=1_000_000L*(1+Math.abs(n)%40);
                long start=System.nanoTime();
                var key=new StyleQuery(r,XpBenchmark.MAX,Set.of(),prices,true,false,PrayerBonuses.NONE,.9,0,null,false);
                var list=cache.lookup(key,budget).at(budget);
                if(n>=0)ns[n]=System.nanoTime()-start;
                count+=list.size();
                if((list.isEmpty()?null:list.get(0))!=frontier.best(budget))throw new AssertionError("global floor");
            }
            Arrays.sort(ns);
            System.out.printf("cache %s build_ms=%.2f points=%d count=%d p50/p95/p99_ms %.4f %.4f %.4f%n",
                r?"R":"M",cold,frontier.points,count,ns[249]/1e6,ns[474]/1e6,ns[494]/1e6);
        }
        for(int delay:new int[]{10,50,150,300}){
            var q=new StyleQuery(false,XpBenchmark.MAX,Set.of(),prices,true,false,PrayerBonuses.NONE,.9,0,null,false);
            var entered=new CompletableFuture<Thread>();
            var stopped=new CompletableFuture<Long>();
            var thread=new Thread(()->{
                entered.complete(Thread.currentThread());
                try{q.calculate(Long.MAX_VALUE);stopped.completeExceptionally(new AssertionError("Did not cancel"));}
                catch(CancellationException ex){stopped.complete(System.nanoTime());}
                catch(Throwable ex){stopped.completeExceptionally(ex);}
            });
            thread.start();
            var target=entered.get(2,TimeUnit.SECONDS);
            var interrupted=new CompletableFuture<Long>();
            CompletableFuture.delayedExecutor(delay,TimeUnit.MILLISECONDS).execute(()->{
                interrupted.complete(System.nanoTime());target.interrupt();
            });
            System.out.printf("cancel after=%d stop_ms=%.3f%n",delay,
                (stopped.get(8,TimeUnit.SECONDS)-interrupted.get())/1e6);
        }
    }
}
