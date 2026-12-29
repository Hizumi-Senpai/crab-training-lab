package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

/** Independent arithmetic against documented base stats/attack cycles.
 * These are supplemental source-based witnesses, NOT imported Wiki
 * calculator vectors or live in-game verification. */
public class SupplementalWeaponEvidenceTest
{

	private static double chance(int roll)
	{
		return 1 - 642.0 / (2 * (roll + 1));
	}

	private static int max(int level, int bonus)
	{
		return (level * (bonus + 64) + 320) / 640;
	}

	private static double mean(int maximum)
	{
		double sum = 0;
		for (int n = 0; n <= maximum; n++)
		{
			sum += Math.max(n, 1);
		}
		return sum / (maximum + 1);
	}

	private static double meanTwo(int maximum)
	{
		double sum = 0;
		for (int a = 0; a <= maximum; a++)
		{
			for (int b = 0; b <= maximum; b++)
			{
				sum += Math.max(1, Math.max(a, b));
			}
		}
		return sum / ((maximum + 1.0) * (maximum + 1.0));
	}

	@Test
	public void barbedBoltsWithBronzeCrossbowIndependentAttackAndXp()
	{
		// Wiki Bronze crossbow: +18 accuracy, 6 ticks / 5 rapid.
		// Wiki Bolts: +12 ranged strength. Crab model: level 1, zero bonuses.
		var kit = Map.of(GearSlot.WEAPON, ITEMS.get(9174), GearSlot.AMMO, ITEMS.get(881));
		for (int level : new int[] { 1, 40, 99 })
		{
			for (var stance : List.of(RangedStance.RAPID, RangedStance.ACCURATE))
			{
				var lv = new GearCatalog.Levels(99, 99, 99, level, 99, 99, Map.of());
				int effective = level + 8 + (stance == RangedStance.ACCURATE ? 3 : 0);
				int max = max(effective, 12),
					ticks = stance == RangedStance.RAPID ? 5 : 6;
				double accuracy = chance(effective * 82),
					hit = max == 0 ? 0 : mean(max) * accuracy;
				var p = score(kit, true, lv, false, PrayerBonuses.NONE, 1, null, 0, Map.of(881, 100L), false, stance);
				if (max == 0)
				{
					assertNull(p);
					continue;
				}
				assertNotNull(p);
				assertEquals(max, p.result.getMaxHit());
				assertEquals(ticks, p.result.getAttackSpeed());
				assertEquals(accuracy, p.result.getAccuracy(), 1e-9);
				assertEquals(hit, p.result.getExpectedHit(), 1e-9);
				assertEquals((hit * 3.5 * 6000) / ticks, p.xp, 1e-7);
			}
		}
	}

	@Test
	public void bothObligatorStatesHaveIndependentStanceWitnesses()
	{
		// +120 crush / +40 strength, 85 Attack, 5-tick Thrust / 3-tick Smash.
		// Retain existing size-before-rolls assumption for the equal-defence size-5 crab.
		for (int id : new int[] { 34715, 34717 })
		{
			for (int level : new int[] { 85, 99 })
			{
				var e = GearCatalog.ITEMS.get(id);
				var gear = new CrabOptimizer.Gear(e, 22, -8, 120, 40, 0, 16, 0, 3, 3);
				var lv = new GearCatalog.Levels(level, level, 99, 99, 99, 99, Map.of());
				for (var stance : e.styles)
				{
					boolean thrust = !stance.name.equals("Smash"),
						charged = id == 34715 && thrust;
					boolean accurate = stance.stance == TrainingMath.Stance.ACCURATE;
					int attack = level + 8 + (accurate ? 3 : 0),
						strength = level + 8 + (accurate ? 0 : 3);
					int max = max(strength, 40);
					if (charged)
					{
						max = (max * 14) / 10;
					}
					double accuracy = chance(attack * 184),
						hit = accuracy * (charged ? meanTwo(max) : mean(max));
					int ticks = thrust ? 5 : 3;
					var skill = accurate ? TrainingMath.Skill.ATTACK : TrainingMath.Skill.STRENGTH;
					var result = CrabOptimizerCalls.score(List.of(gear), stance, lv, skill, 1);
					assertEquals(max, result.maxHit);
					assertEquals(ticks, result.ticks, 0);
					assertEquals(accuracy, result.accuracy, 1e-9);
					assertEquals(hit / (ticks * .6), result.dps, 1e-9);
					assertEquals((hit * 3.5 * 6000) / ticks, result.xp, 1e-7);
				}
			}
		}
	}
}
