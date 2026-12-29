package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;

import java.util.*;

/** Real melee catalog entries with invented, repeatable bonuses and quotes.
 * RuneLite supplies real bonuses at runtime; these are not game values. */
final class MeleeFixture
{

	final List<CrabOptimizer.Gear> owned = new ArrayList<>();
	final Set<Integer> ids = new HashSet<>();
	final List<UpgradePlanner.Quote> quotes = new ArrayList<>();

	MeleeFixture(long seed, double ownRate, double quoteRate, Set<Integer> must)
	{
		var g = new Random(seed);
		for (var e : new TreeMap<>(ITEMS).values())
		{
			if (must.contains(e.id) || g.nextDouble() < ownRate)
			{
				owned.add(gear(e, seed));
				ids.add(e.id);
			}
			else if (g.nextDouble() < quoteRate)
			{
				quotes.add(new UpgradePlanner.Quote(gear(e, seed), (long) Math.exp(6 + g.nextDouble() * 10)));
			}
		}
	}

	static CrabOptimizer.Gear gear(Entry e, long seed)
	{
		var g = new Random(seed * 31 + e.id);
		boolean weapon = e.slot == Slot.WEAPON,
			armour = Set.of(Slot.HEAD, Slot.BODY, Slot.LEGS, Slot.SHIELD).contains(e.slot);
		int attack = weapon ? g.nextInt(100) : g.nextInt(9) - (armour ? 3 : 0),
			spread = weapon ? 40 : 4,
			shift = weapon ? 20 : 0;
		int strength = weapon ? 20 + g.nextInt(110) : Math.max(0, g.nextInt(12) - 4),
			defence = armour ? g.nextInt(170) : bulwark(e) ? 140 : g.nextInt(8);
		return new CrabOptimizer.Gear(
			e,
			attack + g.nextInt(spread) - shift,
			attack + g.nextInt(spread) - shift,
			attack + g.nextInt(spread) - shift,
			strength,
			defence,
			defence,
			defence,
			defence,
			weapon ? 0 : Math.max(0, g.nextInt(9) - 3)
		);
	}

	static Levels levels(int attack, int strength, Map<String, Integer> more)
	{
		var extra = new HashMap<String, Integer>();
		for (var e : ITEMS.values())
		{
			for (String k : e.extra.keySet())
			{
				extra.put(k, 99);
			}
		}
		extra.put("prayer", 99);
		extra.putAll(more);
		return new Levels(attack, strength, 99, 99, 99, 99, extra);
	}

	static TrainingUpkeep.Prices prices(long blood)
	{
		return new TrainingUpkeep.Prices(
			12000,
			18000,
			8000,
			blood,
			300_000,
			1_500_000,
			40_000,
			130,
			150,
			120,
			Map.of(10142, 300L, 10143, 400L, 10144, 900L, 10145, 1500L, 28837, 2500L, 23959, 400_000L)
		);
	}
}
