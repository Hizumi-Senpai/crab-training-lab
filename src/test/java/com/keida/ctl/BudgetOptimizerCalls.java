package com.keida.ctl;

import static com.keida.ctl.BudgetOptimizer.*;
import static com.keida.ctl.GearCatalog.*;

import com.bestdps.calc.DpsCalculator;
import com.bestdps.calc.RollMath;
import com.bestdps.data.Tables;
import java.util.*;
import java.util.concurrent.CancellationException;

/** Shorter forms of BudgetOptimizer calls, used only by tests. */
final class BudgetOptimizerCalls
{

	private BudgetOptimizerCalls() {}

	static List<Plan> optimize(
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
		return BudgetOptimizer.detailed(owned, ownedIds, quotes, levels, skill, shared, uptime, boost, budget, false).frontier;
	}

	static SearchResult detailed(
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
		return BudgetOptimizer.detailed(owned, ownedIds, quotes, levels, skill, shared, uptime, boost, budget, false);
	}

	static List<Plan> byWeapon(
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
		return detailed(owned, ownedIds, quotes, levels, skill, shared, uptime, boost, budget).weapons;
	}
}
