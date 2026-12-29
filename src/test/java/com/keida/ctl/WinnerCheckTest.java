package com.keida.ctl;

import static org.junit.Assert.*;

import com.keida.ctl.TrainingEconomics.Order;
import org.junit.Test;

public class WinnerCheckTest
{

	private static final double INF = Double.POSITIVE_INFINITY;

	/** Infinity means "no price", so it must never pass for a real number. */
	@Test
	public void onlyEqualValuesAreNear()
	{
		assertTrue(WinnerSearch.near(5, 5 + 1e-10));
		assertTrue(WinnerSearch.near(INF, INF));
		assertTrue(WinnerSearch.near(-INF, -INF));
		assertFalse(WinnerSearch.near(5, 5.001));
		assertFalse(WinnerSearch.near(5, INF));
		assertFalse(WinnerSearch.near(-INF, 5));
		assertFalse(WinnerSearch.near(-INF, INF));
		assertFalse(WinnerSearch.near(Double.NaN, 5));
		assertFalse(WinnerSearch.near(Double.NaN, Double.NaN));
	}

	/** The two lists are matched by position. */
	@Test
	public void ordersAndGoalsLineUp()
	{
		for (var order : Order.values())
		{
			assertEquals(order.name(), WinnerSearch.Goal.values()[order.ordinal()].name());
		}
	}

	@Test
	public void bestOfTwoMatchesCountingEveryRoll()
	{
		for (int max = 0; max <= 200; max++)
		{
			double sum = 0;
			for (int a = 0; a <= max; a++)
			{
				for (int b = 0; b <= max; b++)
				{
					sum += Math.max(1, Math.max(a, b));
				}
			}
			assertEquals(max == 0 ? 0 : sum / ((max + 1.0) * (max + 1.0)), CrabOptimizer.bestOfTwo(max), 1e-9);
		}
	}
}
