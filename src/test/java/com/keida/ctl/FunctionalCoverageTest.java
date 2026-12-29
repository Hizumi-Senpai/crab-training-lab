package com.keida.ctl;

import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class FunctionalCoverageTest
{

	static final GearCatalog.Levels MAX = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 99, "dragon_slayer", 1));

	static OtherStyleOptimizer.Item item(int id)
	{
		return Objects.requireNonNull(OtherStyleOptimizer.ITEMS.get(id));
	}

	@Test
	public void unrelatedMetalArmourNotInRangedMagicCandidates()
	{
		for (int id : new int[] { 1117, 1127, 1155, 1189, 1075 })
		{
			assertNotNull(GearCatalog.ITEMS.get(id));
			assertFalse(OtherStyleOptimizer.ITEMS.containsKey(id));
		}
	}

	@Test
	public void prayerGearRecognizedWithoutInventingDirectXp()
	{
		for (int id : new int[] { 542, 544, 1718, 3840, 12601, 12598, 19997, 22954 })
		{
			assertNotNull(GearCatalog.ITEMS.get(id));
			assertTrue(item(id).matches(true));
			assertTrue(item(id).matches(false));
			assertTrue(item(id).gear.getBonuses().getPrayer() > 0);
		}
		var spell = Spell.STRIKE;
		var base = StyleScoring.score(Map.of(GearSlot.WEAPON, item(1381)), false, MAX, false, PrayerBonuses.NONE, 1, spell, 0, Map.of());
		var robe = StyleScoring.score(
			Map.of(GearSlot.WEAPON, item(1381), GearSlot.BODY, item(544)),
			false,
			MAX,
			false,
			PrayerBonuses.NONE,
			1,
			spell,
			0,
			Map.of()
		);
		assertEquals(base.xp, robe.xp, 1e-9);
		assertFalse(item(5574).eligible(MAX, true));
		var unlocked = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 99, "recruitment_drive", 1, "slug_menace", 1));
		for (int id : new int[] { 5574, 5575, 5576, 9672, 9674, 9676, 9678 })
		{
			assertTrue(item(id).eligible(unlocked, true));
			assertTrue(item(id).ownedOnly());
		}
	}

	@Test
	public void poisonVariantsRetainNormalAttackXpAndDistinctSupplyCost()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99);
		var base = item(882);
		var poison = item(883);
		var bow = item(841);
		assertTrue(OtherStyleOptimizer.compatibleAmmo(poison, bow));
		assertFalse(OtherStyleOptimizer.compatibleAmmo(poison, item(837)));
		var a = StyleScoring.score(Map.of(GearSlot.WEAPON, bow, GearSlot.AMMO, base), true, lv, false, PrayerBonuses.NONE, 1, null, 0, Map.of(882, 10L));
		var b = StyleScoring.score(Map.of(GearSlot.WEAPON, bow, GearSlot.AMMO, poison), true, lv, false, PrayerBonuses.NONE, 1, null, 0, Map.of(883, 20L));
		assertNotNull(a);
		assertNotNull(b);
		assertEquals(a.xp, b.xp, 1e-9);
		assertEquals(2 * a.upkeep, b.upkeep, 1e-9);
		assertFalse(StyleAcquisition.owns(Set.of(882), 883));
		var dagger = GearCatalog.ITEMS.get(1215);
		var poisoned = GearCatalog.ITEMS.get(1231);
		assertNotNull(poisoned);
		assertEquals(dagger.ticks, poisoned.ticks);
		assertEquals(dagger.a, poisoned.a);
		assertNotNull(OtherStyleOptimizer.THROWN.get(812));
		assertTrue(OtherStyleOptimizer.compatibleAmmo(item(812), item(31575)));
		assertFalse(OtherStyleOptimizer.compatibleAmmo(item(816), item(31575)));
		assertTrue(OtherStyleOptimizer.compatibleAmmo(item(816), item(31579)));
	}

	@Test
	public void darkBowUsesTwoArrowsAndActualUnlocks()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99);
		for (int id : new int[] { 11235, 12765, 12766, 12767, 12768 })
		{
			var p = StyleScoring.score(
				Map.of(GearSlot.WEAPON, item(id), GearSlot.AMMO, item(11212)),
				true,
				lv,
				false,
				PrayerBonuses.NONE,
				1,
				null,
				0,
				Map.of(11212, 100L)
			);
			assertNotNull(p);
			assertEquals((6000.0 / p.result.getAttackSpeed()) * 200, p.upkeep, 1e-8);
		}
		var hasta = GearCatalog.ITEMS.get(11367);
		var lance = GearCatalog.ITEMS.get(22978);
		assertNotNull(hasta);
		assertNotNull(lance);
		assertEquals(78, lance.a);
		assertFalse(lv.permits(hasta));
		assertFalse(lv.permits(lance));
		var unlocked = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("barbarian_smithing", 1));
		assertTrue(unlocked.permits(hasta));
		assertTrue(unlocked.permits(lance));
		assertNotNull(GearCatalog.ITEMS.get(11379));
		assertTrue(item(11865).eligible(lv, true));
		assertTrue(item(11865).eligible(lv, false));
	}

	@Test
	public void lowLevelWeaponsNotDismissed()
	{
		for (int id : new int[] { 1321, 1323, 1291, 1293, 1422, 1420, 1337, 1335, 1307, 1309, 1375, 1363 })
		{
			var entry = GearCatalog.ITEMS.get(id);
			assertNotNull(entry);
			assertTrue(MAX.permits(entry));
			assertTrue(entry.ticks > 0);
		}
		var seercull = item(6724);
		assertTrue(seercull.eligible(MAX, true));
		assertTrue(OtherStyleOptimizer.compatibleAmmo(item(892), seercull));
		assertFalse(OtherStyleOptimizer.compatibleAmmo(item(11212), seercull));
	}
}
