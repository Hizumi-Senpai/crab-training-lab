package com.keida.ctl;

import com.bestdps.data.Tables;
import com.keida.ctl.TrainingMath.Stance;
import java.util.*;

/** Supported melee gear. RuneLite supplies the bonuses. */
final class GearCatalog
{

	enum Slot
	{
		WEAPON,
		HEAD,
		BODY,
		LEGS,
		SHIELD,
		CAPE,
		NECK,
		HANDS,
		FEET,
		RING,
	}

	enum Damage
	{
		STAB,
		SLASH,
		CRUSH,
	}

	enum Mechanic
	{
		NORMAL,
		MACUAHUITL,
		FANG,
		DOUBLE,
	}

	static final class Style
	{

		final String name;
		final Damage damage;
		final Stance stance;

		Style(String name, Damage damage, Stance stance)
		{
			this.name = name;
			this.damage = damage;
			this.stance = stance;
		}

		public String toString()
		{
			return name + " (" + damage + ", " + stance + ")";
		}
	}

	static final class Levels
	{

		final int attack, strength, defence, ranged, magic, hp;
		final Map<String, Integer> extra;

		Levels(int a, int s, int d, int r, int m, int h)
		{
			this(a, s, d, r, m, h, Map.of());
		}

		Levels(int a, int s, int d, int r, int m, int h, Map<String, Integer> extra)
		{
			attack = a;
			strength = s;
			defence = d;
			ranged = r;
			magic = m;
			hp = h;
			this.extra = Map.copyOf(extra);
		}

		Levels with(Map<String, Integer> extra)
		{
			return new Levels(attack, strength, defence, ranged, magic, hp, extra);
		}

		/** Equal keys mean equal levels, unlocks and settings. */
		List<?> key()
		{
			return List.of(attack, strength, defence, ranged, magic, hp, extra);
		}

		static boolean same(Levels a, Levels b)
		{
			return a == b || (a != null && b != null && a.key().equals(b.key()));
		}

		/** Other skills, unlocks and scenario settings; zero when unknown. */
		int get(String key)
		{
			return extra.getOrDefault(key, 0);
		}

		boolean has(String key)
		{
			return get(key) > 0;
		}

		boolean permits(Entry e)
		{
			return EquipmentRequirements.permits(this, e.a, e.s, e.d, e.r, e.m, e.h, e.extra, false);
		}
	}

	static final class Entry
	{

		final int id;
		final String name;
		final Slot slot;
		final int a, s, d, r, m, h, ticks;
		final boolean twoHanded, moon;
		final Mechanic mechanic;
		final List<Style> styles;
		final Map<String, Integer> extra;

		Entry(
			int id,
			String name,
			Slot slot,
			int a,
			int s,
			int d,
			int r,
			int m,
			int h,
			int ticks,
			boolean twoHanded,
			boolean moon,
			Mechanic mechanic,
			List<Style> styles
		)
		{
			this(id, name, slot, a, s, d, r, m, h, ticks, twoHanded, moon, mechanic, styles, Map.of());
		}

		Entry(
			int id,
			String name,
			Slot slot,
			int a,
			int s,
			int d,
			int r,
			int m,
			int h,
			int ticks,
			boolean twoHanded,
			boolean moon,
			Mechanic mechanic,
			List<Style> styles,
			Map<String, Integer> extra
		)
		{
			this.extra = Map.copyOf(extra);
			this.id = id;
			this.name = name;
			this.slot = slot;
			this.a = a;
			this.s = s;
			this.d = d;
			this.r = r;
			this.m = m;
			this.h = h;
			this.ticks = ticks;
			this.twoHanded = twoHanded;
			this.moon = moon;
			this.mechanic = mechanic;
			this.styles = List.copyOf(styles);
		}
	}

	private static final Map<String, List<Style>> STYLES = loadStyles();
	static final Map<Integer, Entry> ITEMS;
	static final Map<Integer, String> DISCOVERY_REASONS = loadDiscovery();
	static final Set<Integer> DISCOVERED = DISCOVERY_REASONS.keySet();
	static final Map<Integer, Integer> ALIASES = loadAliases();

