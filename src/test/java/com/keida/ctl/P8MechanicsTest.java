package com.keida.ctl;

import static com.keida.ctl.CrabOptimizer.Boost.*;
import static com.keida.ctl.GearCatalog.*;
import static com.keida.ctl.TrainingMath.Skill.*;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class P8MechanicsTest
{

	private static CrabOptimizer.Gear gear(int id, int crush, int str, int def)
	{
		return new CrabOptimizer.Gear(ITEMS.get(id), 0, crush, crush, str, def, def, def, def, 0);
	}

	@Test
	public void bulwarkDefenseAndStrengthBothSurviveOptimization()
	{
		var w = gear(21015, 124, 38, 120);
		var strength = gear(11832, 0, 4, 10);
		var tank = gear(22327, 0, 0, 180);
		var legs = gear(22328, 0, 0, 150);
		var lv = new Levels(99, 99, 99, 99, 99, 99);
		var style = w.entry.styles.get(0);
		assertEquals(1, w.entry.styles.size());
		assertEquals(TrainingMath.Stance.ACCURATE, style.stance);
		var a = CrabOptimizerCalls.score(List.of(w, strength, legs), style, lv, ATTACK, 1);
		var b = CrabOptimizerCalls.score(List.of(w, tank, legs), style, lv, ATTACK, 1);
		// sum = 1800; additional strength = floor((1800-1256)/12)=45.
		assertEquals(com.bestdps.calc.RollMath.maxHitFromEffective(107, 38 + 45), b.maxHit);
		assertTrue(b.xp > a.xp);
		var all = List.of(w, strength, tank, legs);
		var best = CrabOptimizerCalls.best(all, lv, ATTACK, false, 1).orElseThrow();
		assertEquals(b.xp, best.xp, 1e-8);
		var quotes = List.of(new UpgradePlanner.Quote(tank, 5));
		var budget = BudgetOptimizerCalls.detailed(List.of(w, strength, legs), Set.of(21015, 11832, 22328), quotes, lv, ATTACK, false, 1, NONE, 5);
		assertEquals(b.xp, budget.frontier.get(budget.frontier.size() - 1).result.xp, 1e-8);
	}

	@Test
	public void salamandersRequireFuelAndAwardStrengthXp()
	{
		var prices = new TrainingUpkeep.Prices(0, 0, 0, 0, 0, 0, 0, 0, 0, 10, Map.of(10142, 2L, 10143, 3L, 10144, 4L, 10145, 5L, 28837, 6L));
		for (int id : new int[] { 10149, 10146, 10147, 10148, 28834 })
		{
			var e = ITEMS.get(id);
			assertNotNull(e);
			assertEquals(1, e.styles.size());
			var style = e.styles.get(0);
			assertEquals("Scorch", style.name);
			assertEquals(1, style.stance.share(STRENGTH), 0);
			assertEquals(0, style.stance.share(ATTACK), 0);
			assertEquals(5, e.ticks);
			int tar = fuel(e);
			assertTrue(tar > 0);
			assertEquals(1200 * prices.tar.get(tar), TrainingUpkeepCalls.meleeFuel(prices, e, 5, 1), 0);
			var missing = EquipmentSnapshot.empty().containers(Set.of(id), Set.of(), Map.of(Slot.WEAPON, id), 0, true);
			assertEquals(tar, missing.missingMeleeFuel());
			assertEquals(Set.of(id), missing.modeledWorn());
			var good = EquipmentSnapshot.empty().containers(Set.of(id, tar), Set.of(), Map.of(Slot.WEAPON, id), tar, true);
			assertEquals(Set.of(id), good.modeledWorn());
			assertEquals(0, good.missingMeleeFuel());
		}
		for (int id : new int[] { 22542, 27657 })
		{
			assertEquals(0, TrainingUpkeepCalls.meleeFuel(prices, ITEMS.get(id), 4, 1), 0);
		}
		for (int id : new int[] { 22545, 27660 })
		{
			assertEquals(15000, TrainingUpkeepCalls.meleeFuel(prices, ITEMS.get(id), 4, 1), 0);
		}
		assertTrue(Double.isNaN(TrainingUpkeepCalls.meleeFuel(new TrainingUpkeep.Prices(0, 0, 0, 0, 0, 0), ITEMS.get(10149), 5, 1)));
	}

	@Test
	public void prayerDurationUsesDrainResistanceNotDamage()
	{
		assertEquals(24, PrayerSustain.meleeDrain(PIETY));
		assertEquals(24, PrayerSustain.meleeDrain(ZEAL));
		assertEquals(12, PrayerSustain.meleeDrain(CHIVALRY));
		assertEquals(2, PrayerSustain.meleeDrain(BASIC));
		assertEquals(7, PrayerSustain.meleeDrain(MIXED_LOW));
		assertEquals(18, PrayerSustain.meleeDrain(MIXED_HIGH));
		assertEquals(20 * 60, PrayerSustain.pointsPerHour(12, 0), 1e-10);
		assertEquals(800, PrayerSustain.pointsPerHour(12, 15), 1e-10);
		assertEquals(6, PrayerSustain.minutes(80, 12, 15), 1e-10);
		assertEquals(0, PrayerSustain.pointsPerHour(0, 10), 0);
	}
}
