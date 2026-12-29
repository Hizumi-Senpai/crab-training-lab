package com.keida.ctl;

import java.util.concurrent.atomic.AtomicLong;

/** A queued UI update belongs to exactly one account/session generation. */
final class SessionPublication
{

	private final AtomicLong generation = new AtomicLong();

	long current()
	{
		return generation.get();
	}

	void invalidate()
	{
		generation.incrementAndGet();
	}

	Runnable guarded(Runnable update)
	{
		long expected = current();
		return () ->
		{
			if (current() == expected)
			{
				update.run();
			}
		};
	}
}
