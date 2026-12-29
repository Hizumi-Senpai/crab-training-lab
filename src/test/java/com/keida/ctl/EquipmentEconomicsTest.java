package com.keida.ctl;

import static com.keida.ctl.TrainingMath.Skill.STRENGTH;
import static com.keida.ctl.UpgradePlannerTest.NONE;
import static com.keida.ctl.UpgradePlannerTest.g;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class EquipmentEconomicsTest
{

	static final GearCatalog.Levels MAX = new GearCatalog.Levels(
		99,
		99,
		99,
		99,
		99,
		99,
		Map.of("hunter", 99, "monkey2", 1, "elves", 1, "roving", 1, "agility", 99)
	);

	static OtherStyleOptimizer.Item item(int id)
	{
		return OtherStyleOptimizer.ITEMS.get(id);
	}

	static StyleScoring.Plan ranged(int weapon, int ammo, Map<Integer, Long> prices)
	{
		var w = item(weapon);
		if (w == null)
		{
			w = OtherStyleOptimizer.THROWN.get(weapon);
		}
		var kit = new EnumMap<GearSlot, OtherStyleOptimizer.Item>(GearSlot.class);
		kit.put(GearSlot.WEAPON, w);
		if (ammo > 0)
		{
			kit.put(GearSlot.AMMO, item(ammo));
		}
		return StyleScoring.score(kit, true, MAX, false, PrayerBonuses.NONE, 1, null, 0, prices);
	}

	@Test
	public void reusableChargedRangedWeapons()
	{
		var prices = Map.of(28924, 100L, 21820, 200L, 11212, 100L, 27616, 50L, 23959, 150000L);
		var a = ranged(28919, 0, prices);
		var b = ranged(28922, 0, prices);
		assertNotNull(a);
		assertNotNull(b);
		assertEquals(2 * a.xp, b.xp, 1e-8);
		assertEquals(0, a.upkeep, 0);
		assertEquals(100000, b.upkeep, 0);
		assertFalse(item(28922).thrown());
		assertTrue(item(28922).selfAmmo());
		assertNull(ranged(28922, 11212, prices));
		assertEquals(400000, ranged(22550, 0, prices).upkeep, 0);
		assertEquals(400000, ranged(27655, 0, prices).upkeep, 0);
		var v = ranged(27610, 11212, prices);
		var u = ranged(27612, 11212, prices);
		assertEquals(u.xp, v.xp, 1e-8);
		assertEquals(75000, v.upkeep - u.upkeep, 1e-8);
		assertEquals(ranged(12926, 25849, Map.of(25849, 100L, 12934, 200L)).xp, ranged(28688, 25849, Map.of(25849, 100L, 12934, 200L)).xp, 1e-8);
		assertEquals(15000, ranged(23983, 0, prices).upkeep, 1e-8);
	}

	@Test
	public void ammunitionFamiliesNeverCross()
	{
		assertNotNull(ranged(10156, 10158, Map.of()));
		assertNotNull(ranged(10156, 10159, Map.of()));
		assertNull(ranged(10156, 28878, Map.of()));
		assertNotNull(ranged(28869, 28872, Map.of()));
		assertNotNull(ranged(28869, 28878, Map.of()));
		assertNull(ranged(28869, 9144, Map.of()));
		assertNotNull(ranged(19478, 19484, Map.of()));
		assertNotNull(ranged(19481, 21318, Map.of()));
		assertNull(ranged(19481, 21905, Map.of()));
		assertNull(ranged(9185, 19484, Map.of()));
		assertNotNull(ranged(837, 877, Map.of()));
		assertFalse(item(19481).eligible(new GearCatalog.Levels(99, 99, 99, 99, 99, 99), true));
	}

	@Test
	public void starterChargeCreditsRequireRealQuantities()
	{
		var counts = new HashMap<String, Integer>(MAX.extra);
		counts.put(CraftingLedger.ACTIVE, 1);
		counts.put(CraftingLedger.key(21820), 1000);
		counts.put(CraftingLedger.key(560), 1);
		counts.put(CraftingLedger.key(562), 1);
		counts.put(CraftingLedger.key(554), 5);
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, counts);
		assertEquals(200, StarterCharges.quote(22550, Set.of(22547), Map.of(21820, 200L), lv));
		assertEquals(10, StarterCharges.quote(11905, Set.of(11908), Map.of(), lv));
		assertEquals(Long.MAX_VALUE, StarterCharges.quote(22550, Set.of(22547), Map.of(), lv));
		counts.put(CraftingLedger.key(21820), 1001);
		lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, counts);
		assertEquals(0, StarterCharges.quote(22550, Set.of(22547), Map.of(), lv));
		assertFalse(StyleAcquisition.owns(Set.of(22547), 22550));
		assertTrue(OtherStyleOptimizerCalls.search(true, lv, Set.of(22547), Map.of(22550, 0L), 0, false, PrayerBonuses.NONE, 1).isEmpty());
		var plans = OtherStyleOptimizerCalls.search(true, lv, Set.of(22547), Map.of(22550, 0L), 1, false, PrayerBonuses.NONE, 1);
		assertEquals(0, plans.get(0).cost);
		assertEquals(22550, plans.get(0).kit.get(GearSlot.WEAPON).gear.getId());
		assertEquals(Long.MAX_VALUE, StarterCharges.quote(34725, Set.of(34727), Map.of(), lv));
		assertEquals(110, StarterCharges.weaponCost(31113, Map.of(31111, 200L, 560, 50L, 562, 10L), MAX));
	}

	@Test
	public void soulreaperStacksAreScenarioNotFixed()
	{
		var axe = g(28338, 121, 125);
		var low = CrabOptimizerCalls.best(List.of(axe), GearCatalog.withSoulreaperStacks(MAX, 0), STRENGTH, false, 1).orElseThrow();
		var high = CrabOptimizerCalls.best(List.of(axe), GearCatalog.withSoulreaperStacks(MAX, 5), STRENGTH, false, 1).orElseThrow();
		assertTrue(high.xp > low.xp);
		assertEquals(5, GearCatalog.soulreaperStacks(MAX));
	}

	@Test
	public void auditEveryCataloguedRangedWeaponForCompatibleAmmo()
	{
		var missing = new ArrayList<String>();
		for (var w : OtherStyleOptimizer.ITEMS.values())
		{
			if (w.gear.getSlot() == GearSlot.WEAPON && w.matches(true) && !w.selfAmmo())
			{
				boolean any = OtherStyleOptimizer.ITEMS.values()
					.stream()
					.anyMatch(a -> a.gear.getSlot() == GearSlot.AMMO && OtherStyleOptimizer.compatibleAmmo(a, w));
				if (!any)
				{
					missing.add(w.gear.getId() + ": " + w.gear.getName());
				}
			}
		}
		System.out.println("Ranged compatibility gaps: " + missing);
		assertTrue("Every catalogued ranged weapon must have compatible ammunition or be self-ammo: " + missing, missing.isEmpty());
	}
}
