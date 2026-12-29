package com.keida.ctl;

import static com.keida.ctl.UpgradePlannerTest.*;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class GearExplanationTest
{
	@Test
	public void sourceDistinguishesOwnedPurchasedAndUnknown()
	{
		var snapshot = EquipmentSnapshot.empty()
			.restore(new SavedState.Bank(System.currentTimeMillis(), Set.of(30750)))
			.containers(Set.of(4587), Set.of(4151));
		assertTrue(GearExplanation.source(4587, snapshot, List.of()).startsWith("Equipped"));
		assertTrue(GearExplanation.source(4151, snapshot, List.of()).startsWith("Inventory"));
		assertTrue(GearExplanation.source(30750, snapshot, List.of()).contains("may be stale"));
		assertTrue(GearExplanation.source(28810, snapshot, List.of()).startsWith("Unknown"));
		assertTrue(GearExplanation.source(28810, snapshot, List.of(new UpgradePlanner.Quote(AXE, 2_000_000))).contains("2,000,000 GP"));
	}

	@Test
	public void missingLevelsAndSlotExplanation()
	{
		var lv = new GearCatalog.Levels(80, 90, 77, 99, 99, 99);
		assertEquals(List.of("Attack 82 (you: 80)"), GearExplanation.missingLevels(GearCatalog.ITEMS.get(26219), lv));
		assertEquals(List.of("Defence 78 (you: 77)"), GearExplanation.missingLevels(GearCatalog.ITEMS.get(30750), lv));
		var text = GearExplanation.selected(
			best(List.of(SCIM)),
			GearCatalog.Slot.WEAPON,
			EquipmentSnapshot.empty().containers(Set.of(4587), Set.of()),
			List.of()
		);
		assertTrue(text.contains("Dragon scimitar"));
		assertTrue(text.contains("melee strength"));
		assertTrue(text.contains("Equipped"));
	}

	@Test
	public void scytheRequirementsAndRingUnlockTooltip()
	{
		var scythe = GearCatalog.ITEMS.get(22325);
		var low = new GearCatalog.Levels(79, 89, 99, 99, 99, 99);
		assertFalse(low.permits(scythe));
		assertTrue(GearExplanation.requirements(scythe).contains("80 Attack"));
		assertTrue(GearExplanation.requirements(scythe).contains("90 Strength"));
		assertEquals(List.of("Attack 80 (you: 79)", "Strength 90 (you: 89)"), GearExplanation.missingLevels(scythe, low));
		var ring = GearCatalog.ITEMS.get(28307);
		var text = GearExplanation.tooltip(
			ring,
			EquipmentSnapshot.empty(),
			List.of(new UpgradePlanner.Quote(g(28307, 0, 12), 90_000_000)),
			MAX,
			Map.of(28307, "Defeat Vardorvis")
		);
		assertTrue(text.contains("90,000,000 GP"));
		assertTrue(text.contains("Unlock needed: Defeat Vardorvis"));
		assertTrue(GearExplanation.requirements(GearCatalog.ITEMS.get(28316)).contains("Whisperer"));
		assertTrue(low.permits(GearCatalog.ITEMS.get(13121)));
	}

	@Test
	public void reviewedAdditionalEquipmentRequirements()
	{
		var claws = GearCatalog.ITEMS.get(29577);
		assertTrue(claws.twoHanded);
		assertEquals(4, claws.ticks);
		assertTrue(new GearCatalog.Levels(60, 1, 1, 1, 1, 10).permits(claws));
		assertFalse(new GearCatalog.Levels(59, 99, 99, 99, 99, 99).permits(claws));
		var cape = GearCatalog.ITEMS.get(29289);
		assertTrue(new GearCatalog.Levels(1, 1, 50, 60, 1, 10).permits(cape));
		assertFalse(new GearCatalog.Levels(99, 99, 50, 59, 99, 99).permits(cape));
	}

	@Test
	public void reviewedSingleTargetAndRewardGearRequirements()
	{
		var h = GearCatalog.ITEMS.get(34027);
		assertNotNull(h);
		assertTrue(h.twoHanded);
		assertEquals(6, h.ticks);
		assertEquals(4, h.styles.size());
		assertFalse(new GearCatalog.Levels(74, 99, 99, 99, 99, 99).permits(h));
		assertTrue(new GearCatalog.Levels(75, 1, 1, 1, 1, 10).permits(h));
		assertTrue(GearExplanation.scopeNote(34027).contains("no secondary cleave XP"));
		for (int id = 6773; id <= 6779; id++)
		{
			var w = GearCatalog.ITEMS.get(id);
			assertTrue(w.twoHanded);
			assertEquals(5, w.ticks);
			assertEquals(3, w.styles.size());
		}
		for (int id = 13141; id <= 13144; id++)
		{
			var w = GearCatalog.ITEMS.get(id);
			assertFalse(w.twoHanded);
			assertEquals(5, w.ticks);
			assertEquals(3, w.styles.size());
		}
		for (int id : new int[] { 25171, 28945 })
		{
			int d = id == 25171 ? 30 : 75;
			var low = new GearCatalog.Levels(99, 99, d - 1, 99, 99, 99);
			var high = new GearCatalog.Levels(99, 99, d, 99, 99, 99);
			assertFalse(low.permits(GearCatalog.ITEMS.get(id)));
			assertTrue(high.permits(GearCatalog.ITEMS.get(id)));
			var item = OtherStyleOptimizer.ITEMS.get(id);
			assertTrue(item.ownedOnly());
			assertFalse(item.eligible(low, true));
			assertTrue(item.eligible(high, true));
		}
		var echo = OtherStyleOptimizer.ITEMS.get(28945);
		assertEquals(4, echo.gear.getBonuses().getPrayer());
		assertEquals(3, echo.gear.getBonuses().getStrength());
		assertTrue(GearExplanation.scopeNote(28945).contains("recoil disabled"));
	}

	/** Players never see the tables' own names, such as "final_dawn 1". */
	@Test
	public void requirementsAreWrittenInWords()
	{
		var lv = new GearCatalog.Levels(1, 1, 1, 1, 1, 10);
		var texts = new TreeSet<String>();
		for (var e : GearCatalog.ITEMS.values())
		{
			texts.add(GearExplanation.requirements(e));
			texts.addAll(GearExplanation.missingLevels(e, lv));
		}
		for (var i : OtherStyleOptimizer.ITEMS.values())
		{
			texts.add(i.requirements());
			texts.add(i.missingRequirements(lv));
		}
		for (String text : texts)
		{
			assertFalse(text, text.contains("_"));
			assertFalse(text, text.matches(".*(^|, )\\d+ [a-z].*"));
		}
		assertEquals("60 Attack, Complete The Final Dawn", GearExplanation.requirements(named("Arkan blade")));
		assertEquals(List.of("Attack 60 (you: 1)", "Complete The Final Dawn"), GearExplanation.missingLevels(named("Arkan blade"), lv));
	}

	private static GearCatalog.Entry named(String name)
	{
		return GearCatalog.ITEMS.values().stream().filter(e -> e.name.equals(name)).findFirst().orElseThrow();
	}
}
