package com.keida.ctl;

/** Stops a search that would take too long or too much memory. A stopped search shows no result, never half of one. */
final class XpSearchGuard
{

	private long work, kits;

	XpSearchGuard()
	{
		this(20_000_000, 2_000_000);
	}

	XpSearchGuard(long work, long kits)
	{
		this.work = work;
		this.kits = kits;
	}

	static final class Limit extends RuntimeException
	{

		Limit(String reason)
		{
			super(reason);
		}
	}

	/** Kits looked at. */
	void work(int count)
	{
		if ((work -= count) < 0)
		{
			throw new Limit("too many kits to compare");
		}
	}

	/** Kits kept in memory. */
	void keep(int count)
	{
		if ((kits -= count) < 0)
		{
			throw new Limit("too many kits to remember");
		}
	}
}
