package com.keida.ctl;

import static com.keida.ctl.TrainingEconomics.*;
import static com.keida.ctl.TrainingEconomicsCalls.*;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class TrainingEconomicsTest
{

	@Test
	public void consumptionIsNotAcquisitionAndUnknownIsNotFree()
	{
		assertEquals(2_000_000, costPerMillion(50_000, 100_000), 0);
		assertEquals(100_000, consumption(50_000, 50_000, 100_000), 0);
		assertEquals(0, consumption(0, 0, Double.NaN), 0);
		assertTrue(Double.isNaN(consumption(1, 0, 0)));
		assertTrue(Double.isNaN(costPerMillion(50_000, Double.NaN)));
	}

	static final class P
	{

		final double xp, upkeep, sustain;
		final long cost;

		P(double x, long c, double u, double s)
		{
			xp = x;
			cost = c;
			upkeep = u;
			sustain = s;
		}
	}

	@Test
	public void slowerCheapAndSustainedAlternativesSurvive()
	{
		var fast = new P(100, 1000, 20, 5);
		var cheap = new P(80, 1000, 0, 5);
		var afk = new P(70, 1000, 20, 15);
		var bad = new P(60, 2000, 40, 3);
		var unknown = new P(50, 500, Double.NaN, 3);
		var all = List.of(fast, cheap, afk, bad, unknown);
		assertEquals(List.of(fast, cheap, afk, unknown), pareto(all, p -> p.xp, p -> p.cost, p -> p.upkeep, p -> p.sustain));
		assertEquals(fast, order(all, Order.XP, p -> p.xp, p -> p.cost, p -> p.upkeep).get(0));
		var ordered = order(all, Order.GP_PER_XP, p -> p.xp, p -> p.cost, p -> p.upkeep);
		assertEquals(cheap, ordered.get(0));
		assertEquals(unknown, ordered.get(4));
	}

	@Test
	public void sharedRequirementsRespectRealLevelsAndUnlocks()
	{
		var l = new GearCatalog.Levels(70, 50, 40, 30, 20, 10, Map.of("strength", 99, "agility", 50));
		assertFalse(EquipmentRequirements.permits(l, 0, 0, 0, 0, 0, 0, Map.of("strength", 75), false));
		assertTrue(EquipmentRequirements.permits(l, 0, 75, 0, 0, 0, 0, Map.of("agility", 60), true));
		assertFalse(EquipmentRequirements.permits(l, 0, 0, 0, 0, 0, 0, Map.of("wanted", 1), true));
	}
}
