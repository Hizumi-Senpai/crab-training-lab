package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;

import com.bestdps.calc.DpsCalculator;
import com.keida.ctl.CrabOptimizer.*;
import com.keida.ctl.TrainingMath.*;
import com.keida.ctl.UpgradePlanner.Quote;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.function.*;
import java.util.stream.Collectors;

/** Finds the best melee kits for any budget in one search. Kits that are beaten on cost and bonuses are dropped early. */
final class BudgetOptimizer
{
	// Fail explicitly rather than silently truncate the search on pathological inputs.
	private static final int MAX_KITS = 500_000;

	static final class Plan
	{
		final CrabOptimizer.Result result;
		final long cost;
		final List<Quote> purchases;

		Plan(CrabOptimizer.Result r, long cost, List<Quote> purchases)
		{
			result = r;
			this.cost = cost;
			this.purchases = List.copyOf(purchases);
		}
	}

	static final class Choice
	{
		final Gear gear;
		final long price;
		final boolean assembly;

		Choice(Gear gear, long price)
		{
			this(gear, price, false);
		}

		Choice(Gear gear, long price, boolean assembly)
		{
			this.gear = gear;
			this.price = price;
			this.assembly = assembly;
		}
	}

	/** A partial accessory kit, linked so that candidates need no list copy. */
	private static final class State
	{
		static final State EMPTY = new State(null, null, 0, 0, 0, 0);
		final State rest;
		final Choice last;
		final int attack, strength, group, owned;
		final long cost;

		State(State rest, Choice last, int attack, int strength, int group, long cost)
		{
			this.rest = rest;
			this.last = last;
			this.attack = attack;
			this.strength = strength;
			this.group = group;
			this.cost = cost;
			// On equal stats and cost, keep wearing what the player already owns.
			owned = last == null ? 0 : rest.owned + free(last);
		}

		List<Choice> kit()
		{
			var kit = new LinkedList<Choice>();
			for (var s = this; s.last != null; s = s.rest)
			{
				kit.addFirst(s.last);
			}
			return kit;
		}

		List<Gear> kit(Gear weapon)
		{
			var gear = new ArrayList<Gear>();
			gear.add(weapon);
			for (var c : kit())
			{
				gear.add(c.gear);
			}
			return gear;
		}

		State as(int group)
		{
			return group == this.group ? this : new State(rest, last, attack, strength, group, cost);
		}
	}

	/**
	 * XP by total attack and Strength bonus, for one kind of attack and set effect. XP is an accuracy part times a damage
	 * part, so scoring each bonus once gives every combination.
	 */
	private static final class Rates
	{
		private static final int OFFSET = 512,
			REFERENCE = 200;
		private final double[] attack = new double[2048],
			strength = new double[2048];
		private final ToDoubleFunction<List<Gear>> scorer;
		private final Gear weapon;
		private final Damage damage;
		private final State example;

		Rates(Gear weapon, Damage damage, State example, ToDoubleFunction<List<Gear>> scorer)
		{
			this.weapon = weapon;
			this.damage = damage;
			this.example = example;
			this.scorer = scorer;
		}

		double xp(State s, Gear w)
		{
			int a = s.attack + w.attack(damage) + OFFSET,
				b = s.strength + w.str + OFFSET;
			if (attack[a] == 0)
			{
				attack[a] = score(a - OFFSET, REFERENCE) / score(REFERENCE, REFERENCE);
			}
			if (strength[b] == 0)
			{
				strength[b] = score(REFERENCE, b - OFFSET);
			}
			return attack[a] * strength[b];
		}

		private double score(int attack, int strength)
		{
			int a = attack - example.attack,
				s = strength - example.strength;
			return scorer.applyAsDouble(example.kit(new Gear(weapon.entry, a, a, a, s)));
		}
	}

