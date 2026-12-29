package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleAcquisitionCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class CompetitiveGearTest
{

	@Test
	public void paintedBowMatchesOrdinaryShortbowAcrossLegalArrowsAndLevels()
	{
		var painted = ITEMS.get(34772);
		var normal = ITEMS.get(841);
		assertTrue(painted.ownedOnly());
		assertTrue(painted.gear.isTwoHanded());
		for (var ammo : StyleIndex.RANGED.slot(GearSlot.AMMO))
		{
			assertEquals(ammo.gear.getId() + "", compatibleAmmo(ammo, normal), compatibleAmmo(ammo, painted));
		}
		for (int level : new int[] { 1, 20, 60, 99 })
		{
			for (int id : new int[] { 882, 884 })
			{
				for (var stance : List.of(RangedStance.ACCURATE, RangedStance.RAPID))
				{
					var lv = new GearCatalog.Levels(99, 99, 99, level, 99, 99);
					var a = score(
						Map.of(GearSlot.WEAPON, normal, GearSlot.AMMO, ITEMS.get(id)),
						true,
						lv,
						false,
						PrayerBonuses.NONE,
						1,
						null,
						0,
						Map.of(id, 5L),
						false,
						stance
					);
					var b = score(
						Map.of(GearSlot.WEAPON, painted, GearSlot.AMMO, ITEMS.get(id)),
						true,
						lv,
						false,
						PrayerBonuses.NONE,
						1,
						null,
						0,
						Map.of(id, 5L),
						false,
						stance
					);
					if (a == null)
					{
						assertNull(b);
						continue;
					}
					assertNotNull(b);
					assertEquals(a.xp, b.xp, 1e-9);
					assertEquals(a.upkeep, b.upkeep, 1e-9);
					assertEquals(a.result.getAttackSpeed(), b.result.getAttackSpeed());
				}
			}
		}
		assertNull(score(Map.of(GearSlot.WEAPON, painted), true, XpBenchmark.MAX, false, PrayerBonuses.NONE, 1, null, 0, Map.of()));
		assertFalse(compatibleAmmo(ITEMS.get(886), painted));
	}

	@Test
	public void starterAccessoryIsPurchasableAndQuestSpearRetainsControlledStances()
	{
		var sight = ITEMS.get(34762);
		assertFalse(sight.ownedOnly());
		assertEquals(10, sight.gear.getOffensive().getRanged());
		var novice = new GearCatalog.Levels(1, 1, 1, 1, 1, 10);
		assertTrue(sight.eligible(novice, true));
		assertFalse(sight.eligible(novice, false));
		assertEquals(1500, acquisition(sight, Set.of(), Map.of(34762, 1500L), novice));
		var sunspear = GearCatalog.ITEMS.get(33722);
		assertTrue(sunspear.twoHanded);
		assertEquals(5, sunspear.ticks);
		assertEquals(4, sunspear.styles.size());
		assertEquals(
			3,
			sunspear.styles
				.stream()
				.filter(s -> s.stance == TrainingMath.Stance.CONTROLLED)
				.count()
		);
		var painted = GearCatalog.ITEMS.get(34766);
		assertTrue(novice.permits(painted));
		assertEquals(4, painted.ticks);
		assertTrue(GearExplanation.scopeNote(33722).contains("no vampyre affinity"));
		for (int id : new int[] { 33800, 33801, 9419 })
		{
			assertFalse(ITEMS.containsKey(id));
			assertFalse(GearCatalog.ITEMS.containsKey(id));
		}
	}

	@Test
	public void barbedCompatibilityUsesTheReviewedBronzeTierNotAnOpalIdentity()
	{
		var barbed = ITEMS.get(881);
		assertEquals(12, barbed.gear.getBonuses().getRangedStrength());
		for (var w : StyleIndex.RANGED.slot(GearSlot.WEAPON))
		{
			// Exact current CTL compatibility assumption: compare against
			// bronze-tier ammunition, not a claim of live game verification.
			if (w.gear.getId() == 767 || w.gear.getId() == 837)
			{
				assertFalse(compatibleAmmo(barbed, w));
				continue;
			}
			assertEquals(w.gear.getId() + "", compatibleAmmo(ITEMS.get(877), w), compatibleAmmo(barbed, w));
		}
	}
}
