package com.keida.ctl;

import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class CraftingLedgerTest
{

	static GearCatalog.Levels levels(int tears, int shards, int seeds)
	{
		return new GearCatalog.Levels(
			99,
			99,
			99,
			99,
			99,
			99,
			Map.of(
				"crafting",
				99,
				"smithing",
				99,
				"runecraft",
				99,
				"elves",
				1,
				CraftingLedger.ACTIVE,
				1,
				CraftingLedger.key(31111),
				tears,
				CraftingLedger.key(23962),
				shards,
				CraftingLedger.key(23956),
				seeds
			)
		);
	}

	static final Set<Integer> OWNED = Set.of(31088, 13239, 19544, 31109, 1381);
	static final Map<Integer, Long> PRICES = Map.of(31111, 2L, 31106, 30000L, 23956, 1000L, 23959, 1500L, 25859, 20000L);

	@Test
	public void tearsAreAllocatedOnceAcrossBothRecipes()
	{
		var lv = levels(10000, 0, 0);
		var boots = OtherStyleOptimizer.ITEMS.get(31091);
		var gloves = OtherStyleOptimizer.ITEMS.get(31106);
		assertEquals(0, StyleAcquisition.acquisition(boots, OWNED, PRICES, lv));
		assertEquals(0, StyleAcquisition.acquisition(gloves, OWNED, PRICES, lv));
		assertEquals(8000, StyleAcquisition.kitCost(Map.of(GearSlot.FEET, boots, GearSlot.HANDS, gloves), OWNED, PRICES, lv));
		var cheapGE = new HashMap<>(PRICES);
		cheapGE.put(31106, 3000L);
		assertEquals(3000, StyleAcquisition.kitCost(Map.of(GearSlot.FEET, boots, GearSlot.HANDS, gloves), OWNED, cheapGE, lv));
		var noPrices = Map.<Integer, Long>of();
		assertEquals(0, StyleAcquisition.acquisition(boots, OWNED, noPrices, lv));
		assertEquals(Long.MAX_VALUE, StyleAcquisition.kitCost(Map.of(GearSlot.FEET, boots, GearSlot.HANDS, gloves), OWNED, noPrices, lv));
	}

	@Test
	public void budgetSearchCannotReuseTears()
	{
		var lv = levels(10000, 0, 0);
		var p = OtherStyleOptimizerCalls.search(false, lv, OWNED, PRICES, 7999, false, PrayerBonuses.NONE, 1, 0, Spell.SURGE);
		assertFalse(p.isEmpty());
		assertFalse(
			p
				.stream()
				.anyMatch(
					x ->
						x.kit.get(GearSlot.FEET) != null &&
						x.kit.get(GearSlot.FEET).gear.getId() == 31091 &&
						x.kit.get(GearSlot.HANDS) != null &&
						x.kit.get(GearSlot.HANDS).gear.getId() == 31106
				)
		);
		var full = OtherStyleOptimizerCalls.search(false, lv, OWNED, PRICES, 8000, false, PrayerBonuses.NONE, 1, 0, Spell.SURGE);
		assertTrue(full.stream().allMatch(x -> x.cost == StyleAcquisition.kitCost(x.kit, OWNED, PRICES, lv)));
		assertTrue(full.get(0).xp >= p.get(0).xp);
	}

	@Test
	public void crystalSeedsAndShardsAreShared()
	{
		var lv = levels(0, 200, 3);
		var body = OtherStyleOptimizer.ITEMS.get(23975);
		var legs = OtherStyleOptimizer.ITEMS.get(23979);
		var head = OtherStyleOptimizer.ITEMS.get(23971);
		assertEquals(0, StyleAcquisition.acquisition(body, Set.of(), PRICES, lv));
		assertEquals(0, StyleAcquisition.acquisition(legs, Set.of(), PRICES, lv));
		assertEquals(4000, StyleAcquisition.kitCost(Map.of(GearSlot.BODY, body, GearSlot.LEGS, legs, GearSlot.HEAD, head), Set.of(), PRICES, lv));
		assertEquals(0, CraftingLedger.crystals(List.of(23975), Set.of(), Map.of(), levels(0, 150, 3)));
	}

	@Test
	public void snapshotNeverAddsWithdrawnMaterialsTwice()
	{
		var s = new CraftingLedger.Snapshot();
		assertEquals(10000, (int) s.update(Map.of(31111, 8000), Map.of(31111, 2000), true, false).get(31111));
		assertEquals(10000, (int) s.update(Map.of(), Map.of(31111, 5000), false, false).get(31111));
		assertEquals(7000, (int) s.update(Map.of(), Map.of(31111, 2000), false, false).get(31111));
		assertEquals(2000, (int) s.update(Map.of(), Map.of(31111, 2000), false, true).get(31111));
		s.reset();
		assertTrue(s.update(Map.of(), Map.of(), false, false).isEmpty());
	}

	@Test
	public void poweredSceptresAndRubyProc()
	{
		var lv = levels(0, 0, 0);
		for (int[] a : new int[][] {
			{ 22555, 22552, 25 },
			{ 27665, 27662, 27 },
		})
		{
			var w = OtherStyleOptimizer.ITEMS.get(a[0]);
			var p = StyleScoring.score(Map.of(GearSlot.WEAPON, w), false, lv, false, PrayerBonuses.NONE, 1, null, 0, Map.of(21820, 200L));
			assertNotNull(p);
			assertEquals(4, p.result.getAttackSpeed());
			assertEquals(a[2], p.result.getMaxHit());
			assertEquals(300000, p.upkeep, 0);
			assertFalse(StyleAcquisition.owns(Set.of(a[1]), a[0]));
		}
		var ruby = OtherStyleOptimizer.ITEMS.get(9242);
		var dragon = OtherStyleOptimizer.ITEMS.get(21944);
		var crossbow = OtherStyleOptimizer.ITEMS.get(9185);
		var zaryte = OtherStyleOptimizer.ITEMS.get(26374);
		for (var w : List.of(crossbow, zaryte))
		{
			var ammo = w == zaryte ? dragon : ruby;
			var kit = Map.of(GearSlot.WEAPON, w, GearSlot.AMMO, ammo);
			var p = StyleScoring.score(kit, true, lv, false, PrayerBonuses.NONE, 1, null, 0, Map.of());
			assertNotNull(p);
			int proc = w == zaryte ? 66 : 60;
			assertEquals(proc, p.result.getMaxHit());
			var ex = new HashMap<>(lv.extra);
			ex.put("ctl_ruby_low_hp", 1);
			var low = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, ex);
			var q = StyleScoring.score(kit, true, low, false, PrayerBonuses.NONE, 1, null, 0, Map.of());
			assertEquals(.94 * q.result.getExpectedHit() + .06 * proc, p.result.getExpectedHit(), 1e-8);
			assertEquals(StyleScoring.rate(true, p.result.getDps(), p.result.getAttackSpeed(), 0, 1), p.xp, 1e-8);
			ex.remove("ctl_ruby_low_hp");
			ex.put("kandarin_hard", 1);
			var diary = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, ex);
			var d = StyleScoring.score(kit, true, diary, false, PrayerBonuses.NONE, 1, null, 0, Map.of());
			assertEquals(.934 * q.result.getExpectedHit() + .066 * proc, d.result.getExpectedHit(), 1e-8);
		}
	}

	@Test
	public void noSharedRecipeMayFollowFrontierSettlement()
	{
		assertTrue(GearSlot.HANDS.ordinal() < GearSlot.FEET.ordinal());
		assertTrue(GearSlot.FEET.ordinal() < GearSlot.RING.ordinal());
		for (var item : OtherStyleOptimizer.ITEMS.values())
		{
			if (!CraftingLedger.recipe(item.gear.getId()))
			{
				continue;
			}
			assertTrue(
				"Revisit ledger settlement for " + item.gear.getName(),
				item.gear.getSlot() != GearSlot.AMMO && item.gear.getSlot().ordinal() <= GearSlot.FEET.ordinal()
			);
		}
	}
}