	static SearchResult detailed(
		List<Gear> owned,
		Set<Integer> ownedIds,
		List<Quote> quotes,
		Levels levels,
		Skill skill,
		boolean shared,
		double uptime,
		Boost boost,
		long budget,
		boolean futureLevels
	)
	{
		var by = eligibleChoices(owned, ownedIds, quotes, levels, budget, futureLevels);
		var cache = new HashMap<String, Map<Integer, List<State>>>();
		var tables = new HashMap<String, Rates>();
		// Gross cost to fastest setup, without points a cheaper one matches.
		var overall = new TreeMap<Long, Step>();
		var families = new TreeMap<String, TreeMap<Long, Step>>();
		var weapons = new ArrayList<>(by.getOrDefault(Slot.WEAPON, List.of()));
		// Visit likely strong weapons first. This is ordering only.
		weapons.sort(
			Comparator.comparingDouble((Choice c) -> (c.gear.str + 80.0) / Math.max(1, c.gear.entry.ticks))
				.reversed()
				.thenComparingInt(c -> c.gear.entry.id)
		);
		for (var w : weapons)
		{
			check();
			var entry = w.gear.entry;
			var seenStances = new HashSet<String>();
			for (var style : entry.styles)
			{
				if (!obligator(entry) && !seenStances.add(style.damage.name() + ":" + style.stance.name()))
				{
					continue;
				}
				if (style.stance.share(skill) == 0 || (!shared && style.stance == Stance.CONTROLLED))
				{
					continue;
				}
				// Split XP is a third; the same attack with all XP in one skill always beats it.
				if (style.stance == Stance.CONTROLLED && entry.styles.stream().anyMatch(s -> s.damage == style.damage && s.stance.share(skill) == 1))
				{
					continue;
				}
				if (dominatedEquivalentStance(w, style, weapons))
				{
					continue;
				}
				boolean moonRelevant = entry.name.toLowerCase(Locale.ROOT).contains("dual macuahuitl");
				boolean obsidianRelevant = obsidianWeapon(entry);
				int dharokRelevant = verac(entry) ? 2 : dharok(entry) && dharokHp(levels) < levels.hp ? 1 : 0;
				var family = families.computeIfAbsent(entry.name, k -> new TreeMap<>());
				ToDoubleFunction<List<Gear>> scorer = kit -> CrabOptimizer.score(kit, style, levels, skill, uptime, boost).xp;
				String attack =
					style.damage +
					"|" +
					style.stance +
					"|" +
					(obligator(entry) || DpsCalculator.hasMeleeRule(w.gear.engineItem) ? entry.id + style.name : entry.ticks) +
					"|";
				for (boolean defence : bulwark(entry) ? new boolean[] { false, true } : new boolean[] { false })
				{
					cache
						.computeIfAbsent(
							style.damage + "|" + entry.twoHanded + "|" + moonRelevant + "|" + obsidianRelevant + "|" + dharokRelevant + "|" + defence,
							k -> accessoryFront(by, levels, style.damage, entry.twoHanded, budget, moonRelevant, obsidianRelevant, dharokRelevant, defence)
						)
						.forEach((set, front) ->
						{
							check();
							var rates = separable(entry, set)
								? tables.computeIfAbsent(attack + set, k -> new Rates(w.gear, style.damage, front.get(0), scorer))
								: null;
							double best = 0;
							// Cheapest first, so a kit no better than an earlier one is never a step.
							for (var s : front)
							{
								if (s.cost > budget - w.price)
								{
									break;
								}
								double xp = rates == null ? scorer.applyAsDouble(s.kit(w.gear)) : rates.xp(s, w.gear);
								if (xp <= best + 1e-7)
								{
									continue;
								}
								best = xp;
								var step = new Step(xp, s.cost + w.price, w, style, s);
								// Everything in a family was also offered to the overall result.
								if (offer(family, step))
								{
									offer(overall, step);
								}
							}
						});
				}
			}
		}
		var all = new ArrayList<List<Step>>();
		for (var family : families.values())
		{
			if (!family.isEmpty())
			{
				all.add(List.copyOf(family.values()));
			}
		}
		return new SearchResult(budget, List.copyOf(overall.values()), all, (kit, style) -> CrabOptimizer.score(kit, style, levels, skill, uptime, boost));
	}

