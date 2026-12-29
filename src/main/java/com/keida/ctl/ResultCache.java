package com.keida.ctl;

import java.util.LinkedHashMap;

/** EDT-confined LRU of finished budget searches, shared by every style. */
final class ResultCache
{

	/** Everything that decides a search except the budget. Equal queries give equal results. */
	interface Query<T extends Entry>
	{
		/** False: owned gear only, always with budget zero. */
		boolean purchases();
		T calculate(long budget);
	}

	/** All cost steps up to one budget, so any smaller budget can be read from it. */
	interface Entry
	{
		long envelope();
		int points();
		/** Cost and XP of each better kit overall, cheapest first. */
		double[][] steps();
	}

	private final LinkedHashMap<Query<?>, Entry> entries = new LinkedHashMap<>(16, .75f, true);
	private final int maxEntries, maxPoints;
	private int points;

	ResultCache()
	{
		this(48, 400_000);
	}

	ResultCache(int maxEntries, int maxPoints)
	{
		this.maxEntries = maxEntries;
		this.maxPoints = maxPoints;
	}

	void clear()
	{
		entries.clear();
		points = 0;
	}

	int size()
	{
		return entries.size();
	}

	int weight()
	{
		return points;
	}

	/** Safe: remember() only stores a query with its own kind of result. */
	@SuppressWarnings("unchecked")
	<T extends Entry> T lookup(Query<T> query, long budget)
	{
		var found = entries.get(query);
		return found != null && budget >= 0 && query.purchases() == budget > 0 && found.envelope() >= budget ? (T) found : null;
	}

	<T extends Entry> void remember(Query<T> query, T result)
	{
		if (query.purchases() != result.envelope() > 0)
		{
			throw new IllegalArgumentException("Wrong budget policy");
		}
		if (result.points() > maxPoints || lookup(query, result.envelope()) != null)
		{
			return;
		}
		var previous = entries.put(query, result);
		points += result.points() - (previous == null ? 0 : previous.points());
		for (var oldest = entries.values().iterator(); points > maxPoints || entries.size() > maxEntries; oldest.remove())
		{
			points -= oldest.next().points();
		}
	}
}
