package com.keida.ctl;

import static com.keida.ctl.CrabOptimizer.*;
import static com.keida.ctl.GearCatalog.*;

import java.util.*;

/** The earlier owned-gear search, kept to check the shared one against. */
final class OwnedReference
{

	private OwnedReference() {}

	static List<Result> rank(Collection<Gear> owned, Levels levels, TrainingMath.Skill skill, boolean shared, double uptime, Boost boost)
	{
		Map<Slot, List<Gear>> by = new EnumMap<>(Slot.class);
		// Same named variants have equal offensive stats; keep unique stat/slot variants only.
		Set<String> seen = new HashSet<>();
		for (Gear g : owned
			.stream()
			.sorted(Comparator.comparingInt(g -> g.entry.id))
			.collect(java.util.stream.Collectors.toList()))
			{
			Entry e = g.entry;
			if (!levels.permits(e))
			{
				continue;
			}
			String key = e.name + "|" + g.stab + "|" + g.slash + "|" + g.crush + "|" + g.str + "|" + g.defence;
			if (seen.add(key))
			{
				by.computeIfAbsent(e.slot, k -> new ArrayList<>()).add(g);
			}
		}
		Map<String, Result> byWeapon = new LinkedHashMap<>();
		// For a given damage type and shield availability, accessory dominance
		// is independent of a weapon's fixed stats. Reuse these fronts once
		// per rank call instead of rebuilding them for each weapon/stance.
		Map<String, List<Frontier>> accessoryCache = new HashMap<>();
		for (Gear w : by.getOrDefault(Slot.WEAPON, List.of()))
		{
			Result[] best = { null };
			for (Style style : w.entry.styles)
			{
				if (style.stance.share(skill) == 0 || (!shared && style.stance == TrainingMath.Stance.CONTROLLED))
				{
					continue;
				}
				if (Thread.currentThread().isInterrupted())
				{
					return List.of();
				}
				int dharokRelevant = verac(w.entry) ? 2 : dharok(w.entry) && dharokHp(levels) < levels.hp ? 1 : 0;
				boolean obsidianRelevant = obsidianWeapon(w.entry);
				String key = style.damage.name() + "|" + w.entry.twoHanded + "|" + dharokRelevant + "|" + obsidianRelevant;
				var front = accessoryCache.computeIfAbsent(key, k -> frontier(by, w.entry.twoHanded, style, dharokRelevant, obsidianRelevant, false));
				if (bulwark(w.entry))
				{
					var both = new ArrayList<>(front);
					both.addAll(
						accessoryCache.computeIfAbsent(key + "|defence", k -> frontier(by, w.entry.twoHanded, style, dharokRelevant, obsidianRelevant, true))
					);
					front = both;
				}
				for (Frontier state : front)
				{
					if (Thread.currentThread().isInterrupted())
					{
						return List.of();
					}
					var kit = new ArrayList<Gear>(state.kit.size() + 1);
					kit.add(w);
					kit.addAll(state.kit);
					Result next = score(kit, style, levels, skill, uptime, boost);
					if (best[0] == null || better(next, best[0], skill))
					{
						best[0] = next;
					}
				}
			}
			if (best[0] != null)
			{
				byWeapon.merge(w.entry.name, best[0], (a, b) -> better(b, a, skill) ? b : a);
			}
		}
		List<Result> ranked = new ArrayList<>(byWeapon.values());
		ranked.sort(Comparator.comparingDouble((Result r) -> r.dps * r.style.stance.share(skill)).reversed());
		return List.copyOf(ranked);
	}

	private static boolean better(Result next, Result old, TrainingMath.Skill skill)
	{
		double a = next.dps * next.style.stance.share(skill),
			b = old.dps * old.style.stance.share(skill);
		return a > b + 1e-9 || (Math.abs(a - b) < 1e-9 && next.gear.size() > old.gear.size());
	}

	// For the supported mechanics, more attack and strength cannot reduce
	// expected damage, and only the Moon set changes the cycle time. Inquisitor crush bonus
	// is another discrete state dimension.
	// Keep separate fronts by Moon count, Inquisitor units and Obsidian count, so ordinary armour
	// cannot prune an eventual complete set. No arbitrary top-N cutoff.
	private static final class Frontier
	{

		final int attack, strength, moon, inq, obsidian, voidMask;
		final List<Gear> kit;

		Frontier(int a, int s, int m, int q, int o, int v, List<Gear> k)
		{
			attack = a;
			strength = s;
			moon = m;
			inq = q;
			obsidian = o;
			voidMask = v;
			kit = k;
		}

		Frontier add(Gear g, Style style, int dharokRelevant, boolean obsidianRelevant, boolean scaled)
		{
			var next = new ArrayList<>(kit);
			next.add(g);
			return new Frontier(
				attack + g.attack(style.damage),
				strength + g.frontierStrength(scaled),
				moon + (g.entry.moon ? 1 : 0),
				inq + (style.damage == Damage.CRUSH ? inquisitorUnits(g.entry) : 0),
				obsidian + obsidianPiece(g.entry),
				voidMask | voidPiece(g.entry) | relevantBarrowsPiece(g.entry, dharokRelevant) | (obsidianRelevant ? berserkerEffect(g.entry) : 0),
				next
			);
		}
	}

	private static List<Frontier> prune(List<Frontier> states)
	{
		states.sort(
			Comparator.comparingInt((Frontier f) -> ((f.moon * 6 + f.inq) * 4 + f.obsidian) * 256 + f.voidMask)
				.thenComparing(Comparator.comparingInt((Frontier f) -> f.attack).reversed())
				.thenComparing(Comparator.comparingInt((Frontier f) -> f.strength).reversed())
				.thenComparing(Comparator.comparingInt((Frontier f) -> f.kit.size()).reversed())
		);
		var kept = new ArrayList<Frontier>();
		int moon = -1,
			maxStr = Integer.MIN_VALUE;
		for (var f : states)
		{
			if (((f.moon * 6 + f.inq) * 4 + f.obsidian) * 256 + f.voidMask != moon)
			{
				moon = ((f.moon * 6 + f.inq) * 4 + f.obsidian) * 256 + f.voidMask;
				maxStr = Integer.MIN_VALUE;
			}
			if (f.strength > maxStr)
			{
				kept.add(f);
				maxStr = f.strength;
			}
		}
		return kept;
	}

	private static List<Frontier> frontier(
		Map<Slot, List<Gear>> by,
		boolean twoHanded,
		Style style,
		int dharokRelevant,
		boolean obsidianRelevant,
		boolean scaled
	)
	{
		List<Frontier> states = List.of(new Frontier(0, 0, 0, 0, 0, 0, List.of()));
		for (Slot slot : Slot.values())
		{
			if (Thread.currentThread().isInterrupted())
			{
				return List.of();
			}
			if (slot == Slot.WEAPON || (slot == Slot.SHIELD && twoHanded))
			{
				continue;
			}
			List<Frontier> next = new ArrayList<>();
			for (var state : states)
			{
				next.add(state);
				for (Gear g : by.getOrDefault(slot, List.of()))
				{
					next.add(state.add(g, style, dharokRelevant, obsidianRelevant, scaled));
				}
			}
			states = prune(next);
		}
		return states;
	}
}
