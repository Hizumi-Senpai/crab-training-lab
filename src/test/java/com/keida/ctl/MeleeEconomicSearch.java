package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;

import java.util.*;

/** Bounded full-kit melee oracle for modeled XP, capital, consumption and prayer.
 * Every supported stance is scored; no XP-only weapon or accessory dominance. */
final class MeleeEconomicSearch
{

	static final class Result
	{

		final boolean complete;
		final long visited, scored;
		final int sharedWeapons, peakPrefixes;
		final List<WholeKitWinners.MeleeKit> options;

		Result(boolean c, long v, long s, List<WholeKitWinners.MeleeKit> o, int reuse, int peak)
		{
			complete = c;
			visited = v;
			scored = s;
			options = List.copyOf(o);
			sharedWeapons = reuse;
			peakPrefixes = peak;
		}

		Optional<WholeKitWinners.MeleeKit> best(TrainingEconomics.Order order)
		{
			return complete ? EconomicFrontier.best(options, order, o -> o.plan.result.xp, o -> o.plan.cost, o -> o.upkeep) : Optional.empty();
		}

		Optional<WholeKitWinners.MeleeKit> longestPrayer()
		{
			return complete
				? options
						.stream()
						.filter(o -> !Double.isNaN(o.prayerMinutes))
						.max(
							Comparator.comparingDouble((WholeKitWinners.MeleeKit o) -> o.prayerMinutes)
								.thenComparingDouble(o -> o.plan.result.xp)
								.thenComparingLong(o -> -o.plan.cost)
						)
				: Optional.empty();
		}
	}

	private Map<Slot, List<BudgetOptimizer.Choice>> by;
	private final Levels levels;
	private final TrainingMath.Skill skill;
	private final boolean shared;
	private final double uptime, fixedUpkeep;
	private final CrabOptimizer.Boost boost;
	private final long budget, limit;
	private final TrainingUpkeep.Prices prices;
	private final int blessing;
	private final boolean autoPrayer, inventoryPrayerBoost, compress;
	private boolean damageDependent;
	private final EconomicFrontier<WholeKitWinners.MeleeKit> frontier = new EconomicFrontier<>(
		o -> o.plan.result.xp,
		o -> o.plan.cost,
		o -> o.upkeep,
		o -> o.prayerMinutes
	);
	private long visited, scored;
	private int sharedWeapons, peakPrefixes;
	private boolean exhausted;

	private MeleeEconomicSearch(
		List<CrabOptimizer.Gear> owned,
		Set<Integer> ids,
		List<UpgradePlanner.Quote> quotes,
		Levels lv,
		TrainingMath.Skill skill,
		boolean shared,
		double uptime,
		CrabOptimizer.Boost boost,
		long budget,
		boolean future,
		TrainingUpkeep.Prices prices,
		double fixedUpkeep,
		long limit,
		boolean compress,
		boolean autoPrayer,
		boolean inventoryPrayerBoost
	)
	{
		this.autoPrayer = autoPrayer;
		this.inventoryPrayerBoost = inventoryPrayerBoost;
		this.compress = compress;
		if (limit <= 0 || budget < 0)
		{
			throw new IllegalArgumentException("invalid limits");
		}
		by = BudgetOptimizer.eligibleChoices(owned, ids, quotes, lv, budget, future);
		if (compress)
		{
			by.replaceAll((slot, rows) ->
				ReferenceCompression.equivalent(
					rows,
					c ->
					{
						Object key = ReferenceCompression.meleeKey(c);
						return key == null ? null : List.of(key, lv.permits(c.gear.entry));
					},
					c -> c.price,
					c -> c.gear.entry.id
				)
			);
		}

		if (compress)
		{
			by.replaceAll((slot, rows) ->
				ReferenceCompression.equivalent(
					rows,
					c -> ids.contains(c.gear.entry.id) && lv.permits(c.gear.entry) ? ReferenceCompression.ownedMeleeEffectKey(c) : null,
					c -> c.price,
					c -> c.gear.entry.id
				)
			);
		}
		levels = lv;
		this.skill = skill;
		this.shared = shared;
		this.uptime = uptime;
		this.boost = boost;
		this.budget = budget;
		this.prices = Objects.requireNonNull(prices);
		this.fixedUpkeep = fixedUpkeep;
		this.limit = limit;
		blessing = OtherStyleOptimizer.blessingPrayer(OtherStyleOptimizer.bestBlessing(ids, 0));
	}

