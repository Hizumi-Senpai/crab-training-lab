package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;
import static com.keida.ctl.TrainingMath.Skill.*;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class UpgradePlannerTest
{

	static final Levels MAX = new Levels(99, 99, 99, 99, 99, 99);
	static final CrabOptimizer.Boost NONE = CrabOptimizer.Boost.NONE;

	static CrabOptimizer.Gear g(int id, int atk, int str)
	{
		return new CrabOptimizer.Gear(Objects.requireNonNull(ITEMS.get(id)), atk, atk, atk, str);
	}

	static final CrabOptimizer.Gear SCIM = g(4587, 67, 66),
		WHIP = g(4151, 82, 82),
		AXE = g(28810, 105, 107),
		TORTURE = g(19553, 15, 10),
		RANCOUR = g(29801, 25, 12),
		CAPE = g(6570, 1, 4);

	static CrabOptimizer.Result best(List<CrabOptimizer.Gear> owned)
	{
		return CrabOptimizerCalls.best(owned, MAX, STRENGTH, false, 1).orElseThrow();
	}

	@Test
	public void wornDoesNotInventMissingOrIllegalEquipment()
	{
		var pool = List.of(SCIM, WHIP, AXE, TORTURE, CAPE);
		var worn = UpgradePlanner.worn(pool, Set.of(4587, 19553), MAX, STRENGTH, false, 1, NONE).orElseThrow();
		assertEquals(2, worn.gear.size());
		assertTrue(best(pool).xp > worn.xp);
		assertFalse(UpgradePlanner.worn(pool, Set.of(4587, 12345678), MAX, STRENGTH, false, 1, NONE).isPresent());
		assertFalse(UpgradePlanner.worn(pool, Set.of(4151), MAX, STRENGTH, false, 1, NONE).isPresent());
		assertTrue(UpgradePlanner.worn(pool, Set.of(4151), MAX, STRENGTH, true, 1, NONE).isPresent());
		assertFalse(UpgradePlanner.worn(pool, Set.of(4587, 28810), MAX, STRENGTH, false, 1, NONE).isPresent());
	}
}