	static
	{
		Map<Integer, Entry> m = new LinkedHashMap<>();
		// Hand-reviewed rows come first, so later tables cannot replace them.
		loadExpansion(m, "melee-reviewed.tsv");
		loadExpansion(m, "melee-catalog.tsv");
		loadExpansion(m, "melee-generated.tsv");
		// Other versions of supported gear. They keep their own ID for ownership and prices.
		for (var pair : ALIASES.entrySet())
		{
			Entry base = m.get(pair.getValue());
			Entry existing = m.get(pair.getKey());
			if (base != null && pair.getKey() != 34715 && pair.getKey() != 34717 && (existing == null || sameRequirements(existing, base)))
			{
				int id = pair.getKey();
				m.put(
					id,
					new Entry(
						id,
						base.name,
						base.slot,
						base.a,
						base.s,
						base.d,
						base.r,
						base.m,
						base.h,
						base.ticks,
						base.twoHanded,
						base.moon,
						base.mechanic,
						base.styles,
						base.extra
					)
				);
			}
		}
		ITEMS = Collections.unmodifiableMap(m);
	}

	private static Map<String, List<Style>> loadStyles()
	{
		Map<String, List<Style>> result = new HashMap<>();
		for (var row : Tables.rows("combat-styles.tsv"))
		{
			var styles = new ArrayList<Style>();
			for (String entry : row[1].split(","))
			{
				String[] part = entry.split(":");
				styles.add(new Style(part[0], Damage.valueOf(part[1]), Stance.valueOf(part[2])));
			}
			for (String category : row[0].split(","))
			{
				result.put(category, List.copyOf(styles));
			}
		}
		return result;
	}

	static List<Style> categoryStyles(String category)
	{
		var styles = STYLES.get(category);
		if (styles == null)
		{
			throw new IllegalArgumentException("Unsupported category " + category);
		}
		return styles;
	}

	private static Map<Integer, Integer> loadAliases()
	{
		Map<Integer, Integer> result = new TreeMap<>();
		for (var row : Tables.rows("equipment-aliases.tsv"))
		{
			result.put(Integer.parseInt(row[0]), Integer.parseInt(row[1]));
		}
		return Collections.unmodifiableMap(result);
	}

	static int dharokPiece(Entry e)
	{
		if (!e.name.startsWith("Dharok's ") && !e.name.startsWith("Verac's "))
		{
			return 0;
		}
		return e.slot == Slot.HEAD ? 16 : e.slot == Slot.BODY ? 32 : e.slot == Slot.LEGS ? 64 : 0;
	}

	static boolean barrows(Entry e)
	{
		return e.name.startsWith("Dharok's ") || e.name.startsWith("Guthan's ") || e.name.startsWith("Torag's ") || e.name.startsWith("Verac's ");
	}

	static boolean verac(Entry e)
	{
		return e.name.startsWith("Verac's ");
	}

	static int relevantBarrowsPiece(Entry e, int family)
	{
		return (family == 1 && dharok(e)) || (family == 2 && verac(e)) ? dharokPiece(e) : 0;
	}

	static boolean dharok(Entry e)
	{
		return e.name.startsWith("Dharok's ");
	}

	static int dharokHp(Levels l)
	{
		int assumed = l.extra.getOrDefault("dharok_hp", 0);
		return assumed <= 0 ? l.hp : Math.max(1, Math.min(l.hp, assumed));
	}

	static Levels withDharokHp(Levels l, int hp)
	{
		if (l == null)
		{
			return null;
		}
		var extra = new HashMap<>(l.extra);
		if (hp > 0)
		{
			extra.put("dharok_hp", hp);
		}
		else
		{
			extra.remove("dharok_hp");
		}
		return l.with(extra);
	}

	static int voidPiece(Entry e)
	{
		switch (e.id)
		{
			case 11665:
			case 26477:
				return 1;
			case 26463:
			case 8839:
			case 13072:
			case 26469:
				return 2;
			case 26465:
			case 8840:
			case 13073:
			case 26471:
				return 4;
			case 26467:
			case 8842:
				return 8;
			default:
				return 0;
		}
	}

	static int soulreaperStacks(Levels lv)
	{
		return Math.max(0, Math.min(5, lv.extra.getOrDefault("ctl_soulreaper_stacks", 5)));
	}

	static Levels withSoulreaperStacks(Levels lv, int stacks)
	{
		if (lv == null)
		{
			return null;
		}
		var extra = new HashMap<>(lv.extra);
		extra.put("ctl_soulreaper_stacks", Math.max(0, Math.min(5, stacks)));
		return lv.with(extra);
	}

	static boolean soulreaper(Entry e)
	{
		return e.id == 28338 || e.id == 33335;
	}

	static boolean bulwark(Entry e)
	{
		return e.id == 21015 || e.id == 28682;
	}

