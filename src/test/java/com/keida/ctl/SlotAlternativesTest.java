package com.keida.ctl;

import static com.keida.ctl.GearCatalog.Slot;
import static com.keida.ctl.TrainingMath.Skill.STRENGTH;
import static com.keida.ctl.UpgradePlannerTest.*;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class SlotAlternativesTest
{

	@Test
	public void fixedSlotCostAndLegalStance()
	{
		var base = best(List.of(SCIM, TORTURE, CAPE));
		var ring = g(28307, 0, 12);
		var quotes = List.of(new UpgradePlanner.Quote(RANCOUR, 80_000_000), new UpgradePlanner.Quote(ring, 3_000_000));
		var owned = List.of(SCIM, TORTURE, CAPE, WHIP, AXE);
		var ids = Set.of(4587, 19553, 6570, 4151, 28810);
		assertTrue(SlotAlternativesCalls.compare(base, Slot.NECK, owned, ids, quotes, MAX, STRENGTH, false, 1, NONE, 20_000_000).isEmpty());
		var neck = SlotAlternativesCalls.compare(base, Slot.NECK, owned, ids, quotes, MAX, STRENGTH, false, 1, NONE, 80_000_000).get(0);
		assertEquals(80_000_000, neck.cost);
		assertEquals(29801, neck.item.entry.id);
		assertTrue(neck.result.gear.stream().anyMatch(g -> g.entry.id == 6570));
		assertTrue(neck.result.gear.stream().noneMatch(g -> g.entry.id == 19553));
		assertTrue(neck.result.xp > base.xp);
		var weapons = SlotAlternativesCalls.compare(base, Slot.WEAPON, owned, ids, quotes, MAX, STRENGTH, false, 1, NONE, 0);
		assertEquals(1, weapons.size());
		assertEquals(28810, weapons.get(0).item.entry.id);
		assertEquals(0, weapons.get(0).cost);
	}

	@Test
	public void twoHandedSwapRemovesShield()
	{
		var shield = g(22322, 20, 8);
		var base = best(List.of(SCIM, shield));
		var two = g(13263, 100, 100);
		var o = SlotAlternativesCalls.compare(
			base,
			Slot.WEAPON,
			List.of(SCIM, shield, two),
			Set.of(4587, 22322, 13263),
			List.of(),
			MAX,
			STRENGTH,
			false,
			1,
			NONE,
			0
		).get(0);
		assertEquals(13263, o.item.entry.id);
		assertTrue(o.result.gear.stream().noneMatch(g -> g.entry.slot == Slot.SHIELD));
	}

	@Test
	public void weaponComparisonOptimizesArmourAndTotalBudget()
	{
		var base = best(List.of(SCIM));
		var shield = g(22322, 20, 8);
		var scythe = g(22325, 110, 75);
		var neck = RANCOUR;
		var owned = List.of(SCIM, shield);
		var ids = Set.of(4587, 22322);
		var quotes = List.of(new UpgradePlanner.Quote(scythe, 80), new UpgradePlanner.Quote(neck, 20), new UpgradePlanner.Quote(AXE, 10));
		var fixed = SlotAlternativesCalls.compare(base, Slot.WEAPON, owned, ids, quotes, MAX, STRENGTH, false, 1, NONE, 100);
		var plans = SlotAlternativesCalls.optimizedWeapons(base, owned, ids, quotes, MAX, STRENGTH, false, 1, NONE, 100);
		var scythePlan = plans
			.stream()
			.filter(o -> o.item.entry.id == 22325)
			.findFirst()
			.orElseThrow();
		assertTrue(scythePlan.fullSetup);
		assertEquals(100, scythePlan.cost);
		assertEquals(2, scythePlan.purchases.size());
		assertTrue(scythePlan.result.gear.stream().anyMatch(g -> g.entry.id == 29801));
		assertFalse(scythePlan.result.gear.stream().anyMatch(g -> g.entry.slot == Slot.SHIELD));
		assertTrue(
			scythePlan.result.xp >
				fixed
					.stream()
					.filter(o -> o.item.entry.id == 22325)
					.findFirst()
					.orElseThrow()
					.result.xp
		);
		var axePlan = plans
			.stream()
			.filter(o -> o.item.entry.id == 28810)
			.findFirst()
			.orElseThrow();
		assertTrue(axePlan.result.gear.stream().anyMatch(g -> g.entry.id == 22322));
		var limited = SlotAlternativesCalls.optimizedWeapons(base, owned, ids, quotes, MAX, STRENGTH, false, 1, NONE, 79);
		assertTrue(limited.stream().noneMatch(o -> o.item.entry.id == 22325));
		assertTrue(plans.stream().allMatch(o -> o.cost <= 100));
	}
}
