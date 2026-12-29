package com.keida.ctl;

import com.keida.ctl.CrabOptimizer.*;
import com.keida.ctl.TrainingMath.Skill;
import com.keida.ctl.UpgradePlanner.Quote;
import java.util.*;
import java.util.stream.Collectors;

/** Everything a melee budget search depends on except the budget itself. */
final class MeleeQuery implements ResultCache.Query<BudgetOptimizer.SearchResult>
{

	private final List<Gear> owned;
	private final Set<Integer> ids;
	private final List<Quote> quotes;
	private final GearCatalog.Levels levels;
	private final Skill skill;
	private final boolean shared, purchases;
	private final double uptime;
	private final Boost boost;
	private final List<?> key;
	private final int hash;

	/** Without prices: the best owned kits. With prices: kits to buy, including future ones. */
	MeleeQuery(
		List<Gear> owned,
		Set<Integer> ids,
		List<Quote> quotes,
		GearCatalog.Levels levels,
		Skill skill,
		boolean shared,
		double uptime,
		Boost boost,
		boolean purchases
	)
	{
		this.owned = List.copyOf(owned);
		this.ids = Set.copyOf(ids);
		this.quotes = List.copyOf(quotes);
		this.levels = levels;
		this.skill = skill;
		this.shared = shared;
		this.uptime = uptime;
		this.boost = boost;
		this.purchases = purchases;
		key = List.of(gear(owned), this.ids, prices(quotes), levels.key(), skill, shared, uptime, boost, purchases);
		hash = key.hashCode();
	}

	static Set<List<?>> gear(List<Gear> gear)
	{
		return gear.stream().map(MeleeQuery::item).collect(Collectors.toSet());
	}

	static Set<List<?>> prices(List<Quote> quotes)
	{
		return quotes
			.stream()
			.map(q -> List.of(item(q.gear), q.price, q.assembly))
			.collect(Collectors.toSet());
	}

	private static List<?> item(Gear g)
	{
		return List.of(g.entry.id, g.stab, g.slash, g.crush, g.str, g.defence, g.prayer);
	}

	@Override
	public boolean purchases()
	{
		return purchases;
	}

	@Override
	public BudgetOptimizer.SearchResult calculate(long budget)
	{
		if (budget < 0 || purchases != budget > 0)
		{
			throw new IllegalArgumentException("Wrong budget policy");
		}
		return BudgetOptimizer.detailed(owned, ids, quotes, levels, skill, shared, uptime, boost, budget, purchases);
	}

	@Override
	public int hashCode()
	{
		return hash;
	}

	@Override
	public boolean equals(Object o)
	{
		return o instanceof MeleeQuery && key.equals(((MeleeQuery) o).key);
	}
}
