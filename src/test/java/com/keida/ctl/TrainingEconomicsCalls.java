package com.keida.ctl;

import static com.keida.ctl.TrainingEconomics.*;

import java.util.*;
import java.util.function.ToDoubleFunction;
import java.util.function.ToLongFunction;

/** Shorter forms of TrainingEconomics calls, used only by tests. */
final class TrainingEconomicsCalls
{

	private TrainingEconomicsCalls() {}

	/** Dominance for evaluated alternatives. No pruning of unknown cost or
	 * sustain. Cost axes are deliberately separate; no assumption of resale.
	 */
	static <T> List<T> pareto(
		Collection<T> values,
		ToDoubleFunction<T> xp,
		ToLongFunction<T> capital,
		ToDoubleFunction<T> upkeep,
		ToDoubleFunction<T> sustain
	)
	{
		var out = new ArrayList<T>();
		for (T a : values)
		{
			boolean dominated = false;
			for (T b : values)
			{
				if (a == b)
				{
					continue;
				}
				double au = upkeep.applyAsDouble(a),
					bu = upkeep.applyAsDouble(b),
					as = sustain.applyAsDouble(a),
					bs = sustain.applyAsDouble(b);
				if (!Double.isFinite(au) || !Double.isFinite(bu) || au < 0 || bu < 0 || Double.isNaN(as) || Double.isNaN(bs) || as < 0 || bs < 0)
				{
					continue;
				}
				double ax = xp.applyAsDouble(a),
					bx = xp.applyAsDouble(b);
				long ac = capital.applyAsLong(a),
					bc = capital.applyAsLong(b);
				if (!Double.isFinite(ax) || !Double.isFinite(bx) || ac < 0 || bc < 0)
				{
					continue;
				}
				if (bx >= ax && bc <= ac && bu <= au && bs >= as && (bx > ax || bc < ac || bu < au || bs > as))
				{
					dominated = true;
					break;
				}
			}
			if (!dominated)
			{
				out.add(a);
			}
		}
		return List.copyOf(out);
	}
}
