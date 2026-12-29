package com.keida.ctl;

import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class KitchenGearTest
{

	static GearCatalog.Levels lv(int attack, int magic, int stage)
	{
		return new GearCatalog.Levels(attack, 99, 99, 99, magic, 99, Map.of("rfd_equip_stage", stage));
	}

	@Test
	public void kitchenWeaponsHaveSeparateEquipGatesAndSpeeds()
	{
		int[][] rows = {
			{ 7433, 0, 1, 5 },
			{ 7435, 0, 2, 4 },
			{ 7437, 5, 3, 4 },
			{ 7439, 10, 4, 7 },
			{ 7441, 20, 5, 6 },
			{ 7443, 30, 6, 5 },
			{ 7445, 40, 7, 5 },
			{ 7447, 40, 8, 4 },
			{ 7449, 40, 9, 6 },
			{ 7451, 40, 9, 4 },
		};
		for (int[] r : rows)
		{
			var e = GearCatalog.ITEMS.get(r[0]);
			assertNotNull(e);
			assertEquals(r[3], e.ticks);
			assertEquals(r[1], e.a);
			assertTrue(lv(Math.max(1, r[1]), 99, r[2]).permits(e));
			assertFalse(lv(99, 99, r[2] - 1).permits(e));
			if (r[1] > 1)
			{
				assertFalse(lv(r[1] - 1, 99, 9).permits(e));
			}
			assertTrue(GearExplanation.requirements(e).contains("Recipe for Disaster"));
		}
		assertTrue(GearCatalog.ITEMS.get(7439).twoHanded);
		assertFalse(GearCatalog.ITEMS.get(7449).twoHanded);
	}

	@Test
	public void teleportAndSkillingStatesUseOrdinaryCombat()
	{
		for (int id : new int[] { 26945, 26948 })
		{
			var e = GearCatalog.ITEMS.get(id);
			assertNotNull(e);
			assertEquals(5, e.ticks);
			assertTrue(lv(30, 30, 0).permits(e));
			assertFalse(lv(30, 29, 0).permits(e));
			assertFalse(lv(29, 30, 0).permits(e));
		}
		assertTrue(lv(1, 1, 0).permits(GearCatalog.ITEMS.get(21649)));
		assertTrue(GearCatalog.ITEMS.get(21649).twoHanded);
		assertTrue(lv(1, 1, 0).permits(GearCatalog.ITEMS.get(24880)));
	}

	@Test
	public void arkanBladeRequiresQuest()
	{
		var e = GearCatalog.ITEMS.get(30955);
		assertFalse(lv(60, 99, 9).permits(e));
		assertTrue(new GearCatalog.Levels(60, 99, 99, 99, 99, 99, Map.of("final_dawn", 1)).permits(e));
		assertTrue(GearExplanation.requiredQuests(e).contains(net.runelite.api.Quest.THE_FINAL_DAWN));
	}
}
