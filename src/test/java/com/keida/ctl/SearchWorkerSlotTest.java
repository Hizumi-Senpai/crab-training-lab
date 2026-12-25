package com.keida.ctl;

import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SearchWorkerSlotTest {
    @Test public void cancelledAndReplacedTasksCannotPublishOrClearCurrent() throws Exception {
        var slot=new SearchWorkerSlot<Integer>();
        var firstStarted=new CountDownLatch(1);
        var firstDone=new CountDownLatch(1);
        var secondDone=new CountDownLatch(1);
        var firstRelease=new CountDownLatch(1);
        var secondRelease=new CountDownLatch(1);
        var published=new AtomicInteger();
        var first=new SwingWorker<Integer,Void>(){
            protected Integer doInBackground() throws Exception {firstStarted.countDown();firstRelease.await();return 1;}
            protected void done(){if(slot.finish(this))published.addAndGet(100);firstDone.countDown();}
        };
        var second=new SwingWorker<Integer,Void>(){
            protected Integer doInBackground() throws Exception {secondRelease.await();return 2;}
            protected void done(){if(slot.finish(this))published.incrementAndGet();secondDone.countDown();}
        };
        try {
            SwingUtilities.invokeAndWait(()->{slot.start(first);assertTrue(slot.isCurrent(first));});
            assertTrue(firstStarted.await(5,TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(()->{
                slot.start(second);assertTrue(slot.isCurrent(second));assertFalse(slot.finish(first));
            });
            assertTrue(firstDone.await(5,TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(()->assertTrue(slot.active()));
            secondRelease.countDown();
            assertTrue(secondDone.await(5,TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(()->assertFalse(slot.active()));
            assertEquals(1,published.get());
        }finally{firstRelease.countDown();secondRelease.countDown();SwingUtilities.invokeAndWait(slot::cancel);}
    }
    @Test public void resetDetachesBeforeCancellationCallback() throws Exception {
        var slot=new SearchWorkerSlot<Integer>();
        var started=new CountDownLatch(1);
        var release=new CountDownLatch(1);
        var done=new CountDownLatch(1);
        var published=new AtomicBoolean();
        var task=new SwingWorker<Integer,Void>(){
            protected Integer doInBackground() throws Exception {started.countDown();release.await();return 1;}
            protected void done(){published.set(slot.finish(this));done.countDown();}
        };
        try {
            SwingUtilities.invokeAndWait(()->slot.start(task));
            assertTrue(started.await(5,TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(()->{
                slot.cancel();slot.cancel();assertFalse(slot.active());assertFalse(slot.isCurrent(task));
            });
            assertTrue(done.await(5,TimeUnit.SECONDS));assertFalse(published.get());
        }finally{release.countDown();SwingUtilities.invokeAndWait(slot::cancel);}
    }
    @Test public void immediateCancellationDoesNotDependOnDoneCallback() throws Exception {
        var slot=new SearchWorkerSlot<Integer>();
        SwingUtilities.invokeAndWait(()->{
            var task=new SwingWorker<Integer,Void>(){protected Integer doInBackground(){return 1;}};
            slot.start(task);slot.cancel();
            assertFalse(slot.active());assertFalse(slot.finish(task));
        });
    }
}
