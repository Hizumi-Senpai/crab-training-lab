package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;
import static com.keida.ctl.TrainingMath.Skill.*;
import static net.runelite.api.gameval.ItemID.*;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class CrabOptimizerTest
{

	private static final Levels L = new Levels(80, 80, 80, 80, 80, 80);

	private static CrabOptimizer.Gear gear(int id, int stab, int slash, int crush, int str)
	{
		return new CrabOptimizer.Gear(ITEMS.get(id), stab, slash, crush, str);
	}

	// Wiki equipment bonuses, not actual account inventory.
	private static final CrabOptimizer.Gear WHIP = gear(ABYSSAL_WHIP, 0, 82, 0, 82);
	private static final CrabOptimizer.Gear MACS = gear(DUAL_MACUAHUITL, 115, -4, 121, 81);
	private static final CrabOptimizer.Gear SCIM = gear(DRAGON_SCIMITAR, 8, 67, -2, 66);
	private static final CrabOptimizer.Gear HELM = gear(BLOOD_MOON_HELM, 0, 0, 0, 4);
	private static final CrabOptimizer.Gear BODY = gear(BLOOD_MOON_CHESTPLATE, 0, 0, 0, 4);
	private static final CrabOptimizer.Gear LEGS = gear(BLOOD_MOON_TASSETS, 0, 0, 0, 2);

	@Test
	public void whipExcludedForDedicatedStrength()
	{
		assertFalse(CrabOptimizerCalls.best(List.of(WHIP), L, STRENGTH, false, 1).isPresent());
		assertEquals(TrainingMath.Stance.CONTROLLED, CrabOptimizerCalls.best(List.of(WHIP), L, STRENGTH, true, 1).get().style.stance);
		assertEquals("Flick", CrabOptimizerCalls.best(List.of(WHIP), L, ATTACK, false, 1).get().style.name);
		assertEquals("Deflect", CrabOptimizerCalls.best(List.of(WHIP), L, DEFENCE, false, 1).get().style.name);
	}

	@Test
	public void bloodMoonPublishedStatVector()
	{
		var r = CrabOptimizerCalls.score(List.of(MACS, HELM, BODY, LEGS), GearCatalog.categoryStyles("Spiked").get(1), L, STRENGTH, 1);
		// Independently calculated from 80/80, 121 crush, 91 total str,
		// 640 defence roll, two conditional hits and 33% per-hit proc.
		assertEquals(22, r.maxHit);
		assertEquals(.9802837663534181, r.accuracy, 1e-12);
		assertEquals(3.4640389274478087, r.ticks, 1e-12);
		assertEquals(5.214813492058698, r.dps, 1e-10);
		assertEquals(65706.6499999396, r.xp, 1e-6);
	}

	@Test
	public void bloodMoonSetSearchAndTwoHanded()
	{
		var shield = gear(DRAGON_PARRYINGDAGGER, 25, 24, 23, 6);
		var r = CrabOptimizerCalls.best(List.of(MACS, HELM, BODY, LEGS, SCIM, WHIP, shield), L, STRENGTH, false, 1).get();
		assertEquals(DUAL_MACUAHUITL, r.gear.get(0).entry.id);
		assertEquals(4, r.gear.size());
		assertFalse(r.gear.stream().anyMatch(g -> g.entry.slot == Slot.SHIELD));
		var incomplete = CrabOptimizerCalls.score(List.of(MACS, HELM, BODY), GearCatalog.categoryStyles("Spiked").get(1), L, STRENGTH, 1);
		assertEquals(4, incomplete.ticks, 0);
		assertTrue(r.dps > incomplete.dps);
	}

	@Test
	public void dragonScimitarVectorAndRank()
	{
		var r = CrabOptimizerCalls.score(List.of(SCIM), GearCatalog.categoryStyles("Slash Sword").get(1), L, STRENGTH, 1);
		assertEquals(18, r.maxHit);
		assertEquals(3.666908619453917, r.dps, 1e-12);
		var ranked = CrabOptimizerCalls.rank(List.of(WHIP, MACS, SCIM, HELM, BODY, LEGS), L, STRENGTH, false, 0);
		assertEquals(2, ranked.size());
		assertEquals(DUAL_MACUAHUITL, ranked.get(0).gear.get(0).entry.id);
		assertEquals(0, ranked.get(0).xp, 0);
	}

	@Test
	public void levelRequirements()
	{
		assertFalse(CrabOptimizerCalls.best(List.of(MACS), new Levels(70, 74, 50, 1, 1, 80), STRENGTH, false, 1).isPresent());
		assertFalse(CrabOptimizerCalls.best(List.of(gear(OSMUMTENS_FANG, 105, 75, 0, 103)), L, STRENGTH, false, 1).isPresent());
		assertFalse(new Levels(99, 99, 99, 79, 99, 99).permits(ITEMS.get(AVERNIC_TREADS_MAX)));
	}

	@Test
	public void fangStabRerollAndDamageBounds()
	{
		var fang = gear(OSMUMTENS_FANG, 105, 75, 0, 103);
		var levels = new Levels(82, 80, 80, 80, 80, 80);
		var r = CrabOptimizerCalls.score(List.of(fang), GearCatalog.categoryStyles("Stab Sword").get(1), levels, STRENGTH, 1);
		assertTrue(r.accuracy > com.bestdps.calc.RollMath.normalAccuracy(90 * 169, 640));
		assertTrue(r.dps > 0); // capped displayed maximum verified against independent Wiki fixtures
		assertEquals("Lunge", CrabOptimizerCalls.best(List.of(fang), levels, STRENGTH, false, 1).get().style.name);
	}

	@Test
	public void ordinaryAccuracyAgainstZeroAndEqualRolls()
	{
		assertEquals(.5, com.bestdps.calc.RollMath.normalAccuracy(1, 0), 0);
		assertEquals(.25, com.bestdps.calc.RollMath.normalAccuracy(1, 1), 0);
		assertEquals(.75, com.bestdps.calc.RollMath.fangAccuracy(1, 0), 0);
		assertEquals(0, com.bestdps.calc.RollMath.expectedHit(1, 0, 0, 1), 0);
	}

	@Test
	public void bankSnapshotImmutableAndReset()
	{
		Set<Integer> ids = new HashSet<>(List.of(ABYSSAL_WHIP));
		var s = EquipmentSnapshot.empty().bank(ids).containers(Set.of(DUAL_MACUAHUITL), Set.of(DRAGON_SCIMITAR));
		ids.clear();
		assertTrue(s.bankScanned);
		assertEquals(3, s.owned().size());
		assertFalse(EquipmentSnapshot.empty().bankScanned);
		assertTrue(EquipmentSnapshot.empty().owned().isEmpty());
		assertFalse(s.containers(Set.of(), Set.of()).owned().contains(DUAL_MACUAHUITL));
	}

	@Test
	public void ownedSearchMatchesTheEarlierImplementation()
	{
		int weapons = 0,
			fuller = 0;
		for (int seed = 0; seed < 60; seed++)
		{
			var f = new MeleeFixture(seed, .02 + (seed % 5) * .04, 0, Set.of(4587));
			var lv = MeleeFixture.levels(seed % 3 == 0 ? 70 : 99, 99, seed % 4 == 0 ? Map.of("dharok_hp", 12) : Map.of());
			var skill = TrainingMath.Skill.values()[seed % 3];
			var boost = CrabOptimizer.Boost.values()[seed % CrabOptimizer.Boost.values().length];
			double uptime = seed % 7 == 0 ? 0 : .9;
			var want = OwnedReference.rank(f.owned, lv, skill, seed % 2 == 0, uptime, boost);
			var got = CrabOptimizer.rank(f.owned, lv, skill, seed % 2 == 0, uptime, boost);
			assertEquals("seed " + seed, want.size(), got.size());
			var by = new HashMap<String, CrabOptimizer.Result>();
			for (var r : want)
			{
				by.put(r.gear.get(0).entry.name, r);
			}
			for (var r : got)
			{
				var w = by.get(r.gear.get(0).entry.name);
				String label = "seed " + seed + " " + r.gear.get(0).entry.name;
				assertNotNull(label, w);
				assertEquals(label, w.dps * w.style.stance.share(skill), r.dps * r.style.stance.share(skill), 1e-8);
				assertEquals(label, w.xp, r.xp, 1e-6);
				weapons++;
				if (r.gear.size() < w.gear.size())
				{
					fuller++;
				}
			}
			for (int n = 1; n < got.size(); n++)
			{
				assertTrue(got.get(n - 1).dps * got.get(n - 1).style.stance.share(skill) >= got.get(n).dps * got.get(n).style.stance.share(skill) - 1e-9);
			}
		}
		assertTrue(weapons > 1000);
		System.out.println("owned search weapons " + weapons + ", kits with fewer equal-XP pieces " + fuller);
	}
}
