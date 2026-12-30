package com.keida.ctl;

import static com.keida.ctl.StyleScoring.*;

import java.util.*;

/** The best Ranged or Magic kits at every price where something gets better, cheapest first. */
final class StyleFrontier implements ResultCache.Entry
{
	final long envelope;
	final List<Plan> global;
	final List<List<Plan>> weapons;
	final int points;

	StyleFrontier(long envelope, List<List<Plan>> families)
	{
		this.envelope = envelope;
		var frozen = new ArrayList<List<Plan>>();
		var all = new ArrayList<Plan>();
		for (var family : families)
		{
			frozen.add(List.copyOf(family));
			all.addAll(family);
		}
		weapons = List.copyOf(frozen);
		points = all.size();
		all.sort(Comparator.comparingLong(p -> p.cost));
		var changes = new ArrayList<Plan>();
		for (var p : all)
		{
			var old = changes.isEmpty() ? null : changes.get(changes.size() - 1);
			if (old == null || p.xp > old.xp)
			{
				append(changes, p);
			}
		}
		global = List.copyOf(changes);
	}

	static void append(List<Plan> changes, Plan p)
	{
		int n = changes.size();
		if (n > 0 && changes.get(n - 1).cost == p.cost)
		{
			changes.set(n - 1, p);
		}
		else
		{
			changes.add(p);
		}
	}

	@Override
	public long envelope()
	{
		return envelope;
	}

	@Override
	public int points()
	{
		return points;
	}

	@Override
	public double[][] steps()
	{
		return global
			.stream()
			.map(p -> new double[] { p.cost, p.xp })
			.toArray(double[][]::new);
	}

	Plan best(long limit)
	{
		check(limit);
		return floor(global, limit);
	}

	void check(long limit)
	{
		if (limit < 0 || limit > envelope || (limit == 0) != (envelope == 0))
		{
			throw new IllegalArgumentException("Outside budget policy");
		}
	}

	static Plan floor(List<Plan> changes, long limit)
	{
		int lo = 0,
			hi = changes.size();
		while (lo < hi)
		{
			int mid = (lo + hi) >>> 1;
			if (changes.get(mid).cost <= limit)
			{
				lo = mid + 1;
			}
			else
			{
				hi = mid;
			}
		}
		return lo == 0 ? null : changes.get(lo - 1);
	}

	/** What to show for a budget: the suggested kit first, then one for each other weapon, most XP first. */
	List<Plan> suggested(long limit)
	{
		check(limit);
		var kit = worthBuying(global, limit);
		var result = new ArrayList<Plan>();
		for (var family : weapons)
		{
			var p = family.contains(kit) ? null : worthBuying(family, limit);
			if (p != null)
			{
				result.add(p);
			}
		}
		result.sort(
			Comparator.comparingDouble((Plan p) -> p.xp)
				.reversed()
				.thenComparingLong(p -> p.cost)
		);
		if (kit != null)
		{
			result.add(0, kit);
		}
		return List.copyOf(result);
	}

	private static Plan worthBuying(List<Plan> steps, long limit)
	{
		return BudgetScale.worthBuying(steps, limit, p -> p.cost, p -> p.xp);
	}

	List<Plan> at(long limit)
	{
		check(limit);
		var result = new ArrayList<Plan>();
		for (var family : weapons)
		{
			var p = floor(family, limit);
			if (p != null)
			{
				result.add(p);
			}
		}
		result.sort(
			Comparator.comparingDouble((Plan p) -> p.xp)
				.reversed()
				.thenComparingLong(p -> p.cost)
		);
		return List.copyOf(result);
	}
}
