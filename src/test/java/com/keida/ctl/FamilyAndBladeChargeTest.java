package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class FamilyAndBladeChargeTest
{

	private static final GearCatalog.Levels LV = new GearCatalog.Levels(99, 98, 99, 99, 99, 99, Map.of("elves", 1));

	private static CrabOptimizer.Gear blade(int id)
	{
		return new CrabOptimizer.Gear(GearCatalog.ITEMS.get(id), 55, 100, 0, 93);
	}

	@Test
	public void questWeaponsAndEventRewardsKeepActualCombatProfiles()
	{
		var low = new GearCatalog.Levels(1, 1, 1, 1, 1, 10);
		for (int id : new int[] { 278, 746, 747, 11709 })
		{
			var e = GearCatalog.ITEMS.get(id);
			assertNotNull(e);
			assertTrue(low.permits(e));
			assertEquals(4, e.ticks);
		}
		var bow = ITEMS.get(11708);
		assertTrue(bow.ownedOnly());
		assertTrue(compatibleAmmo(ITEMS.get(882), bow));
		assertTrue(compatibleAmmo(ITEMS.get(884), bow));
		assertFalse(compatibleAmmo(ITEMS.get(886), bow));
		var p = score(Map.of(GearSlot.WEAPON, bow, GearSlot.AMMO, ITEMS.get(884)), true, LV, false, PrayerBonuses.NONE, 1, null, 0, Map.of());
		assertNotNull(p);
		assertEquals(5, p.result.getAttackSpeed());
		assertTrue(p.xp > 0);
		var staff = ITEMS.get(11709);
		assertTrue(staff.ownedOnly());
		var magic = score(Map.of(GearSlot.WEAPON, staff), false, LV, false, PrayerBonuses.NONE, 1, Spell.FIRE_STRIKE, 0, Map.of());
		assertNotNull(magic);
		assertEquals(5, magic.result.getAttackSpeed());
		assertTrue(magic.xp > 0);
		for (int id : new int[] { 7806, 7807, 7808, 7809, 24617, 24619, 22516, 23907, 22547, 27652, 11707 })
		{
			assertFalse(GearCatalog.ITEMS.containsKey(id));
			assertFalse(ITEMS.containsKey(id));
		}
	}

	@Test
	public void saeldorChargeCostDistinguishesCorruption()
	{
		var prices = new TrainingUpkeep.Prices(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, Map.of(23959, 1500000L));
		for (int id : new int[] { 23995, 24551, 25870, 25872, 25874, 25876, 25878, 25880, 25882 })
		{
			var gear = blade(id);
			var r = CrabOptimizerCalls.score(List.of(gear), gear.entry.styles.get(1), LV, TrainingMath.Skill.STRENGTH, .8);
			var ledger = TrainingResources.melee(r, .8, false, false, 0);
			if (id == 23995)
			{
				assertEquals(120000, TrainingResources.meleeWeaponCost(r, .8, prices), 1e-7);
				assertEquals(120000, TrainingResourcesTest.cost(ledger, prices.weaponPrices()), 1e-7);
				assertTrue(Double.isNaN(TrainingResources.meleeWeaponCost(r, .8, new TrainingUpkeep.Prices(0, 0, 0, 0, 0, 0))));
			}
			else
			{
				assertEquals(0, TrainingResources.meleeWeaponCost(r, .8, prices), 0);
			}
		}
	}
}
