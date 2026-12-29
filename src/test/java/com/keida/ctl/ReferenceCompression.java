package com.keida.ctl;

import static com.keida.ctl.EconomicCompression.*;

import com.bestdps.data.StatBlock;
import java.util.*;
import java.util.function.*;

/** Reductions used only by the reference searches in the test sources. */
final class ReferenceCompression
{

	private ReferenceCompression() {}

	/** Model-specific accessory projection. Nonzero token preserves an
	 * effect family; null projection preserves the exact unknown identity.
	 * The last coordinate is negative repair cost per 45 active hours.
	 * No shared recipe or hypothetical level may use this projection. */
	static final class Projection
	{

		final int[] stats;
		final int token;

		Projection(int[] stats, int token)
		{
			this.stats = stats;
			this.token = token;
		}
	}

	private static final Set<Integer> INERT = Set.of(
		6922,
		11128,
		11133,
		11832,
		11834,
		12601,
		12817,
		12821,
		20716,
		22326,
		22327,
		22328,
		22557,
		23246,
		25576,
		29280,
		29283,
		29286,
		29289,
		29801,
		29806,
		30066,
		30073,
		30076,
		30079,
		30082,
		30750,
		30753,
		30756,
		31081,
		31088,
		31091,
		31092,
		31093,
		31094,
		31095,
		31096,
		31097,
		33639
	);

	static int dimensions(boolean range, OtherStyleOptimizer.Item w)
	{
		return range && (w.atlatl() || w.gear.getNormalizedName().contains("hunter's spear")) ? 5 : 4;
	}

