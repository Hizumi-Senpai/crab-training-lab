package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;
import static com.keida.ctl.SlotAlternatives.*;

import java.util.*;

/** Shorter forms of SlotAlternatives calls, used only by tests. */
final class SlotAlternativesCalls
{

	private SlotAlternativesCalls() {}

	static List<Option> optimizedWeapons(
		CrabOptimizer.Result base,
		List<CrabOptimizer.Gear> owned,
		Set<Integer> ownedIds,
		List<UpgradePlanner.Quote> quotes,
		Levels levels,
		TrainingMath.Skill skill,
		boolean shared,
		double uptime,
		CrabOptimizer.Boost boost,
		long budget
	)
	{
		return SlotAlternatives.optimizedWeapons(base, owned, ownedIds, quotes, levels, skill, shared, uptime, boost, budget, false);
	}

	static List<Option> compare(
		CrabOptimizer.Result base,
		Slot slot,
		List<CrabOptimizer.Gear> owned,
		Set<Integer> ownedIds,
		List<UpgradePlanner.Quote> quotes,
		Levels levels,
		TrainingMath.Skill skill,
		boolean shared,
		double uptime,
		CrabOptimizer.Boost boost,
		long budget
	)
	{
		return SlotAlternatives.compare(base, slot, owned, ownedIds, quotes, levels, skill, shared, uptime, boost, budget, false);
	}
}
