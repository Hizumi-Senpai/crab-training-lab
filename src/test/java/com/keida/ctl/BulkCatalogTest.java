package com.keida.ctl;

import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class BulkCatalogTest
{

	private static final GearCatalog.Levels MAX = new GearCatalog.Levels(99, 99, 99, 99, 99, 99);

	private static OtherStyleOptimizer.Item item(int id)
	{
		return Objects.requireNonNull(OtherStyleOptimizer.ITEMS.get(id));
	}

	@Test
	public void entireFellingAxeFamilyUsesOrdinaryMeleeCombat()
	{
		int[] ids = { 28196, 28199, 28202, 28205, 28208, 28211, 28214, 28217, 28226 };
		int[] levels = { 1, 1, 5, 10, 20, 30, 40, 60, 65 };
		for (int i = 0; i < ids.length; i++)
		{
			var e = GearCatalog.ITEMS.get(ids[i]);
			assertNotNull(e);
			assertEquals(levels[i], e.a);
			assertEquals(7, e.ticks);
			assertTrue(e.twoHanded);
			assertTrue(e.extra.isEmpty());
			assertTrue(MAX.permits(e));
			assertFalse(new GearCatalog.Levels(levels[i] - 1, 99, 99, 99, 99, 99).permits(e));
			assertTrue(e.styles.stream().anyMatch(s -> s.stance == TrainingMath.Stance.AGGRESSIVE));
		}
	}

	@Test
	public void ordinaryFamiliesAndRewardOwnership()
	{
		for (int id : new int[] { 577, 579, 581, 7390, 7392, 7394, 7396, 12449, 12451, 12453, 12455 })
		{
			assertTrue(item(id).eligible(new GearCatalog.Levels(1, 1, 1, 1, 1, 10), false));
		}
		for (int id : new int[] { 1063, 1095, 1129, 1167, 23381, 23384 })
		{
			assertTrue(item(id).eligible(new GearCatalog.Levels(1, 1, 1, 1, 1, 10), true));
		}
		for (int id : new int[] { 6106, 6107, 6108, 6109, 6110, 6111, 9068, 9069, 9070, 9071, 9072, 9073, 9074, 3842, 3844, 12610, 12612 })
		{
			assertTrue(item(id).ownedOnly());
		}
		for (int id : new int[] { 26531, 26533, 26535, 26537, 26539 })
		{
			assertFalse(item(id).eligible(new GearCatalog.Levels(99, 99, 19, 99, 40, 99), false));
			assertFalse(item(id).eligible(new GearCatalog.Levels(99, 99, 20, 99, 39, 99), false));
			assertTrue(item(id).eligible(new GearCatalog.Levels(99, 99, 20, 99, 40, 99), false));
		}
		assertFalse(item(30073).eligible(new GearCatalog.Levels(99, 99, 39, 70, 99, 99), true));
		assertTrue(item(30073).eligible(new GearCatalog.Levels(99, 99, 40, 70, 99, 99), true));
		assertTrue(item(30082).eligible(new GearCatalog.Levels(99, 99, 1, 70, 99, 99), true));
	}

	@Test
	public void cosmeticCrossbowsHaveIdenticalProjectileAndXpModels()
	{
		for (int[] pair : new int[][] {
			{ 9185, 26486 },
			{ 21902, 28053 },
			{ 21012, 25916 },
			{ 21012, 25918 },
		})
		{
			var base = item(pair[0]);
			var variant = item(pair[1]);
			assertTrue(variant.ownedOnly());
			assertEquals(base.r, variant.r);
			for (var ammo : OtherStyleOptimizer.ITEMS.values())
			{
				if (ammo.gear.getSlot() == GearSlot.AMMO)
				{
					assertEquals(
						base.gear.getName() + ": " + ammo.gear.getName(),
						OtherStyleOptimizer.compatibleAmmo(ammo, base),
						OtherStyleOptimizer.compatibleAmmo(ammo, variant)
					);
				}
			}
			var ammo = item(9144);
			var prices = Map.of(9144, 100L);
			var a = StyleScoring.score(Map.of(GearSlot.WEAPON, base, GearSlot.AMMO, ammo), true, MAX, false, PrayerBonuses.NONE, 1, null, 0, prices);
			var b = StyleScoring.score(Map.of(GearSlot.WEAPON, variant, GearSlot.AMMO, ammo), true, MAX, false, PrayerBonuses.NONE, 1, null, 0, prices);
			assertNotNull(a);
			assertNotNull(b);
			assertEquals(a.xp, b.xp, 1e-9);
			assertEquals(a.upkeep, b.upkeep, 1e-9);
			assertFalse(StyleAcquisition.owns(Set.of(pair[0]), pair[1]));
		}
	}

	@Test
	public void nonstandardAndLockedVariantsStayExcluded()
	{
		for (int id : new int[] { 24143, 24135, 28957, 34619, 34611, 33021, 33023, 26753 })
		{
			assertFalse("Melee " + id, GearCatalog.ITEMS.containsKey(id));
			assertFalse("Ranged/Magic " + id, OtherStyleOptimizer.ITEMS.containsKey(id));
		}
	}
}