	static Result search(
		List<CrabOptimizer.Gear> owned,
		Set<Integer> ids,
		List<UpgradePlanner.Quote> quotes,
		Levels lv,
		TrainingMath.Skill skill,
		boolean shared,
		double uptime,
		CrabOptimizer.Boost boost,
		long budget,
		boolean future,
		TrainingUpkeep.Prices prices,
		double fixedUpkeep,
		long limit
	)
	{
		return search(owned, ids, quotes, lv, skill, shared, uptime, boost, budget, future, prices, fixedUpkeep, limit, true);
	}

	static Result search(
		List<CrabOptimizer.Gear> owned,
		Set<Integer> ids,
		List<UpgradePlanner.Quote> quotes,
		Levels lv,
		TrainingMath.Skill skill,
		boolean shared,
		double uptime,
		CrabOptimizer.Boost boost,
		long budget,
		boolean future,
		TrainingUpkeep.Prices prices,
		double fixedUpkeep,
		long limit,
		boolean compress
	)
	{
		return search(owned, ids, quotes, lv, skill, shared, uptime, boost, budget, future, prices, fixedUpkeep, limit, compress, false, false);
	}

	static Result search(
		List<CrabOptimizer.Gear> owned,
		Set<Integer> ids,
		List<UpgradePlanner.Quote> quotes,
		Levels lv,
		TrainingMath.Skill skill,
		boolean shared,
		double uptime,
		CrabOptimizer.Boost boost,
		long budget,
		boolean future,
		TrainingUpkeep.Prices prices,
		double fixedUpkeep,
		long limit,
		boolean compress,
		boolean autoPrayer,
		boolean inventoryPrayerBoost
	)
	{
		return new MeleeEconomicSearch(
			owned,
			ids,
			quotes,
			lv,
			skill,
			shared,
			uptime,
			boost,
			budget,
			future,
			prices,
			fixedUpkeep,
			limit,
			compress,
			autoPrayer,
			inventoryPrayerBoost
		).run();
	}

	private boolean visit()
	{
		OtherStyleOptimizer.checkCancelled();
		if (visited >= limit)
		{
			exhausted = true;
			return false;
		}
		visited++;
		return true;
	}

	private Result run()
	{
		var groups = new LinkedHashMap<Integer, List<BudgetOptimizer.Choice>>();
		for (var w : by.getOrDefault(Slot.WEAPON, List.of()))
		{
			if (!visit())
			{
				break;
			}
			if (w.gear.entry.styles.stream().noneMatch(this::legalStance))
			{
				continue;
			}
			var slots = slots(w.gear.entry.twoHanded);
			if (compress)
			{
				groups.computeIfAbsent((w.gear.entry.twoHanded ? 1 : 0) | (chargedScythe(w.gear.entry) ? 2 : 0), k -> new ArrayList<>()).add(w);
			}
			else
			{
				var kit = new ArrayList<BudgetOptimizer.Choice>();
				kit.add(w);
				walk(slots, 0, kit, w.price);
			}
			if (exhausted)
			{
				break;
			}
		}
		var raw = by;
		if (compress && !exhausted)
		{
			for (var group : groups.entrySet())
			{
				damageDependent = (group.getKey() & 2) != 0;
				// Keep ordinary weapons on the original fast six-axis front.
				// Only the damage-dependent group needs equal offensive axes.
				by = new EnumMap<>(raw);
				by.replaceAll((slot, rows) ->
					EconomicCompression.ordinaryFront(rows, this::project, c -> levels.permits(c.gear.entry), c -> c.price, c -> c.gear.entry.id)
				);
				sharedWeapons += group.getValue().size() - 1;
				long minimum = group
					.getValue()
					.stream()
					.mapToLong(w -> w.price)
					.min()
					.orElseThrow();
				if (minimum > budget)
				{
					continue;
				}
				var slots = slots((group.getKey() & 1) != 0);
				// Ordinary additive pieces first, exact effect identities later.
				slots.sort(
					Comparator.comparingInt(
						(Slot slot) ->
							(int) by
								.get(slot)
								.stream()
								.filter(c -> ordinary(c) == null)
								.count()
					)
						.thenComparingInt(slot -> by.get(slot).size())
						.thenComparingInt(Enum::ordinal)
				);
				expand(List.of(new Prefix(List.of(), new int[damageDependent ? 10 : 6], List.of(), 0)), 0, 0, slots, group.getValue(), budget - minimum);
				if (exhausted)
				{
					break;
				}
			}
		}
		by = raw;
		return new Result(!exhausted, visited, scored, exhausted ? List.of() : frontier.options(), sharedWeapons, peakPrefixes);
	}