	static Map<Slot, List<Choice>> eligibleChoices(
		List<Gear> owned,
		Set<Integer> ownedIds,
		List<Quote> quotes,
		Levels levels,
		long budget,
		boolean futureLevels
	)
	{
		if (budget < 0)
		{
			throw new IllegalArgumentException("negative budget");
		}
		// Owned items are free, and owning any version of an item means it's never bought again.
		var ownedEquivalents = new HashSet<Integer>();
		for (int id : ownedIds)
		{
			ownedEquivalents.add(equivalentId(id));
		}
		Map<Integer, Choice> choices = new TreeMap<>();
		for (var g : owned)
		{
			ownedEquivalents.add(equivalentId(g.entry.id));
			if (g.entry.id == Pins.at(levels, g.entry.slot) || (CollectionRank.permits(levels, g.entry) && (futureLevels || levels.permits(g.entry))))
			{
				choices.put(g.entry.id, new Choice(g, 0));
			}
		}
		if (budget > 0)
		{
			for (var q : quotes)
			{
				var g = q.gear;
				if (
					!CollectionRank.permits(levels, g.entry) ||
					!q.actionable() ||
					q.price > budget ||
					(!futureLevels && !levels.permits(g.entry)) ||
					ownedEquivalents.contains(equivalentId(g.entry.id))
				)
				{
					continue;
				}
				choices.merge(g.entry.id, new Choice(g, q.price, q.assembly), (a, b) -> a.price <= b.price ? a : b);
			}
		}
		var by = new EnumMap<Slot, List<Choice>>(Slot.class);
		for (var c : choices.values())
		{
			by.computeIfAbsent(c.gear.entry.slot, k -> new ArrayList<>()).add(c);
		}
		for (var row : by.values())
		{
			if (row.stream().anyMatch(c -> pinned(c, levels)))
			{
				row.removeIf(c -> !pinned(c, levels));
			}
		}
		if (forced(by, Slot.SHIELD, levels) && by.containsKey(Slot.WEAPON))
		{
			by.get(Slot.WEAPON).removeIf(c -> c.gear.entry.twoHanded);
		}
		return by;
	}

	private static boolean pinned(Choice c, Levels levels)
	{
		return c.gear.entry.id == Pins.at(levels, c.gear.entry.slot);
	}

	/** A pinned item must be worn, so its slot may not stay empty. */
	static boolean forced(Map<Slot, List<Choice>> by, Slot slot, Levels levels)
	{
		return (
			by.containsKey(slot) &&
			by
				.get(slot)
				.stream()
				.anyMatch(c -> pinned(c, levels))
		);
	}

	/** A kit without its full score, so that thousands can be kept. */
	private static final class Step
	{
		final double xp;
		final long cost;
		final Choice weapon;
		final Style style;
		final State kit;

		Step(double xp, long cost, Choice weapon, Style style, State kit)
		{
			this.xp = xp;
			this.cost = cost;
			this.weapon = weapon;
			this.style = style;
			this.kit = kit;
		}

		Plan plan(BiFunction<List<Gear>, Style, CrabOptimizer.Result> scorer)
		{
			var gear = new ArrayList<Gear>();
			var buy = new ArrayList<Quote>();
			var all = kit.kit();
			all.add(0, weapon);
			for (var c : all)
			{
				gear.add(c.gear);
				if (c.price > 0 || c.assembly)
				{
					buy.add(new Quote(c.gear, c.price, c.assembly));
				}
			}
			return new Plan(scorer.apply(gear, style), cost, buy);
		}
	}

