package com.keida.ctl;

import java.util.List;
import java.util.function.ToDoubleFunction;
import java.util.function.ToLongFunction;

/** Slider stops. Close together where most players shop, wider further up. */
final class BudgetScale
{
	static final long UNLIMITED = Long.MAX_VALUE;
	/** A smaller gain isn't worth money or effort. The bar, the suggested kit and the glow all go by it. */
	static final double NOTABLE = 1.01;
	private static final int[] MILLIONS = { 0, 1, 2, 3, 5, 10, 15, 20, 35, 50, 75, 100, 150, 200, 300, 400, 500, 700, 1000 };

	private BudgetScale() {}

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

	/**
	 * The kit to suggest for a budget: the last one that's a real step up from the one before, so nobody spends 800k on
	 * a tenth of a percent. Without a limit it's simply the best. Steps go from cheap to expensive, each with more XP.
	 */
	static <T> T worthBuying(List<T> steps, long budget, ToLongFunction<T> cost, ToDoubleFunction<T> xp)
	{
		T kit = null;
		for (var step : steps)
		{
			if (cost.applyAsLong(step) > budget)
			{
				break;
			}
			if (kit == null || budget == UNLIMITED || xp.applyAsDouble(step) >= xp.applyAsDouble(kit) * NOTABLE)
			{
				kit = step;
			}
		}
		return kit;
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
}