	static boolean chargedChainmace(Entry e)
	{
		return e.id == 22545 || e.id == 27660;
	}

	static int fuel(Entry e)
	{
		switch (e.id)
		{
			case 10149:
				return 10142;
			case 10146:
				return 10143;
			case 10147:
				return 10144;
			case 10148:
				return 10145;
			case 28834:
				return 28837;
			default:
				return 0;
		}
	}

	static boolean chargedSaeldor(Entry e)
	{
		return e.id == 23995;
	}

	static boolean chargedScythe(Entry e)
	{
		return e.id == 22325 || e.id == 25736 || e.id == 25739;
	}

	static boolean obligator(Entry e)
	{
		return e.id == 34715 || e.id == 34717;
	}

	static boolean chargedObligator(Entry e)
	{
		return e.id == 34715;
	}

	static int purchaseId(Entry e)
	{
		return e.id == 25736 ? 25738 : e.id == 25739 ? 25741 : e.id == 22325 ? 22486 : chargedObligator(e) ? 34717 : e.id == 22981 ? 22983 : e.id;
	}

	static int equivalentId(int id)
	{
		if (id == 33335)
		{
			return 28338;
		}
		if (id == 34715 || id == 34717)
		{
			return id;
		}
		// Only supported equivalents; never canonicalize broken/unsupported gear.
		int base = ALIASES.getOrDefault(id, id);
		Entry a = ITEMS.get(id),
			b = ITEMS.get(base);
		return a != null && b != null && sameRequirements(a, b) ? base : id;
	}

	private static boolean sameRequirements(Entry a, Entry b)
	{
		return a.a == b.a && a.s == b.s && a.d == b.d && a.r == b.r && a.m == b.m && a.h == b.h && a.extra.equals(b.extra);
	}

	private static Map<Integer, String> loadDiscovery()
	{
		Map<Integer, String> result = new TreeMap<>();
		for (var row : Tables.rows("equipment-discovery.tsv"))
		{
			result.put(Integer.parseInt(row[0]), row[1]);
		}
		return Map.copyOf(result);
	}

	private static void loadExpansion(Map<Integer, Entry> into, String resource)
	{
		for (var x : Tables.rows(resource))
		{
			if (x.length != 13 && x.length != 14)
			{
				throw new IllegalStateException("Bad catalog row in " + resource);
			}
			Map<String, Integer> extra = new HashMap<>();
			if (x.length == 14 && !x[13].isEmpty() && !x[13].equals("-"))
			{
				for (String term : x[13].split(","))
				{
					String[] rq = term.split("=", 2);
					extra.put(rq[0], Integer.parseInt(rq[1]));
				}
			}
			int id = Integer.parseInt(x[0]);
			Slot slot = Slot.valueOf(x[2]);
			into.putIfAbsent(
				id,
				new Entry(
					id,
					x[1],
					slot,
					Integer.parseInt(x[7]),
					Integer.parseInt(x[8]),
					Integer.parseInt(x[9]),
					Integer.parseInt(x[10]),
					Integer.parseInt(x[11]),
					Integer.parseInt(x[12]),
					Integer.parseInt(x[4]),
					Boolean.parseBoolean(x[5]),
					slot != Slot.WEAPON && x[1].startsWith("Blood Moon "),
					Mechanic.valueOf(x[6]),
					slot == Slot.WEAPON ? categoryStyles(x[3]) : List.of(),
					extra
				)
			);
		}
	}

	/** Half-percentage units of crush damage/accuracy from Inquisitor armour. */
	static int inquisitorUnits(Entry e)
	{
		return e.id == 24419 ? 1 : e.id == 24420 || e.id == 24421 ? 2 : 0;
	}

	static boolean obsidianWeapon(Entry e)
	{
		String n = e.name.toLowerCase(Locale.ROOT);
		return List.of("tzhaar-ket-em", "tzhaar-ket-om", "toktz-xil-ak", "toktz-xil-ek", "toktz-mej-tal").stream().anyMatch(n::contains);
	}

	static int berserkerEffect(Entry e)
	{
		return e.id == 11128 || e.id == 23240 ? 128 : 0;
	}

	static int obsidianPiece(Entry e)
	{
		String n = e.name.toLowerCase(Locale.ROOT);
		return n.equals("obsidian helmet") || n.equals("obsidian platebody") || n.equals("obsidian platelegs") ? 1 : 0;
	}

	private GearCatalog() {}
}
