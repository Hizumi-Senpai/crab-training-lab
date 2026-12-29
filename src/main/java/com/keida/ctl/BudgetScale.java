package com.keida.ctl;

/** Slider stops. Close together where most players shop, wider further up. */
final class BudgetScale
{

	static final long UNLIMITED = Long.MAX_VALUE;
	private static final int[] MILLIONS = { 0, 1, 2, 3, 5, 10, 15, 20, 35, 50, 75, 100, 150, 200, 300, 400, 500, 700, 1000 };

	static int last()
	{
		return MILLIONS.length;
	}

	static long at(int index)
	{
		if (index < 0 || index > last())
		{
			throw new IllegalArgumentException("budget slider index");
		}
		return index == last() ? UNLIMITED : MILLIONS[index] * 1_000_000L;
	}

	// A small custom budget must not look like "Owned / Free" on the slider.
	static int position(long gp)
	{
		if (gp == UNLIMITED)
		{
			return last();
		}
		int i = 0;
		while (i < last() - 1 && at(i) < gp)
		{
			i++;
		}
		return i;
	}

	static String label(long gp)
	{
		if (gp == 0)
		{
			return "Owned / Free";
		}
		if (gp == UNLIMITED)
		{
			return "No budget limit";
		}
		return String.format(java.util.Locale.US, "%,d GP", gp);
	}

	/** 45.2m, 950k: short enough for a tile. */
	static String compact(double gp)
	{
		for (var unit : new Object[][] {
			{ 1e9, "b" },
			{ 1e6, "m" },
			{ 1e3, "k" },
		})
		{
			double size = (Double) unit[0];
			if (Math.abs(gp) >= size * .9995)
			{
				return String.format(java.util.Locale.US, "%.1f", gp / size).replace(".0", "") + unit[1];
			}
		}
		return String.format(java.util.Locale.US, "%.0f", gp);
	}

	private BudgetScale() {}
}