	/** Every useful price step up to a budget, overall and per weapon. Smaller budgets are read from it. */
	static final class SearchResult implements ResultCache.Entry
	{
		final long envelope;
		final List<Plan> frontier, weapons;
		private final List<Step> steps;
		private final List<List<Step>> families;
		private final BiFunction<List<Gear>, Style, CrabOptimizer.Result> scorer;

		private SearchResult(long envelope, List<Step> steps, List<List<Step>> families, BiFunction<List<Gear>, Style, CrabOptimizer.Result> scorer)
		{
			this.envelope = envelope;
			this.steps = steps;
			this.families = families;
			this.scorer = scorer;
			var overall = new ArrayList<Plan>();
			for (var step : steps)
			{
				if (step.cost <= envelope)
				{
					overall.add(step.plan(scorer));
				}
			}
			var each = new ArrayList<Plan>();
			for (var family : families)
			{
				Step best = null;
				for (var step : family)
				{
					if (step.cost <= envelope)
					{
						best = step;
					}
					else
					{
						break;
					}
				}
				if (best != null)
				{
					each.add(best.plan(scorer));
				}
			}
			each.sort(
				Comparator.comparingDouble((Plan p) -> p.result.xp)
					.reversed()
					.thenComparingLong(p -> p.cost)
			);
			frontier = List.copyOf(overall);
			weapons = List.copyOf(each);
		}

		/** The kit to show for this budget, or null if nothing fits. */
		Plan suggested()
		{
			return suggested(steps);
		}

		/** The same for each weapon, most XP first. */
		List<Plan> suggestedWeapons()
		{
			return families
				.stream()
				.map(this::suggested)
				.filter(Objects::nonNull)
				.sorted(
					Comparator.comparingDouble((Plan p) -> p.result.xp)
						.reversed()
						.thenComparingLong(p -> p.cost)
				)
				.collect(Collectors.toUnmodifiableList());
		}

		private Plan suggested(List<Step> steps)
		{
			var step = BudgetScale.worthBuying(steps, envelope, s -> s.cost, s -> s.xp);
			return step == null ? null : step.plan(scorer);
		}

		SearchResult at(long budget)
		{
			if (budget < 0 || budget > envelope || (budget == 0) != (envelope == 0))
			{
				throw new IllegalArgumentException("Outside budget policy");
			}
			return budget == envelope ? this : new SearchResult(budget, steps, families, scorer);
		}

		@Override
		public long envelope()
		{
			return envelope;
		}

		@Override
		public double[][] steps()
		{
			return steps
				.stream()
				.map(s -> new double[] { s.cost, s.xp })
				.toArray(double[][]::new);
		}

		@Override
		public int points()
		{
			return families.stream().mapToInt(List::size).sum();
		}
	}

	private static boolean dominatedEquivalentStance(Choice w, Style style, List<Choice> weapons)
	{
		// The same weapon under another ID (poisoned, ornamented). Charged and degraded versions stay apart unless the
		// catalog links them.
		int canonical = equivalentId(w.gear.entry.id);
		for (var other : weapons)
		{
			if (
				other == w ||
				other.price > w.price ||
				other.gear.entry.twoHanded != w.gear.entry.twoHanded ||
				other.gear.entry.ticks != w.gear.entry.ticks ||
				other.gear.entry.mechanic != w.gear.entry.mechanic ||
				other.gear.attack(style.damage) < w.gear.attack(style.damage) ||
				other.gear.str < w.gear.str
			)
			{
				continue;
			}
			if (canonical != equivalentId(other.gear.entry.id) || !w.gear.entry.name.equals(other.gear.entry.name))
			{
				continue;
			}
			if (
				other.price == w.price &&
				other.gear.attack(style.damage) == w.gear.attack(style.damage) &&
				other.gear.str == w.gear.str &&
				other.gear.entry.id >= w.gear.entry.id
			)
			{
				continue;
			}
			if (other.gear.entry.styles.stream().anyMatch(st -> st.damage == style.damage && st.stance == style.stance))
			{
				return true;
			}
		}
		return false;
	}

