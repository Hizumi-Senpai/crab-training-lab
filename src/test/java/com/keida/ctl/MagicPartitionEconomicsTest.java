package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import java.util.*;
import org.junit.Test;

public class MagicPartitionEconomicsTest
{

	private static boolean covers(WholeKitWinners.StyleKit a, WholeKitWinners.StyleKit b)
	{
		return (
			a.plan.cost <= b.plan.cost &&
			a.plan.xp + 1e-8 >= b.plan.xp &&
			(Double.isNaN(b.upkeep) ? Double.isNaN(a.upkeep) : a.upkeep <= b.upkeep + 1e-7) &&
			a.prayerMinutes + 1e-8 >= b.prayerMinutes
		);
	}

	@Test
	public void partitionedSearchMatchesExhaustiveWithMixedCyclesAndEffects()
	{
		var rng = new Random(26621);
		for (int n = 0; n < 12; n++)
		{
			var extra = new HashMap<>(XpBenchmark.MAX.extra);
			if (n % 2 == 0)
			{
				extra.put(CraftingLedger.ACTIVE, 1);
			}
			var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, extra);
			var owned = Set.of(1387, 12000, 24423, 30634);
			var prices = new HashMap<Integer, Long>();
			for (int id : SUPPLIES)
			{
				if (n % 3 != 0 || id != 558)
				{
					prices.put(id, 1L + rng.nextInt(100));
				}
			}
			for (int id : new int[] { 4089, 4091, 4093, 6920, 1718, 1731, 20714, 25574, 777, 31106, 22975, 12851, 4708, 4710, 4712, 4714 })
			{
				prices.put(id, 50L + rng.nextInt(250));
			}
			var spell = n % 2 == 0 ? Spell.FIRE_STRIKE : Spell.WATER_BOLT;
			var a = EconomicSearch.search(
				false,
				lv,
				owned,
				prices,
				550,
				false,
				PrayerBonuses.NONE,
				.9,
				0,
				spell,
				false,
				99,
				12,
				500000,
				true,
				true,
				false,
				0,
				128,
				16384
			);
			var b = EconomicSearch.search(false, lv, owned, prices, 550, false, PrayerBonuses.NONE, .9, 0, spell, false, 99, 12, 500000, false, true, false);
			assertTrue(a.limitReason, a.complete);
			assertTrue(b.limitReason, b.complete);
			assertTrue(a.peakPrefixes <= 128);
			for (var y : b.options)
			{
				assertTrue("oracle " + n, a.options.stream().anyMatch(x -> covers(x, y)));
			}
			for (var x : a.options)
			{
				assertTrue("optimized " + n, b.options.stream().anyMatch(y -> covers(y, x)));
			}
		}
	}

	@Test
	public void affordableMasksRetainOriginalOrderAndHandleSaturation()
	{
		var index = new EconomicSearch.AffordableChoices(new long[] { 20, 0, Long.MAX_VALUE, 10, 20, 1 });
		assertTrue(index.at(-1).isEmpty());
		assertArrayEquals(new int[] { 1 }, index.at(0).stream().toArray());
		assertArrayEquals(new int[] { 1, 3, 5 }, index.at(10).stream().toArray());
		assertArrayEquals(
			new int[] { 0, 1, 3, 4, 5 },
			index
				.at(Long.MAX_VALUE - 1)
				.stream()
				.toArray()
		);
		assertNull(index.at(Long.MAX_VALUE));
	}

	@Test
	public void indexedAllSpellSearchMatchesExhaustiveIncludingPoweredAndVoid()
	{
		var random = new Random(33235);
		for (int n = 0; n < 8; n++)
		{
			var extra = new HashMap<>(XpBenchmark.MAX.extra);
			extra.put("ancient", 1);
			if (n % 2 == 0)
			{
				extra.put(CraftingLedger.ACTIVE, 1);
			}
			var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, extra);
			var owned = n % 4 == 0 ? Set.of(1387, 11905, 11663, 8839, 8840, 8842) : Set.of(1387, 11905, 4675);
			var q = new HashMap<Integer, Long>();
			for (int id : SUPPLIES)
			{
				if (n % 3 != 0 || id != 558)
				{
					q.put(id, 1L + random.nextInt(100));
				}
			}
			for (int id : new int[] { 4089, 4091, 4093, 6920, 1718, 20714, 777, 31106, 22975 })
			{
				q.put(id, 50L + random.nextInt(250));
			}
			var a = EconomicSearch.search(
				false,
				lv,
				owned,
				q,
				200,
				false,
				PrayerBonuses.NONE,
				.9,
				0,
				null,
				false,
				99,
				12,
				500000,
				true,
				true,
				false,
				0,
				128,
				16384
			);
			var b = EconomicSearch.search(false, lv, owned, q, 200, false, PrayerBonuses.NONE, .9, 0, null, false, 99, 12, 500000, false, true, false);
			assertTrue(a.limitReason, a.complete);
			assertTrue(b.limitReason, b.complete);
			assertTrue(a.peakPrefixes <= 128);
			assertFalse(b.options.isEmpty());
			for (var y : b.options)
			{
				assertTrue("oracle " + n, a.options.stream().anyMatch(x -> covers(x, y)));
			}
			for (var x : a.options)
			{
				assertTrue("optimized " + n, b.options.stream().anyMatch(y -> covers(y, x)));
			}
		}
	}

	@Test
	public void noPartialWinnerAtWorkLimit()
	{
		var r = EconomicSearch.search(
			false,
			XpBenchmark.MAX,
			Set.of(1387),
			XpBenchmark.quotes(),
			20_000_000,
			false,
			PrayerBonuses.NONE,
			.9,
			0,
			Spell.FIRE_STRIKE,
			false,
			99,
			12,
			20,
			true,
			true,
			false
		);
		assertFalse(r.complete);
		assertEquals(20, r.visited);
		assertTrue(r.options.isEmpty());
		assertTrue(r.best(TrainingEconomics.Order.XP).isEmpty());
	}

	@Test
	public void largeAllSpellBlocksPreserveFrozenFourObjectiveFrontier()
	{
		var extra = new HashMap<>(XpBenchmark.MAX.extra);
		extra.put(CraftingLedger.ACTIVE, 1);
		extra.put("ancient", 1);
		extra.put("kingdom", 1);
		extra.put("slayer", 99);
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, extra);
		var a = EconomicSearch.search(
			false,
			lv,
			Set.of(1381, 1387, 4675, 11905),
			XpBenchmark.quotes(),
			5_000_000,
			false,
			PrayerBonuses.NONE,
			.9,
			0,
			null,
			false,
			99,
			12,
			EconomicSearch.EXTENDED_LIMIT,
			true,
			true,
			false
		);
		assertTrue(a.limitReason, a.complete);
		assertTrue(a.branchRejected > 0);
		assertTrue(a.visited < 101681);
		assertTrue(a.peakPrefixes <= EconomicSearch.DEFAULT_LIVE_PREFIXES);
		var objectives = new TreeSet<String>();
		for (var o : a.options)
		{
			objectives.add(String.format(Locale.US, "%.9f/%d/%.9f/%.9f", o.plan.xp, o.plan.cost, o.upkeep, o.prayerMinutes));
		}
		assertEquals(772, a.options.size());
		assertEquals(0x73857f67, objectives.hashCode());
	}
}