	static Projection projection(OtherStyleOptimizer.Item i, boolean range, OtherStyleOptimizer.Item w, List<Spell> spells)
	{
		int id = i.gear.getId();
		var slot = i.gear.getSlot();
		var ordinary = styleStats(i, range, w);
		if (ordinary != null)
		{
			return new Projection(Arrays.copyOf(ordinary, ordinary.length + 1), 0);
		}
		if (slot == com.bestdps.data.GearSlot.WEAPON || slot == com.bestdps.data.GearSlot.AMMO)
		{
			return null;
		}
		int token = 0,
			repair = 0;
		String name = i.gear.getNormalizedName(),
			weapon = w.gear.getNormalizedName();
		int family = specialFamily(id);
		if (family != 0 && slot != com.bestdps.data.GearSlot.CAPE)
		{
			token = -family;
		}
		else if (OtherStyleOptimizer.skillCapeRecovery(i))
		{
			token = range ? -200099 : 0;
		}
		else if (Set.of(10498, 10499, 13337, 22109, 21898, 27374, 27363).contains(id))
		{
			// Identical recovery behavior, but never merge a prayer booster.
			token = range ? -200000 - (int) Math.round(OtherStyleOptimizer.recovery(i) * 100) : 0;
		}
		else if (Set.of(2412, 2413, 2414, 21791, 21793, 21795, 21776, 21784, 21780).contains(id))
		{
			token = spells.stream().anyMatch(x -> x.god() != 0) ? -210000 - OtherStyleOptimizer.godCape(i) : 0;
		}
		else if (Set.of(26241, 26243, 26245, 30437, 30439, 30441).contains(id))
		{
			token = spells.stream().anyMatch(Spell::ancient) ? -220000 : 0;
		}
		else if (
			Set.of(
				4708,
				4712,
				4714,
				4732,
				4736,
				4738,
				4856,
				4857,
				4858,
				4859,
				4868,
				4869,
				4870,
				4871,
				4874,
				4875,
				4876,
				4877,
				4928,
				4929,
				4930,
				4931,
				4940,
				4941,
				4942,
				4943,
				4946,
				4947,
				4948,
				4949,
				30445,
				30447,
				30449,
				30519,
				30521,
				30523,
				30525,
				30527,
				30529,
				30531,
				30533,
				30535,
				30537,
				30539,
				30541
			).contains(id)
		)
		{
			repair = slot == com.bestdps.data.GearSlot.HEAD ? 180000 : slot == com.bestdps.data.GearSlot.BODY ? 270000 : 240000;
			if (weapon.startsWith("ahrim's ") && name.startsWith("ahrim's "))
			{
				token = -230001;
			}
			if (weapon.startsWith("karil's ") && name.startsWith("karil's "))
			{
				token = -230002;
			}
		}
		else if (Set.of(29004, 29007, 29010, 29013, 29016, 29019, 29031, 29033, 29035, 29037, 29039, 29041).contains(id))
		{
			repair = name.startsWith(range ? "eclipse moon " : "blue moon ") ? 1500000 : 0;
			// Sustained Magic direct-hit model has no Blue Moon set proc.
			// Preserve Ranged Moon identity for separate effect review.
			token = range ? (name.startsWith("eclipse moon ") ? -240001 : -240002) : 0;
		}
		else if (Set.of(34407, 34413, 34419, 34425, 34428).contains(id) && !range)
		{
			int mask = 0;
			for (var spell : spells)
			{
				String element = spell.stats.getElement();
				if (element.isEmpty())
				{
					continue;
				}
				if (id == 34428 || name.equals("amulet of " + element))
				{
					mask |= element.equals("air") ? 1 : element.equals("water") ? 2 : element.equals("earth") ? 4 : element.equals("fire") ? 8 : 0;
				}
			}
			token = mask == 0 ? 0 : -250000 - mask;
		}
		else if (!range && OtherStyleOptimizer.tomeRune(id) != 0)
		{
			int rune = OtherStyleOptimizer.tomeRune(id);
			// A charged tome cannot affect direct casts that neither use
			// its supplied rune nor match its elemental damage effect.
			String element = rune == 554 ? "fire" : rune == 555 ? "water" : "earth";
			if (spells.stream().anyMatch(spell -> spell.runes().containsKey(rune) || spell.stats.getElement().equals(element)))
			{
				return null;
			}
		}
		else if (!range && id == 777)
		{
			if (spells.stream().anyMatch(spell -> spell.stats.getName().endsWith("Bolt")))
			{
				return null;
			}
		}
		else if (!range && id == 31106 && w.gear.isTwoHanded())
		{
			// Accuracy reroll requires one-handed weapon.
		}
		else if (INERT.contains(id))
		{
			// These effects do not enter the current XP/capital/upkeep/prayer model.
			// In particular, this is not AFK or defensive/health equivalence.
		}
		else
		{
			return null;
		}
		if (PrayerSupply.equippedBoost(id))
		{
			return null;
		}
		var a = i.gear.getOffensive();
		var b = i.gear.getBonuses();
		int[] v = range
			? dimensions(range, w) == 5
				? new int[] { a.getRanged(), b.getRangedStrength(), b.getStrength(), b.getPrayer(), -repair }
				: new int[] { a.getRanged(), b.getRangedStrength(), b.getPrayer(), -repair }
			: new int[] { a.getMagic(), b.getMagicDamage(), b.getPrayer(), -repair };
		return new Projection(v, token);
	}

	/** Within one weapon/depth, only compare prefixes with the exact same
	 * effect-bearing IDs. Reviewed ordinary pieces contribute additive stats;
	 * all other choices remain identity-sensitive. Lower/equal cost and
	 * componentwise higher stats preserve the current four objectives. */
	static final class PrefixFront
	{

		private static final class Point
		{

			final int[] stats;
			final long cost;

			Point(int[] stats, long cost)
			{
				this.stats = stats;
				this.cost = cost;
			}
		}

		private final List<Map<List<Integer>, List<Point>>> layers = new ArrayList<>();

		PrefixFront(int depth)
		{
			for (int n = 0; n <= depth; n++)
			{
				layers.add(new HashMap<>());
			}
		}

		boolean accept(int depth, List<Integer> effects, int[] stats, long cost)
		{
			var front = layers.get(depth).computeIfAbsent(List.copyOf(effects), k -> new ArrayList<>());
			for (var p : front)
			{
				if (p.cost <= cost && covers(p.stats, stats))
				{
					return false;
				}
			}
			front.removeIf(p -> cost <= p.cost && covers(stats, p.stats));
			front.add(new Point(stats, cost));
			return true;
		}
	}