	private static Map<Integer, List<State>> accessoryFront(
		Map<Slot, List<Choice>> by,
		Levels levels,
		Damage d,
		boolean two,
		long budget,
		boolean moonRelevant,
		boolean obsidianRelevant,
		int dharokRelevant,
		boolean scaled
	)
	{
		Map<Integer, List<State>> front = Map.of(0, List.of(State.EMPTY));
		for (var slot : Slot.values())
		{
			check();
			if (slot == Slot.WEAPON || (two && slot == Slot.SHIELD))
			{
				continue;
			}
			// Items are compared within the same set effects, so a weaker set piece is kept.
			var local = new ArrayList<State>();
			for (var c : by.getOrDefault(slot, List.of()))
			{
				if (c.price <= budget)
				{
					local.add(
						new State(
							State.EMPTY,
							c,
							c.gear.attack(d),
							c.gear.frontierStrength(scaled),
							effects(c.gear.entry, d, moonRelevant, obsidianRelevant, dharokRelevant),
							c.price
						)
					);
				}
			}
			var next = new TreeMap<Integer, List<State>>(forced(by, slot, levels) ? Map.of() : front);
			var kits = front;
			for (var items : fronts(local, null).values())
			{
				for (var item : items)
				{
					kits.forEach((group, from) ->
						next.merge(group + item.group, merge(next.getOrDefault(group + item.group, List.of()), from, item, budget), (a, b) -> b)
					);
				}
			}
			var all = new ArrayList<State>();
			next.values().forEach(all::addAll);
			if (all.size() > MAX_KITS)
			{
				throw new IllegalStateException("Budget search too large; narrow the budget or candidate pool.");
			}
			front = fronts(all, slot);
		}
		return front;
	}

	/** Set effects of a kit as one number. Each slot adds its own part. */
	private static int effects(Entry e, Damage d, boolean moon, boolean obsidian, int dharok)
	{
		int inq = d == Damage.CRUSH ? inquisitorUnits(e) : 0;
		return (
			(((moon && e.moon ? 1 : 0) * 6 + inq) * 4 + (obsidian ? obsidianPiece(e) : 0)) * 256 +
			(voidPiece(e) | relevantBarrowsPiece(e, dharok) | (obsidian ? berserkerEffect(e) : 0))
		);
	}

	private static final Comparator<State> ORDER = (a, b) ->
	{
		if (a.cost != b.cost)
		{
			return a.cost < b.cost ? -1 : 1;
		}
		if (a.attack != b.attack)
		{
			return b.attack - a.attack;
		}
		if (a.strength != b.strength)
		{
			return b.strength - a.strength;
		}
		return b.owned - a.owned;
	};

	/** Best Strength bonus so far at each attack bonus or better. */
	private static final class Best
	{
		private static final int RANGE = 2048,
			OFFSET = 1024;
		private final int[] tree = new int[RANGE + 1];

		/** False when something no dearer is at least as good in both bonuses. */
		boolean add(int attack, int strength)
		{
			int pos = RANGE - (attack + OFFSET),
				best = Integer.MIN_VALUE;
			if (pos < 1 || pos > RANGE)
			{
				throw new IllegalArgumentException("attack bonus");
			}
			for (int i = pos; i > 0; i -= i & -i)
			{
				best = Math.max(best, tree[i]);
			}
			strength += 1 << 20; // so that zero means "nothing yet"
			if (best >= strength)
			{
				return false;
			}
			for (int i = pos; i <= RANGE; i += i & -i)
			{
				tree[i] = Math.max(tree[i], strength);
			}
			return true;
		}
	}

