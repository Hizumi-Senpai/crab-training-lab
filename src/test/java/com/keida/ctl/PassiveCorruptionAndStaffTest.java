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

public class PassiveCorruptionAndStaffTest
{

	static final int SHARDS = 23962;
	static final GearCatalog.Levels LV = new GearCatalog.Levels(
		99,
		99,
		99,
		99,
		99,
		99,
		Map.of("elves", 1, "ancient", 1, "ctl_god_3", 1, "crafting", 82, "smithing", 82, "firemaking", 50)
	);

	@Test
	public void emptyAutocastSceptresUseRunesNotEther()
	{
		for (int[] pair : new int[][] {
			{ 27785, 27788 },
			{ 27676, 27679 },
		})
		{
			int empty = pair[0],
				active = pair[1];
			var w = ITEMS.get(empty);
			assertNotNull(w);
			assertFalse(w.powered());
			assertTrue(w.ownedOnly());
			assertFalse(owns(Set.of(empty), active));
			var kit = Map.of(GearSlot.WEAPON, w);
			for (Spell spell : new Spell[] { Spell.FIRE_STRIKE, Spell.ICE_BURST, Spell.FLAMES_OF_ZAMORAK })
			{
				var p = score(kit, false, LV, false, PrayerBonuses.NONE, 1, spell, 0, Map.of());
				assertNotNull(p);
				assertEquals(5, p.result.getAttackSpeed());
				assertTrue(p.xp > 0);
				var ledger = TrainingResources.style(p, false, LV, false, 1, Map.of());
				assertTrue(
					ledger
						.lines()
						.stream()
						.noneMatch(l -> l.itemId == 21820 || l.key.equals("pool:weapon"))
				);
			}
			assertNull(score(kit, false, LV, false, PrayerBonuses.NONE, 1, null, 0, Map.of()));
		}
		for (int id : new int[] { 11908, 12900, 22290, 22294, 22481, 25733, 27277, 28583, 31115, 33316, 33320, 33328, 22552, 27662, 34727 })
		{
			assertFalse(ITEMS.containsKey(id));
		} // no false AFK/built-in spell recommendation
	}

	@Test
	public void reviewedUtilityWeaponsKeepTrueStancesAndRequirements()
	{
		var torch = GearCatalog.ITEMS.get(20720);
		var tench = GearCatalog.ITEMS.get(22840);
		assertTrue(LV.permits(torch));
		assertFalse(new GearCatalog.Levels(99, 99, 99, 99, 99, 99).permits(torch));
		assertTrue(LV.permits(tench));
		assertEquals(4, torch.ticks);
		assertEquals(4, tench.ticks);
		assertTrue(
			CrabOptimizerCalls.score(List.of(new CrabOptimizer.Gear(tench, -100, -100, -50, -10)), tench.styles.get(1), LV, TrainingMath.Skill.STRENGTH, 1).xp >
				0
		);
	}
}
