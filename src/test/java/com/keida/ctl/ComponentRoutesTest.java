package com.keida.ctl;

import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class ComponentRoutesTest
{

	static OtherStyleOptimizer.Item item(int id)
	{
		return OtherStyleOptimizer.ITEMS.get(id);
	}

	static GearCatalog.Levels lv(int tears, int shards)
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
				"roving",
				1,
				"agility",
				99,
				CraftingLedger.ACTIVE,
				1,
				CraftingLedger.key(31111),
				tears,
				CraftingLedger.key(23962),
				shards
			)
		);
	}

	@Test
	public void eyeAndArmourShareTearsAndCompareRuneRoute()
	{
		var owned = Set.of(31115, 31088, 13239, 19544, 31109);
		var kit = Map.of(GearSlot.WEAPON, item(31113), GearSlot.FEET, item(31091), GearSlot.HANDS, item(31106));
		var prices = Map.of(31111, 200L, 31106, 3000000L, 560, 50L, 562, 10L);
		assertEquals(0, StyleAcquisition.acquisition(item(31113), owned, prices, lv(14000, 0)));
		assertEquals(110, StyleAcquisition.kitCost(kit, owned, prices, lv(14000, 0)));
		assertEquals(0, StyleAcquisition.kitCost(kit, owned, prices, lv(14001, 0)));
		assertEquals(310, StyleAcquisition.kitCost(kit, owned, prices, lv(13999, 0)));
		assertEquals(Long.MAX_VALUE, StyleAcquisition.kitCost(kit, owned, Map.of(), lv(14000, 0)));
		assertEquals(0, StyleAcquisition.kitCost(kit, owned, Map.of(), lv(14001, 0)));
		var plans = OtherStyleOptimizerCalls.search(false, lv(14000, 0), owned, prices, 110, false, PrayerBonuses.NONE, 1);
		assertFalse(plans.isEmpty());
		for (var p : plans)
		{
			assertEquals(p.cost, StyleAcquisition.kitCost(p.kit, owned, prices, lv(14000, 0)));
		}
	}

	@Test
	public void inactiveColouredCrystalAndBowUseSameShardBalance()
	{
		var owned = Set.of(23985, 27771, 27775, 27779);
		var kit = Map.of(GearSlot.WEAPON, item(23983), GearSlot.BODY, item(27769), GearSlot.LEGS, item(27773), GearSlot.HEAD, item(27777));
		assertEquals(0, StyleAcquisition.kitCost(kit, owned, Map.of(), lv(0, 4)));
		assertEquals(1000, StyleAcquisition.kitCost(kit, owned, Map.of(23959, 150000L), lv(0, 3)));
		assertEquals(Long.MAX_VALUE, StyleAcquisition.acquisition(item(27769), Set.of(), Map.of(), lv(0, 999)));
		assertFalse(StyleAcquisition.owns(owned, 27769));
		var plans = OtherStyleOptimizerCalls.search(true, lv(0, 4), owned, Map.of(), 1, false, PrayerBonuses.NONE, 1);
		assertEquals(23983, plans.get(0).kit.get(GearSlot.WEAPON).gear.getId());
		assertEquals(4, plans.get(0).kit.size());
		assertEquals(0, plans.get(0).cost);
	}

	@Test
	public void staffAndTridentComponentsCreditOnlyActualParts()
	{
		var price = Map.of(12902, 1000L, 11791, 800L, 12932, 300L, 22296, 1200L, 13256, 500L);
		assertEquals(300, StaffRecipes.quote(12902, Set.of(11791), price, lv(0, 0)));
		assertEquals(0, StaffRecipes.quote(12902, Set.of(11791, 12932), Map.of(), lv(0, 0)));
		assertEquals(1000, StaffRecipes.quote(12902, Set.of(11791, 12932), price, new GearCatalog.Levels(99, 99, 99, 99, 99, 99)));
		assertEquals(500, StaffRecipes.quote(22296, Set.of(11791), price, lv(0, 0)));
		assertEquals(0, StaffRecipes.quote(22296, Set.of(11791, 13256), Map.of(), lv(0, 0)));
		var runes = Map.of(12899, 1000L, 11908, 500L, 12932, 300L, 560, 100L, 562, 50L, 554, 10L, 12934, 100L);
		assertEquals(300, StarterCharges.quote(12899, Set.of(11908, 12932), runes, lv(0, 0)));
		assertEquals(600, StarterCharges.quote(12899, Set.of(11905), runes, lv(0, 0)));
		assertFalse(StyleAcquisition.owns(Set.of(11791, 12932), 12902));
	}

	@Test
	public void braceletAndMasoriStats()
	{
		for (int id : new int[] { 11118, 11120, 11122, 11124, 11126, 11972, 11974, 11133 })
		{
			assertTrue(item(id).matches(true));
			assertTrue(item(id).matches(false));
		}
		for (int[] ids : new int[][] {
			{ 27226, 27235 },
			{ 27229, 27238 },
			{ 27232, 27241 },
		})
		{
			var a = item(ids[0]).gear;
			var b = item(ids[1]).gear;
			assertEquals(a.getOffensive().getRanged(), b.getOffensive().getRanged());
			assertEquals(a.getBonuses().getRangedStrength(), b.getBonuses().getRangedStrength());
		}
	}
}