	/** Keep kits not beaten on cost, attack and Strength by one with the same set effects, or those still possible after a slot. */
	private static Map<Integer, List<State>> fronts(List<State> states, Slot filled)
	{
		var groups = new TreeMap<Integer, List<State>>();
		for (var s : states)
		{
			int group = filled == null ? s.group : possible(s.group, filled);
			groups.computeIfAbsent(group, k -> new ArrayList<>()).add(s.as(group));
		}
		for (var group : groups.values())
		{
			check();
			group.sort(ORDER);
			var best = new Best();
			group.removeIf(s -> !best.add(s.attack, s.strength));
		}
		return groups;
	}

	/** Effects without the sets that already miss a piece once this slot is filled. */
	private static int possible(int group, Slot slot)
	{
		int pieces = Math.min(3, slot.ordinal()),
			worn = (1 << pieces) - 1,
			knight = worn | (slot.compareTo(Slot.HANDS) < 0 ? 0 : 8),
			barrows = worn << 4;
		int mask = group % 256,
			sets = group / 256,
			moon = sets / 24,
			inq = (sets / 4) % 6,
			obsidian = sets % 4;
		return (
			(((moon == pieces ? moon : 0) * 6 + inq) * 4 + (obsidian == pieces ? obsidian : 0)) * 256 +
			((mask & 15) == knight ? knight : 0) +
			((mask & 112) == barrows ? barrows : 0) +
			(mask & 128)
		);
	}

	/**
	 * Adds one item to every kit of a list and merges the result into another. Both are sorted, so beaten kits are
	 * dropped before they're built.
	 */
	private static List<State> merge(List<State> into, List<State> from, State item, long budget)
	{
		var c = item.last;
		int attack = item.attack,
			strength = item.strength;
		var out = new ArrayList<State>();
		var best = new Best();
		for (int i = 0, j = 0; i < into.size() || j < from.size(); )
		{
			check();
			var s = j < from.size() ? from.get(j) : null;
			if (s != null && c.price > budget - s.cost)
			{
				j = from.size();
				continue;
			}
			var old = i < into.size() ? into.get(i) : null;
			boolean keep = s == null;
			if (!keep && old != null)
			{
				long cost = s.cost + c.price;
				int owned = s.owned + free(c);
				keep =
					old.cost != cost
						? old.cost < cost
						: old.attack != s.attack + attack
							? old.attack > s.attack + attack
							: old.strength != s.strength + strength
								? old.strength > s.strength + strength
								: old.owned >= owned;
			}
			if (keep)
			{
				i++;
				if (best.add(old.attack, old.strength))
				{
					out.add(old);
				}
			}
			else
			{
				j++;
				if (best.add(s.attack + attack, s.strength + strength))
				{
					out.add(new State(s, c, s.attack + attack, s.strength + strength, s.group + item.group, s.cost + c.price));
				}
			}
		}
		return out;
	}

	private static int free(Choice c)
	{
		return c.price == 0 && !c.assembly ? 1 : 0;
	}

	/** False if XP isn't an accuracy part times a damage part: dual macuahuitl, the full Verac's set, and Dinh's bulwark, which adds defence. */
	static boolean separable(Entry weapon, int set)
	{
		return !bulwark(weapon) && weapon.mechanic != Mechanic.MACUAHUITL && ((set & 112) != 112 || !verac(weapon));
	}

	/** Keep a step only if it beats every step that costs no more. */
	private static boolean offer(TreeMap<Long, Step> steps, Step step)
	{
		var old = steps.floorEntry(step.cost);
		if (old != null && old.getValue().xp >= step.xp - 1e-7)
		{
			return false;
		}
		steps.put(step.cost, step);
		for (var later = steps.tailMap(step.cost, false).values().iterator(); later.hasNext(); )
		{
			if (later.next().xp <= step.xp + 1e-7)
			{
				later.remove();
			}
			else
			{
				break;
			}
		}
		return true;
	}

	private static void check()
	{
		if (Thread.currentThread().isInterrupted())
		{
			throw new CancellationException();
		}
	}
}
