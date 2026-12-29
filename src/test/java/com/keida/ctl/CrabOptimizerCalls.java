package com.keida.ctl;

import static com.keida.ctl.CrabOptimizer.*;
import static com.keida.ctl.GearCatalog.*;

import com.bestdps.calc.*;
import com.bestdps.data.*;
import java.util.*;

/** Shorter forms of CrabOptimizer calls, used only by tests. */
final class CrabOptimizerCalls
{

	private CrabOptimizerCalls() {}

	static Result score(List<Gear> gear, Style style, Levels levels, TrainingMath.Skill skill, double uptime)
	{
		return CrabOptimizer.score(gear, style, levels, skill, uptime, Boost.NONE);
	}

	static Optional<Result> best(List<Gear> owned, Levels levels, TrainingMath.Skill skill, boolean shared, double uptime)
	{
		return rank(owned, levels, skill, shared, uptime).stream().findFirst();
	}

	static List<Result> rank(List<Gear> owned, Levels levels, TrainingMath.Skill skill, boolean shared, double uptime)
	{
		return CrabOptimizer.rank(owned, levels, skill, shared, uptime, Boost.NONE);
	}
}
