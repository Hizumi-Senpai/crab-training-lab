package com.keida.ctl;

/** Reads the bank only while it's open, one tick after it appears. After "forget", nothing is saved until the next visit. */
final class BankVisit
{

	enum Action
	{
		NONE,
		OPEN,
		REFRESH,
	}

	private int readyTicks;
	private boolean captured, suppressed;

	Action tick(boolean visible, boolean ready, boolean dirty, boolean forget)
	{
		if (!visible)
		{
			reset();
			return Action.NONE;
		}
		if (forget)
		{
			suppressed = true;
			return Action.NONE;
		}
		if (suppressed)
		{
			return Action.NONE;
		}
		if (!ready)
		{
			readyTicks = 0;
			return Action.NONE;
		}
		readyTicks = Math.min(2, readyTicks + 1);
		if (readyTicks < 2)
		{
			return Action.NONE;
		}
		if (!captured)
		{
			captured = true;
			return Action.OPEN;
		}
		return dirty ? Action.REFRESH : Action.NONE;
	}

	void reset()
	{
		readyTicks = 0;
		captured = false;
		suppressed = false;
	}
}
