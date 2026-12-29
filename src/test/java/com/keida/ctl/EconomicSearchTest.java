package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class EconomicSearchTest
{

	@Test
	public void cheapAmmoAndPrayerGearSurviveFullKitSearch()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 99));
		var owned = Set.of(861, 882, 892, 10499, 22947, 1718, 19547);
		var prices = new HashMap<Integer, Long>();
		// Only a few ammo types have prices. Others remain unknown.
		for (var a : StyleIndex.RANGED.projectiles(ITEMS.get(861)))
		{
			prices.put(a.gear.getId(), 1000L);
		}
		prices.put(882, 1L);
		var result = EconomicSearch.search(true, lv, owned, prices, 0, false, PrayerBonuses.NONE, 1, 0, null, false, 99, 12, 100_000);
		assertTrue(result.complete);
		assertTrue(result.scored > 0);
		var fast = result.best(TrainingEconomics.Order.XP).orElseThrow().plan;
		var cheap = result.best(TrainingEconomics.Order.GP_PER_XP).orElseThrow().plan;
		assertTrue(XpBenchmark.witness(fast) + " vs " + XpBenchmark.witness(cheap), fast.xp > cheap.xp);
		assertTrue(fast.upkeep > cheap.upkeep);
		assertEquals(882, cheap.kit.get(GearSlot.AMMO).gear.getId());
		var normal = search(true, lv, owned, prices, 0, false, PrayerBonuses.NONE, 1, 0, null);
		assertEquals(normal.get(0).xp, fast.xp, 1e-8);
		var sustain = result.longestPrayer().orElseThrow();
		assertEquals(1718, sustain.plan.kit.get(GearSlot.NECK).gear.getId());
		assertTrue(sustain.prayerMinutes > PrayerSustain.minutes(99, 12, 2));
	}

	@Test
	public void automaticRestorationChangesEconomicRankAndUnknownIsNotFree()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 99));
		var owned = Set.of(861, 1718, 19547, 13202);
		var prices = Map.of(882, 10L, 2434, 8000L);
		var prayer = prayers(true, 99, 99, true, false, false, false, true);
		var result = EconomicSearch.search(true, lv, owned, prices, 0, false, prayer, 1, 882, null, false, 99, 24, 100_000, true, true, false);
		assertTrue(result.complete);
		var cheap = result.best(TrainingEconomics.Order.UPKEEP).orElseThrow();
		assertEquals(1718, cheap.plan.kit.get(GearSlot.NECK).gear.getId());
		assertEquals(13202, cheap.plan.kit.get(GearSlot.RING).gear.getId());
		int bonus = cheap.plan.kit
			.values()
			.stream()
			.mapToInt(i -> i.gear.getBonuses().getPrayer())
			.sum();
		assertEquals(cheap.plan.upkeep + PrayerSupply.gpPerHour(8000, 99, 24, bonus, true), cheap.upkeep, 1e-8);
		var unknown = EconomicSearch.search(true, lv, owned, Map.of(882, 10L), 0, false, prayer, 1, 882, null, false, 99, 24, 100_000, true, true, false);
		assertTrue(unknown.complete);
		assertTrue(unknown.best(TrainingEconomics.Order.XP).isPresent());
		assertFalse(unknown.best(TrainingEconomics.Order.UPKEEP).isPresent());
	}

	@Test
	public void budgetJointChoicesDoNotTreatUnknownAsFree()
	{
		var lv = XpBenchmark.MAX;
		var prices = Map.of(1381, 5L, 1387, 7L, 12002, 4L, 556, 100L, 554, 100L, 558, 2L);
		var result = EconomicSearch.search(false, lv, Set.of(), prices, 9, false, PrayerBonuses.NONE, 1, 0, Spell.FIRE_STRIKE, false, 99, 0, 100_000);
		assertTrue(result.complete);
		var known = result.best(TrainingEconomics.Order.GP_PER_XP).orElseThrow().plan;
		assertEquals(1387, known.kit.get(GearSlot.WEAPON).gear.getId());
		assertTrue(known.cost <= 9);
		assertTrue(result.options.stream().allMatch(o -> o.plan.cost <= 9));
		var unknown = EconomicSearch.search(false, lv, Set.of(1381), Map.of(), 0, false, PrayerBonuses.NONE, 1, 0, Spell.FIRE_STRIKE, false, 99, 0, 100_000);
		assertTrue(unknown.complete);
		assertTrue(unknown.best(TrainingEconomics.Order.XP).isPresent());
		assertFalse(unknown.best(TrainingEconomics.Order.GP_PER_XP).isPresent());
	}

	@Test
	public void limitReturnsNoMisleadingPartialWinner()
	{
		var result = EconomicSearch.search(true, XpBenchmark.MAX, Set.of(861, 10499), Map.of(), 0, false, PrayerBonuses.NONE, 1, 0, null, false, 99, 12, 1);
		assertFalse(result.complete);
		assertTrue(result.options.isEmpty());
		assertFalse(result.best(TrainingEconomics.Order.XP).isPresent());
	}

	@Test
	public void fixedSpellCostMatchesExplicitCombinationOracle()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99);
		var owned = Set.of(1381, 1387, 12002, 19547);
		var prices = Map.of(556, 100L, 554, 100L, 558, 2L);
		var result = EconomicSearch.search(false, lv, owned, prices, 0, false, PrayerBonuses.NONE, 1, 0, Spell.FIRE_STRIKE, false, 99, 0, 100_000);
		assertTrue(result.complete);
		var all = new ArrayList<Plan>();
		for (int w : new int[] { 1381, 1387 })
		{
			for (int n : new int[] { 0, 12002, 19547 })
			{
				var kit = new EnumMap<GearSlot, Item>(GearSlot.class);
				kit.put(GearSlot.WEAPON, ITEMS.get(w));
				if (n != 0)
				{
					kit.put(GearSlot.NECK, ITEMS.get(n));
				}
				var p = score(kit, false, lv, false, PrayerBonuses.NONE, 1, Spell.FIRE_STRIKE, 0, prices);
				if (p != null)
				{
					all.add(p);
				}
			}
		}
		for (var order : TrainingEconomics.Order.values())
		{
			var expected = TrainingEconomics.order(all, order, p -> p.xp, p -> p.cost, p -> p.upkeep).get(0);
			var actual = result.best(order).orElseThrow().plan;
			if (order == TrainingEconomics.Order.XP)
			{
				assertEquals(expected.xp, actual.xp, 1e-8);
			}
			else if (order == TrainingEconomics.Order.UPKEEP)
			{
				assertEquals(expected.upkeep, actual.upkeep, 1e-8);
			}
			else
			{
				assertEquals(TrainingEconomics.costPerMillion(expected.xp, expected.upkeep), TrainingEconomics.costPerMillion(actual.xp, actual.upkeep), 1e-8);
			}
		}
	}
}