	private boolean legalStance(Style stance)
	{
		return stance.stance.share(skill) > 0 && (shared || stance.stance != TrainingMath.Stance.CONTROLLED);
	}

	private ArrayList<Slot> slots(boolean twoHanded)
	{
		var slots = new ArrayList<Slot>();
		for (var s : Slot.values())
		{
			if (s != Slot.WEAPON && !(s == Slot.SHIELD && twoHanded) && !by.getOrDefault(s, List.of()).isEmpty())
			{
				slots.add(s);
			}
		}
		return slots;
	}

	private int[] project(BudgetOptimizer.Choice c)
	{
		var v = EconomicCompression.meleeStats(c);
		return damageDependent ? EconomicCompression.chargeSensitiveMelee(v) : v;
	}

	private int[] ordinary(BudgetOptimizer.Choice c)
	{
		return levels.permits(c.gear.entry) ? project(c) : null;
	}

	private static final class Prefix
	{

		final List<BudgetOptimizer.Choice> kit;
		final int[] stats;
		final List<Integer> effects;
		final long cost;

		Prefix(List<BudgetOptimizer.Choice> kit, int[] stats, List<Integer> effects, long cost)
		{
			this.kit = kit;
			this.stats = stats;
			this.effects = effects;
			this.cost = cost;
		}
	}

	private void expand(List<Prefix> layer, int depth, int ancestors, List<Slot> slots, List<BudgetOptimizer.Choice> weapons, long cap)
	{
		if (exhausted)
		{
			return;
		}
		peakPrefixes = Math.max(peakPrefixes, ancestors + layer.size());
		if (depth == slots.size())
		{
			for (var p : layer)
			{
				for (var w : weapons)
				{
					if (exhausted)
					{
						return;
					}
					if (w.price > budget - p.cost)
					{
						continue;
					}
					var kit = new ArrayList<BudgetOptimizer.Choice>();
					kit.add(w);
					kit.addAll(p.kit);
					evaluate(kit, w.price + p.cost);
				}
			}
			return;
		}
		var choices = new ArrayList<>(by.get(slots.get(depth)));
		if (choices.stream().noneMatch(c -> EconomicCompression.freeNonnegative(ordinary(c), c.price)))
		{
			choices.add(null);
		}
		var next = new LinkedHashMap<List<Integer>, List<Prefix>>();
		int available = EconomicSearch.DEFAULT_LIVE_PREFIXES - ancestors - layer.size();
		if (available <= 0)
		{
			exhausted = true;
			return;
		}
		int retained = 0,
			batch = Math.max(1, available / (slots.size() - depth));
		for (var p : layer)
		{
			for (var c : choices)
			{
				if (!visit())
				{
					return;
				}
				long cost = c == null ? p.cost : CraftingLedger.add(p.cost, c.price);
				if (cost == Long.MAX_VALUE || cost > cap)
				{
					continue;
				}
				var stats = p.stats;
				var effects = p.effects;
				if (c != null)
				{
					var v = ordinary(c);
					if (v == null)
					{
						var ids = new ArrayList<>(effects);
						ids.add(c.gear.entry.id);
						effects = List.copyOf(ids);
					}
					else
					{
						stats = stats.clone();
						ReferenceCompression.accumulate(stats, v);
					}
				}
				var front = next.computeIfAbsent(effects, k -> new ArrayList<>());
				boolean dominated = false;
				for (var prior : front)
				{
					OtherStyleOptimizer.checkCancelled();
					if (prior.cost <= cost && EconomicCompression.covers(prior.stats, stats))
					{
						dominated = true;
						break;
					}
				}
				if (dominated)
				{
					continue;
				}
				final int[] v = stats;
				int before = front.size();
				front.removeIf(prior -> cost <= prior.cost && EconomicCompression.covers(v, prior.stats));
				retained -= before - front.size();
				var kit = new ArrayList<>(p.kit);
				if (c != null)
				{
					kit.add(c);
				}
				front.add(new Prefix(List.copyOf(kit), stats, effects, cost));
				retained++;
				if (retained >= batch)
				{
					expand(flatten(next), depth + 1, ancestors + layer.size(), slots, weapons, cap);
					if (exhausted)
					{
						return;
					}
					next.clear();
					retained = 0;
				}
			}
		}
		if (retained > 0)
		{
			expand(flatten(next), depth + 1, ancestors + layer.size(), slots, weapons, cap);
		}
	}

