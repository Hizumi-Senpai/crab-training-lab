package com.keida.ctl;

import static com.keida.ctl.BudgetScale.*;

/** Shorter forms of BudgetScale calls, used only by tests. */
final class BudgetScaleCalls
{

	private BudgetScaleCalls() {}

	static int floorIndex(long gp)
	{
		int i = last();
		while (at(i) > Math.max(0, gp))
		{
			i--;
		}
		return i;
	}
}
