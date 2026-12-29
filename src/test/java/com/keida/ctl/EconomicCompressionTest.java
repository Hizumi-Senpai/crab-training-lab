package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class EconomicCompressionTest
{

	@Test
	public void ordinaryVariantsCompressWithoutLosingObjectives()
	{
		var lv = XpBenchmark.MAX;
		var owned = Set.of(861, 2503, 12381, 12385, 2497, 12383, 12387, 2491, 10499, 1718, 19547);
		var prices = new HashMap<Integer, Long>();
		for (var a : StyleIndex.RANGED.projectiles(ITEMS.get(861)))
		{
			prices.put(a.gear.getId(), 500L);
		}
		prices.put(882, 1L);
		var a = EconomicSearch.search(true, lv, owned, prices, 0, false, PrayerBonuses.NONE, 1, 0, null, false, 99, 12, 100_000, true);
		var b = EconomicSearch.search(true, lv, owned, prices, 0, false, PrayerBonuses.NONE, 1, 0, null, false, 99, 12, 100_000, false);
		assertTrue(a.complete);
		assertTrue(b.complete);
		assertTrue(a.visited < b.visited);
		for (var order : TrainingEconomics.Order.values())
		{
			var x = a.best(order).orElseThrow().plan;
			var y = b.best(order).orElseThrow().plan;
			assertEquals(y.xp, x.xp, 1e-8);
			assertEquals(y.upkeep, x.upkeep, 1e-8);
		}
		assertEquals(b.longestPrayer().orElseThrow().prayerMinutes, a.longestPrayer().orElseThrow().prayerMinutes, 1e-8);
		System.out.println("Ranged trimmed-variant nodes " + b.visited + " -> " + a.visited);
		assertNull(ReferenceCompression.styleKey(ITEMS.get(13072)));
		assertNull(ReferenceCompression.styleKey(ITEMS.get(10499)));
		assertNull(ReferenceCompression.styleKey(ITEMS.get(20714)));
	}

	@Test
	public void explicitAccurateCanSaveAmmoEvenIfRapidWinsXp()
	{
		var kit = Map.of(GearSlot.WEAPON, ITEMS.get(861), GearSlot.AMMO, ITEMS.get(882));
		var prices = Map.of(882, 10L);
		var lv = XpBenchmark.MAX;
		var rapid = score(kit, true, lv, false, PrayerBonuses.NONE, 1, null, 0, prices, false, RangedStance.RAPID);
		var accurate = score(kit, true, lv, false, PrayerBonuses.NONE, 1, null, 0, prices, false, RangedStance.ACCURATE);
		assertNotNull(rapid);
		assertNotNull(accurate);
		assertTrue(rapid.xp > accurate.xp);
		assertTrue(rapid.upkeep > accurate.upkeep);
		var result = EconomicSearch.search(true, lv, Set.of(861), prices, 0, false, PrayerBonuses.NONE, 1, 882, null, false, 99, 0, 100_000);
		assertTrue(result.complete);
		assertEquals(rapid.xp, result.best(TrainingEconomics.Order.XP).orElseThrow().plan.xp, 1e-8);
		assertEquals(accurate.upkeep, result.best(TrainingEconomics.Order.UPKEEP).orElseThrow().plan.upkeep, 1e-8);
	}

	@Test
	public void meleeTrimmedArmourKeepsDefenceAndPrayerExact()
	{
		var lv = XpBenchmark.MAX;
		var gear = new ArrayList<CrabOptimizer.Gear>();
		gear.add(new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4151), 0, 82, 0, 82));
		for (int id : new int[] { 1127, 2615, 2623, 1079, 2617, 2625 })
		{
			gear.add(new CrabOptimizer.Gear(GearCatalog.ITEMS.get(id), 0, 0, 0, 0, 50, 50, 50, 50, 0));
		}
		var ids = new HashSet<Integer>();
		gear.forEach(g -> ids.add(g.entry.id));
		var prices = new TrainingUpkeep.Prices(0, 0, 0, 0, 0, 0);
		var a = MeleeEconomicSearch.search(
			gear,
			ids,
			List.of(),
			lv,
			TrainingMath.Skill.ATTACK,
			false,
			1,
			CrabOptimizer.Boost.NONE,
			0,
			false,
			prices,
			0,
			10000,
			true
		);
		var b = MeleeEconomicSearch.search(
			gear,
			ids,
			List.of(),
			lv,
			TrainingMath.Skill.ATTACK,
			false,
			1,
			CrabOptimizer.Boost.NONE,
			0,
			false,
			prices,
			0,
			10000,
			false
		);
		assertTrue(a.complete);
		assertTrue(b.complete);
		assertTrue(a.visited < b.visited);
		assertEquals(b.best(TrainingEconomics.Order.XP).orElseThrow().plan.result.xp, a.best(TrainingEconomics.Order.XP).orElseThrow().plan.result.xp, 1e-8);
		System.out.println("Melee trimmed-variant nodes " + b.visited + " -> " + a.visited);
	}

	@Test
	public void ownedVoidVariantsPreserveSetAndEconomicObjectives()
	{
		for (boolean range : new boolean[] { true, false })
		{
			var owned = new HashSet<>(
				Set.of(range ? 861 : 1387, 8839, 8840, 8842, 13072, 13073, 26463, 26465, 26467, 26469, 26471, range ? 11664 : 11663, range ? 26475 : 26473)
			);
			var prices = XpBenchmark.quotes();
			var a = EconomicSearch.search(
				range,
				XpBenchmark.MAX,
				owned,
				prices,
				0,
				false,
				PrayerBonuses.NONE,
				1,
				range ? 882 : 0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				100000,
				true
			);
			var b = EconomicSearch.search(
				range,
				XpBenchmark.MAX,
				owned,
				prices,
				0,
				false,
				PrayerBonuses.NONE,
				1,
				range ? 882 : 0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				100000,
				false
			);
			assertTrue(a.complete);
			assertTrue(b.complete);
			assertTrue(a.visited < b.visited);
			for (var y : b.options)
			{
				assertTrue(
					a.options
						.stream()
						.anyMatch(
							x ->
								x.plan.xp + 1e-8 >= y.plan.xp &&
								x.plan.cost <= y.plan.cost &&
								x.upkeep <= y.upkeep + 1e-7 &&
								x.prayerMinutes + 1e-8 >= y.prayerMinutes
						)
				);
			}
			System.out.println("Void variant " + range + " nodes " + b.visited + " -> " + a.visited);
		}
		assertEquals(ReferenceCompression.ownedStyleEffectKey(ITEMS.get(8839)), ReferenceCompression.ownedStyleEffectKey(ITEMS.get(26463)));
		assertNotEquals(ReferenceCompression.ownedStyleEffectKey(ITEMS.get(8839)), ReferenceCompression.ownedStyleEffectKey(ITEMS.get(13072)));
		assertNull(ReferenceCompression.ownedStyleEffectKey(ITEMS.get(28951)));
		assertNull(ReferenceCompression.ownedStyleEffectKey(ITEMS.get(21791)));
	}
}