	private static List<Prefix> flatten(Map<List<Integer>, List<Prefix>> map)
	{
		var out = new ArrayList<Prefix>();
		for (var rows : map.values())
		{
			out.addAll(rows);
		}
		return out;
	}

	private void walk(List<Slot> slots, int n, List<BudgetOptimizer.Choice> kit, long cost)
	{
		if (!visit())
		{
			return;
		}
		if (n == slots.size())
		{
			evaluate(kit, cost);
			return;
		}
		walk(slots, n + 1, kit, cost);
		for (var c : by.get(slots.get(n)))
		{
			if (exhausted)
			{
				break;
			}
			if (c.price > budget - cost)
			{
				continue;
			}
			kit.add(c);
			walk(slots, n + 1, kit, cost + c.price);
			kit.remove(kit.size() - 1);
		}
	}

	private void evaluate(List<BudgetOptimizer.Choice> kit, long cost)
	{
		var gear = new ArrayList<CrabOptimizer.Gear>();
		var buys = new ArrayList<UpgradePlanner.Quote>();
		for (var c : kit)
		{
			gear.add(c.gear);
			if (c.price > 0 || c.assembly)
			{
				buys.add(new UpgradePlanner.Quote(c.gear, c.price, c.assembly));
			}
		}
		int bonus = gear
			.stream()
			.mapToInt(g -> g.prayer)
			.sum();
		if (fuel(gear.get(0).entry) == 0)
		{
			bonus += blessing;
		}
		int points = levels.extra.getOrDefault("prayer", 0),
			drain = PrayerSustain.meleeDrain(boost);
		double sustain = PrayerSustain.minutes(points, drain, bonus);
		boolean restoreBoost = inventoryPrayerBoost || gear.stream().anyMatch(g -> PrayerSupply.equippedBoost(g.entry.id));
		double restore = autoPrayer ? PrayerSupply.gpPerHour(prices.prayer, points, drain, bonus, restoreBoost) : 0;
		for (var stance : gear.get(0).entry.styles)
		{
			if (!legalStance(stance))
			{
				continue;
			}
			if (!visit())
			{
				return;
			}
			var r = CrabOptimizer.score(gear, stance, levels, skill, uptime, boost);
			if (!Double.isFinite(r.xp) || r.xp <= 0)
			{
				continue;
			}
			scored++;
			double costPerHour = TrainingUpkeep.melee(r, prices, uptime) + fixedUpkeep + restore;
			frontier.add(new WholeKitWinners.MeleeKit(new BudgetOptimizer.Plan(r, cost, buys), costPerHour, sustain));
			if (frontier.size() > EconomicSearch.DEFAULT_FRONTIER)
			{
				exhausted = true;
				return;
			}
		}
	}
}