	static void accumulate(int[] total, int[] stats)
	{
		for (int i = 0; i < total.length; i++)
		{
			total[i] += stats[i];
		}
	}

	// Explicit model-equivalent owned variants. Keep regular/elite Void
	// distinct, and do not merge god capes, quiver states or charge recipes.
	private static int specialFamily(int id)
	{
		switch (id)
		{
			case 26463:
				return 8839;
			case 26465:
				return 8840;
			case 26467:
				return 8842;
			case 26469:
				return 13072;
			case 26471:
				return 13073;
			case 26473:
				return 11663;
			case 26475:
				return 11664;
			case 26477:
				return 11665;
			case 8839:
			case 8840:
			case 8842:
			case 13072:
			case 13073:
			case 11663:
			case 11664:
			case 11665:
				return id;
			case 21898:
			case 27363:
			case 27374:
			case 22109:
				return 22109;
			case 10499:
			case 13337:
				return 10499;
			default:
				return 0;
		}
	}

	static Object ownedStyleEffectKey(OtherStyleOptimizer.Item i)
	{
		int group = specialFamily(i.gear.getId());
		if (group == 0 || !i.ownedOnly() || PrayerSupply.equippedBoost(i.gear.getId()))
		{
			return null;
		}
		return List.of(
			group,
			i.mode,
			i.gear.getSlot(),
			stats(i.gear.getOffensive()),
			stats(i.gear.getDefensive()),
			stats(i.gear.getBonuses()),
			OtherStyleOptimizer.recovery(i)
		);
	}

	static Object ownedMeleeEffectKey(BudgetOptimizer.Choice c)
	{
		var g = c.gear;
		var e = g.entry;
		int group = specialFamily(e.id);
		if (
			group == 0 ||
			GearCatalog.voidPiece(e) == 0 ||
			c.assembly ||
			c.price != 0 ||
			e.mechanic != GearCatalog.Mechanic.NORMAL ||
			PrayerSupply.equippedBoost(e.id)
		)
		{
			return null;
		}
		return List.of(group, e.name, e.slot, g.stab, g.slash, g.crush, g.str, g.defence, g.prayer);
	}

	private static List<Integer> stats(StatBlock s)
	{
		return List.of(
			s.getStab(),
			s.getSlash(),
			s.getCrush(),
			s.getMagic(),
			s.getRanged(),
			s.getStrength(),
			s.getRangedStrength(),
			s.getMagicDamage(),
			s.getPrayer()
		);
	}

	static Object styleKey(OtherStyleOptimizer.Item i)
	{
		String family = family(i.gear.getName());
		if (family == null)
		{
			return null;
		}
		return List.of(family, i.mode, i.gear.getSlot(), stats(i.gear.getOffensive()), stats(i.gear.getDefensive()), stats(i.gear.getBonuses()));
	}

	static Object meleeKey(BudgetOptimizer.Choice c)
	{
		var g = c.gear;
		String family = family(g.entry.name);
		if (family == null || c.assembly || g.entry.mechanic != GearCatalog.Mechanic.NORMAL)
		{
			return null;
		}
		return List.of(family, g.entry.slot, g.stab, g.slash, g.crush, g.str, g.defence, g.prayer);
	}

	static <T> List<T> equivalent(List<T> values, Function<T, Object> key, ToLongFunction<T> cost, ToIntFunction<T> id)
	{
		var by = new LinkedHashMap<Object, T>();
		var other = new ArrayList<T>();
		for (var value : values)
		{
			Object k = key.apply(value);
			if (k == null)
			{
				other.add(value);
				continue;
			}
			by.merge(k, value, (a, b) ->
				cost.applyAsLong(a) < cost.applyAsLong(b) || (cost.applyAsLong(a) == cost.applyAsLong(b) && id.applyAsInt(a) <= id.applyAsInt(b)) ? a : b
			);
		}
		other.addAll(by.values());
		return List.copyOf(other);
	}
}
