package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import java.util.*;
import org.junit.Test;

public class MagicContextClosingTest
{

	@Test
	public void closeOnlyImpossibleVoidSetsAndRetainRawTokens()
	{
		var complete = List.of(1, -11663, 2, -13072, 3, -13073, 4, -8842, 5, 13202);
		assertEquals(complete, EconomicSearch.closeMagicVoid(complete, 0));
		var partial = List.of(1, -11663, 2, -13072, 5, 13202);
		assertEquals(partial, EconomicSearch.closeMagicVoid(partial, 12));
		assertEquals(List.of(5, 13202), EconomicSearch.closeMagicVoid(partial, 8));
		assertEquals(List.of(1, 11663), EconomicSearch.closeMagicVoid(List.of(1, 11663, 2, -13072), 0));
	}

	@Test
	public void spellSpecificTomeAndGauntletProjection()
	{
		var w = ITEMS.get(1387);
		assertNotNull(ReferenceCompression.projection(ITEMS.get(25574), false, w, List.of(Spell.FIRE_STRIKE)));
		assertNull(ReferenceCompression.projection(ITEMS.get(20714), false, w, List.of(Spell.FIRE_STRIKE)));
		assertNotNull(ReferenceCompression.projection(ITEMS.get(777), false, w, List.of(Spell.FIRE_STRIKE)));
		assertNull(ReferenceCompression.projection(ITEMS.get(777), false, w, List.of(Spell.FIRE_BOLT)));
		assertNotNull(ReferenceCompression.projection(ITEMS.get(31106), false, ITEMS.get(27275), List.of()));
		assertNull(ReferenceCompression.projection(ITEMS.get(31106), false, w, List.of(Spell.FIRE_STRIKE)));
	}

	@Test
	public void completeAndIncompleteSetsPreserveAllEconomicObjectives()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 99));
		var q = new HashMap<Integer, Long>();
		for (int id : SUPPLIES)
		{
			q.put(id, 100L);
		}
		for (int id : new int[] { 4089, 4091, 4093, 4095, 6920, 10342, 20714, 25574, 30064, 1718, 1731 })
		{
			q.put(id, 100L + (id % 100));
		}
		for (boolean full : new boolean[] { true, false })
		{
			var owned = new HashSet<>(Set.of(1387, 8839, 8840, 8842, 13072, 13073, 777));
			if (full)
			{
				owned.add(11663);
			}
			var a = EconomicSearch.search(
				false,
				lv,
				owned,
				q,
				600,
				false,
				PrayerBonuses.NONE,
				.9,
				0,
				Spell.FIRE_STRIKE,
				false,
				99,
				12,
				100000,
				true,
				true,
				false,
				1387,
				128,
				16384
			);
			var b = EconomicSearch.search(
				false,
				lv,
				owned,
				q,
				600,
				false,
				PrayerBonuses.NONE,
				.9,
				0,
				Spell.FIRE_STRIKE,
				false,
				99,
				12,
				100000,
				false,
				true,
				false,
				1387
			);
			assertTrue(a.complete);
			assertTrue(b.complete);
			assertFalse(b.options.isEmpty());
			for (var y : b.options)
			{
				assertTrue(
					a.options
						.stream()
						.anyMatch(
							x ->
								x.plan.xp + 1e-8 >= y.plan.xp &&
								x.plan.cost <= y.plan.cost &&
								(Double.isNaN(y.upkeep) ? Double.isNaN(x.upkeep) : x.upkeep <= y.upkeep + 1e-7) &&
								x.prayerMinutes + 1e-8 >= y.prayerMinutes
						)
				);
			}
			System.out.printf("void context %s nodes %d -> %d, frontier %d/%d%n", full, b.visited, a.visited, b.options.size(), a.options.size());
		}
	}
}
