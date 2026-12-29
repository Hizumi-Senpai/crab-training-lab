package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;
import static com.keida.ctl.TrainingMath.Skill.*;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class MeleeEconomicSearchTest
{

	private static CrabOptimizer.Gear gear(int id, int slash, int strength, int prayer)
	{
		return new CrabOptimizer.Gear(ITEMS.get(id), 0, slash, 0, strength, 0, 0, 0, 0, prayer);
	}

	@Test
	public void cheapWeaponsAndPrayerAccessoriesSurvive()
	{
		var whip = gear(4151, 82, 82, 0);
		var tentacle = gear(12006, 90, 86, 0);
		var holy = gear(1718, 0, 0, 8);
		var fury = gear(6585, 10, 8, 5);
		var lv = new Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 99));
		var pool = List.of(whip, tentacle, holy, fury);
		var ids = Set.of(4151, 12006, 1718, 6585);
		var prices = new TrainingUpkeep.Prices(0, 0, 0, 0, 0, 1_000_000);
		var result = MeleeEconomicSearch.search(pool, ids, List.of(), lv, ATTACK, false, 1, CrabOptimizer.Boost.PIETY, 0, false, prices, 0, 10000);
		assertTrue(result.complete);
		var fast = result.best(TrainingEconomics.Order.XP).orElseThrow();
		var cheap = result.best(TrainingEconomics.Order.GP_PER_XP).orElseThrow();
		assertEquals(12006, fast.plan.result.gear.get(0).entry.id);
		assertEquals(4151, cheap.plan.result.gear.get(0).entry.id);
		assertEquals(0, cheap.upkeep, 0);
		assertTrue(fast.upkeep > 0);
		var sustain = result.longestPrayer().orElseThrow();
		assertTrue(sustain.plan.result.gear.stream().anyMatch(g -> g.entry.id == 1718));
		assertEquals(CrabOptimizer.rank(pool, lv, ATTACK, false, 1, CrabOptimizer.Boost.PIETY).get(0).xp, fast.plan.result.xp, 1e-8);
	}

	@Test
	public void automaticRestorationUsesPlannedGearAndInventoryWrench()
	{
		var whip = gear(4151, 82, 82, 0);
		var holy = gear(1718, 0, 0, 8);
		var ring = gear(13202, 0, 0, 8);
		var lv = new Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 99));
		var prices = new TrainingUpkeep.Prices(0, 0, 8000, 0, 0, 0);
		var result = MeleeEconomicSearch.search(
			List.of(whip, holy, ring),
			Set.of(4151, 1718, 13202),
			List.of(),
			lv,
			ATTACK,
			false,
			1,
			CrabOptimizer.Boost.PIETY,
			0,
			false,
			prices,
			0,
			10000,
			true,
			true,
			false
		);
		var cheap = result.best(TrainingEconomics.Order.UPKEEP).orElseThrow();
		assertEquals(PrayerSupply.gpPerHour(8000, 99, 24, 16, true), cheap.upkeep, 1e-8);
		var wrench = MeleeEconomicSearch.search(
			List.of(whip, holy),
			Set.of(4151, 1718),
			List.of(),
			lv,
			ATTACK,
			false,
			1,
			CrabOptimizer.Boost.PIETY,
			0,
			false,
			prices,
			0,
			10000,
			true,
			true,
			true
		);
		assertEquals(PrayerSupply.gpPerHour(8000, 99, 24, 8, true), wrench.best(TrainingEconomics.Order.UPKEEP).orElseThrow().upkeep, 1e-8);
	}

	@Test
	public void budgetAndUnknownPricesAndLimits()
	{
		var whip = gear(4151, 82, 82, 0);
		var tentacle = gear(12006, 90, 86, 0);
		var lv = new Levels(99, 99, 99, 99, 99, 99);
		var pool = List.of(whip);
		var ids = Set.of(4151);
		var quotes = List.of(new UpgradePlanner.Quote(tentacle, 1000));
		var prices = new TrainingUpkeep.Prices(0, 0, 0, 0, 0, 0);
		var noBuy = MeleeEconomicSearch.search(pool, ids, quotes, lv, ATTACK, false, 1, CrabOptimizer.Boost.NONE, 999, false, prices, 0, 10000);
		assertEquals(4151, noBuy.best(TrainingEconomics.Order.XP).orElseThrow().plan.result.gear.get(0).entry.id);
		var buy = MeleeEconomicSearch.search(pool, ids, quotes, lv, ATTACK, false, 1, CrabOptimizer.Boost.NONE, 1000, false, prices, 0, 10000);
		assertTrue(buy.complete);
		assertEquals(12006, buy.best(TrainingEconomics.Order.XP).orElseThrow().plan.result.gear.get(0).entry.id);
		assertEquals(4151, buy.best(TrainingEconomics.Order.UPKEEP).orElseThrow().plan.result.gear.get(0).entry.id);
		assertTrue(Double.isNaN(buy.best(TrainingEconomics.Order.XP).orElseThrow().upkeep));
		var limited = MeleeEconomicSearch.search(pool, ids, quotes, lv, ATTACK, false, 1, CrabOptimizer.Boost.NONE, 1000, false, prices, 0, 1);
		assertFalse(limited.complete);
		assertTrue(limited.options.isEmpty());
	}
}
