package com.keida.ctl;

import static org.junit.Assert.*;

import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.swing.SwingUtilities;
import org.junit.Test;

public class SearchWorkerSlotTest
{

	private final SearchWorkerSlot<Integer> slot = new SearchWorkerSlot<>();
	private final AtomicInteger shown = new AtomicInteger();
	private final CountDownLatch finished = new CountDownLatch(1);

	private void start(Callable<Integer> work) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> slot.start(work, shown::incrementAndGet, shown::addAndGet, ex -> shown.addAndGet(-100)));
	}

	private void settle() throws Exception
	{
		for (int i = 0; i < 200 && slot.active(); i++)
		{
			Thread.sleep(10);
		}
		SwingUtilities.invokeAndWait(() -> {});
	}

	@Test
	public void aReplacedTaskShowsNothing() throws Exception
	{
		var started = new CountDownLatch(1);
		start(() ->
		{
			started.countDown();
			try
			{
				finished.await();
			}
			catch (InterruptedException ignored) {}
			return 1000;
		});
		assertTrue(started.await(5, TimeUnit.SECONDS));
		start(() -> 10);
		finished.countDown();
		settle();
		assertEquals(11, shown.get());
		assertFalse(slot.active());
	}

	@Test
	public void aCancelledTaskShowsNothing() throws Exception
	{
		start(() ->
		{
			finished.await();
			return 1000;
		});
		SwingUtilities.invokeAndWait(() ->
		{
			assertTrue(slot.active());
			slot.cancel();
			slot.cancel();
			assertFalse(slot.active());
		});
		finished.countDown();
		Thread.sleep(50);
		settle();
		assertEquals(0, shown.get());
	}

	@Test
	public void aFailureIsReportedOnceWithItsCause() throws Exception
	{
		var cause = new AtomicReference<Throwable>();
		SwingUtilities.invokeAndWait(() ->
			slot.start(
				() ->
				{
					throw new IllegalStateException("too large");
				},
				shown::incrementAndGet,
				shown::addAndGet,
				cause::set
			)
		);
		settle();
		assertEquals("too large", cause.get().getMessage());
		assertEquals(1, shown.get());
	}
}
