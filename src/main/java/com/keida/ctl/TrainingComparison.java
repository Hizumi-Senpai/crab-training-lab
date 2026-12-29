package com.keida.ctl;

import com.keida.ctl.UpgradePlanner.Quote;
import java.util.*;

/** The full price of a previewed kit, including what an earlier step already bought. */
final class TrainingComparison
{
	static List<Quote> swapPurchases(SlotAlternatives.Option option, List<Quote> previous)
	{
		Map<Integer, Quote> costs = new LinkedHashMap<>();
		for (var q : previous)
		{
			if (option.result.gear.stream().anyMatch(g -> g.entry.id == q.gear.entry.id))
			{
				costs.put(q.gear.entry.id, q);
			}
		}
		for (var q : option.purchases)
		{
			costs.put(q.gear.entry.id, q);
		}
		if (option.cost > 0)
		{
			costs.put(option.item.entry.id, new UpgradePlanner.Quote(option.item, option.cost));
		}
		return List.copyOf(costs.values());
	}

	static long totalCost(List<Quote> costs)
	{
		long sum = 0;
		for (var q : costs)
		{
			if (q.price > Long.MAX_VALUE - sum)
			{
				return Long.MAX_VALUE;
			}
			sum += q.price;
		}
		return sum;
	}
}
