package com.keida.ctl;

import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class RangeUpkeepTest
{

	static final GearCatalog.Levels MAX = MaxCapeMechanicsTest.maxed(Map.of("elves", 1, "roving", 1));

	static OtherStyleOptimizer.Item item(int id)
	{
		return OtherStyleOptimizer.ITEMS.get(id);
	}

	static StyleScoring.Plan score(int weapon, int ammo, int cape, int body, int recovery, int hits, Map<Integer, Long> prices)
	{
		var kit = new EnumMap<GearSlot, OtherStyleOptimizer.Item>(GearSlot.class);
		kit.put(GearSlot.WEAPON, item(weapon));
		if (ammo != 0)
		{
			kit.put(GearSlot.AMMO, item(ammo));
		}
		if (cape != 0)
		{
			kit.put(GearSlot.CAPE, item(cape));
		}
		if (body != 0)
		{
			kit.put(GearSlot.BODY, item(body));
		}
		return StyleScoring.score(kit, true, OtherStyleOptimizer.upkeepScenario(MAX, recovery, hits), false, PrayerBonuses.NONE, 1, null, 0, prices);
	}

	@Test
	public void woodPipesRespectEveryDartTierAndNoScales()
	{
		int[] pipes = { 31575, 31579, 31583 },
			limits = { 809, 810, 811 };
		for (int i = 0; i < pipes.length; i++)
		{
			for (int dart = 806; dart <= 811; dart++)
			{
				assertEquals(dart <= limits[i], OtherStyleOptimizer.compatibleAmmo(item(dart), item(pipes[i])));
			}
			assertFalse(OtherStyleOptimizer.compatibleAmmo(item(25849), item(pipes[i])));
			assertFalse(OtherStyleOptimizer.compatibleAmmo(item(11230), item(pipes[i])));
			assertFalse(OtherStyleOptimizer.compatibleAmmo(item(11212), item(pipes[i])));
			var p = score(pipes[i], limits[i], 22109, 0, 0, -1, Map.of(limits[i], 100L));
			assertNotNull(p);
			assertEquals(2, p.result.getAttackSpeed());
			assertEquals(60000, p.upkeep, 1e-8);
			assertTrue(OtherStyleOptimizer.internalAmmo(p));
			assertTrue(StyleAcquisition.owns(Set.of(StyleAcquisition.purchaseId(pipes[i])), pipes[i]));
		}
	}

	@Test
	public void quiverChargesAndRecoveryAreDistinct()
	{
		var prices = Map.of(11212, 100L, 28924, 300L, 27616, 50L, 25849, 100L, 12934, 150L);
		var plain = score(20997, 11212, 28947, 0, 80, -1, prices);
		var charged = score(20997, 11212, 28951, 0, 80, -1, prices);
		var blessed = score(20997, 11212, 28955, 0, 80, -1, prices);
		var max = score(20997, 11212, 28902, 0, 80, -1, prices);
		assertTrue(charged.xp >= plain.xp);
		assertEquals(charged.xp, blessed.xp, 1e-8);
		assertEquals(blessed.xp, max.xp, 1e-8);
		assertEquals((6000.0 / charged.result.getAttackSpeed()) * 100, charged.upkeep - blessed.upkeep, 1e-8);
		assertEquals(plain.upkeep, blessed.upkeep, 1e-8);
		assertEquals(blessed.upkeep, max.upkeep, 1e-8);
		var unknown = score(20997, 11212, 28955, 0, 0, -1, prices);
		assertEquals(blessed.upkeep * 5, unknown.upkeep, 1e-8);
		var accumulator = score(20997, 11212, 28955, 0, 72, -1, prices);
		assertEquals(blessed.upkeep * 1.4, accumulator.upkeep, 1e-8);
		assertEquals(score(27610, 11212, 28951, 0, 80, -1, prices).upkeep, score(27610, 11212, 28955, 0, 80, -1, prices).upkeep, 1e-8);
		assertEquals(score(12926, 25849, 28951, 0, 80, -1, prices).upkeep, score(12926, 25849, 28955, 0, 80, -1, prices).upkeep, 1e-8);
	}

	@Test
	public void crystalArmourCountsIncomingHitsAndColours()
	{
		var prices = Map.of(23959, 150000L);
		var base = score(25867, 0, 0, 23975, 0, -1, prices);
		var safe = score(25867, 0, 0, 23975, 0, 0, Map.of());
		var p = score(25867, 0, 0, 23975, 0, 100, prices);
		var recolour = score(25867, 0, 0, 27769, 0, 100, prices);
		assertTrue(Double.isNaN(base.upkeep));
		assertEquals(0, safe.upkeep, 0);
		assertEquals(1000, p.upkeep, 1e-8);
		assertEquals(p.upkeep, recolour.upkeep, 1e-8);
		assertEquals(p.xp, recolour.xp, 1e-8);
		for (int id : new int[] { 25884, 25886, 25888, 25890, 25892, 25894, 25896 })
		{
			var bow = score(id, 0, 0, 27769, 0, 100, prices);
			assertNotNull(bow);
			assertEquals(p.xp, bow.xp, 1e-8);
			assertEquals(p.upkeep, bow.upkeep, 1e-8);
		}
		var kit = Map.of(GearSlot.HEAD, item(23971), GearSlot.BODY, item(27769), GearSlot.LEGS, item(23979));
		assertEquals(1500, OtherStyleOptimizerCalls.crystalArmourUpkeep(kit, OtherStyleOptimizer.upkeepScenario(MAX, 0, 100), prices, .5), 1e-8);
	}
}
