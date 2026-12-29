package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;

import com.keida.ctl.CrabOptimizer.Gear;
import java.util.*;

/**
 * Melee for {@link WinnerSearch}: weapon, style and set bonus decide everything but attack, Strength, defence (Dinh's
 * bulwark) and a few effects. MeleeWinnerModelTest compares that with the scorer for every item.
 */
final class MeleeWinnerSearch extends WinnerSearch<BudgetOptimizer.Choice, WholeKitWinners.MeleeKit>
{

	// Inquisitor's pieces help crush only; the necklace obsidian weapons only.
	static final int INQUISITOR_HELM = 1,
		INQUISITOR_BODY = 2,
		INQUISITOR_LEGS = 4,
		BERSERKER = 8;
	private static final int EFFECTS = 15;

	/** Effects that need several slots. Pieces are matched by the scorer's own names. */
	enum SetBonus
	{
		NONE(Map.of()),
		VOID(
			Map.of(
				Slot.HEAD,
				List.of("void melee helm"),
				Slot.HANDS,
				List.of("void knight gloves"),
				Slot.BODY,
				List.of("void knight top", "elite void top"),
				Slot.LEGS,
				List.of("void knight robe", "elite void robe")
			)
		),
		BLOOD_MOON(armour("blood moon helm", "blood moon chestplate", "blood moon tassets")),
		DHAROK(armour("dharok's helm", "dharok's platebody", "dharok's platelegs")),
		VERAC(armour("verac's helm", "verac's brassard", "verac's plateskirt")),
		OBSIDIAN(armour("obsidian helmet", "obsidian platebody", "obsidian platelegs"));

		final Map<Slot, List<String>> pieces;

		SetBonus(Map<Slot, List<String>> pieces)
		{
			this.pieces = pieces;
		}

		private static Map<Slot, List<String>> armour(String head, String body, String legs)
		{
			return Map.of(Slot.HEAD, List.of(head), Slot.BODY, List.of(body), Slot.LEGS, List.of(legs));
		}

		boolean has(Entry e)
		{
			var names = pieces.get(e.slot);
			String n = e.name.toLowerCase(Locale.ROOT);
			return names != null && names.stream().anyMatch(n::contains);
		}
	}

	private static final List<Slot> VOID_ORDER = List.of(Slot.HEAD, Slot.HANDS, Slot.BODY, Slot.LEGS);

	private final Map<Slot, List<BudgetOptimizer.Choice>> by;
	private final Levels levels;
	private final TrainingMath.Skill skill;
	private final boolean shared, autoPrayer, inventoryRestore;
	private final double uptime, fixedUpkeep;
	private final CrabOptimizer.Boost boost;
	private final TrainingUpkeep.Prices prices;
	private final int blessing, points, drain;

	MeleeWinnerSearch(
		List<Gear> owned,
		Set<Integer> ids,
		List<UpgradePlanner.Quote> quotes,
		Levels levels,
		TrainingMath.Skill skill,
		boolean shared,
		double uptime,
		CrabOptimizer.Boost boost,
		long budget,
		boolean future,
		TrainingUpkeep.Prices prices,
		double fixedUpkeep,
		long limit,
		int liveKits,
		boolean autoPrayer,
		boolean inventoryRestore
	)
	{
		super(budget, limit, liveKits);
		by = BudgetOptimizer.eligibleChoices(owned, ids, quotes, levels, budget, future);
		this.levels = levels;
		this.skill = skill;
		this.shared = shared;
		this.uptime = uptime;
		this.boost = boost;
		this.prices = Objects.requireNonNull(prices);
		this.fixedUpkeep = fixedUpkeep;
		this.autoPrayer = autoPrayer;
		this.inventoryRestore = inventoryRestore;
		blessing = OtherStyleOptimizer.blessingPrayer(OtherStyleOptimizer.bestBlessing(ids, 0));
		points = levels.get("prayer");
		drain = PrayerSustain.meleeDrain(boost);
	}

	// ---- Attacks -------------------------------------------------------

	/** One weapon and style with a fixed set bonus. */
	final class Swing extends Attack
	{

		final BudgetOptimizer.Choice weapon;
		final Style style;
		final SetBonus set;
		/**
		 * Scythe only, 0 if unused. With n, the first n-1 Void slots hold Void and slot n doesn't: that covers every kit
		 * without full Void once, so its charges are never priced too low.
		 */
		final int voidGap;
		final boolean obsidian, bulwark;
		private final double upkeep;
		private final int prayer;
		private final Map<Long, CrabOptimizer.Result> scored = new HashMap<>();

		private Swing(BudgetOptimizer.Choice weapon, Style style, SetBonus set, int voidGap)
		{
			super(weapon.price, chargedScythe(weapon.gear.entry));
			this.weapon = weapon;
			this.style = style;
			this.set = set;
			this.voidGap = voidGap;
			var e = weapon.gear.entry;
			obsidian = obsidianWeapon(e);
			bulwark = GearCatalog.bulwark(e);
			prayer = weapon.gear.prayer + (fuel(e) == 0 ? blessing : 0);
			// Other weapons use a fixed amount per attack at a fixed speed.
			double use = offenceCosts ? 0 : TrainingResources.meleeWeaponCost(result(0, 60, 60, 0), uptime, prices);
			upkeep = use + fixedUpkeep + (barrows(e) ? (100_000 / 15.0) * uptime : 0);
		}

		/** It doesn't matter which slot gives the stats, so the scorer gets them all on one made-up item. */
		private CrabOptimizer.Result result(int flags, int accuracy, int damage, int guard)
		{
			flags &= EFFECTS;
			long key = ((((((long) flags << 16) | (accuracy + (1 << 15))) << 16) | (damage + (1 << 15))) << 20) | (guard + (1 << 19));
			var known = scored.get(key);
			if (known == null)
			{
				var kit = new ArrayList<Gear>();
				kit.add(weapon.gear);
				set.pieces.forEach((slot, names) -> kit.add(named(slot, names.get(0))));
				if ((flags & INQUISITOR_HELM) != 0)
				{
					kit.add(named(Slot.HEAD, "inquisitor's great helm"));
				}
				if ((flags & INQUISITOR_BODY) != 0)
				{
					kit.add(named(Slot.BODY, "inquisitor's hauberk"));
				}
				if ((flags & INQUISITOR_LEGS) != 0)
				{
					kit.add(named(Slot.LEGS, "inquisitor's plateskirt"));
				}
				if ((flags & BERSERKER) != 0)
				{
					kit.add(named(Slot.NECK, "berserker necklace"));
				}
				kit.add(new CrabOptimizer.Gear(entry(Slot.RING, "stats only"), accuracy, accuracy, accuracy, damage, guard, 0, 0, 0, 0));
				known = CrabOptimizer.score(kit, style, levels, skill, uptime, boost);
				scored.put(key, known);
			}
			return known;
		}

		@Override
		double xp(int flags, int accuracy, int damage, int guard)
		{
			return result(flags, accuracy, damage, guard).xp;
		}

		@Override
		double upkeep(long repair, int extraPrayer, int flags, int accuracy, int damage)
		{
			if (!Double.isFinite(upkeep))
			{
				return Double.POSITIVE_INFINITY;
			}
			double use = offenceCosts ? TrainingResources.meleeWeaponCost(result(flags, accuracy, damage, 0), uptime, prices) : 0;
			double restore = !autoPrayer
				? 0
				: PrayerSupply.gpPerHour(
						prices.prayer,
						points,
						drain,
						prayer + extraPrayer,
						inventoryRestore || (flags & RESTORE) != 0 || PrayerSupply.equippedBoost(weapon.gear.entry.id)
					);
			double total = upkeep + use + (repair / HOURS) * uptime + restore;
			return Double.isFinite(total) ? total : Double.POSITIVE_INFINITY;
		}

		@Override
		double minutes(int extraPrayer)
		{
			return PrayerSustain.minutes(points, drain, prayer + extraPrayer);
		}

		@Override
		boolean flagsCombine()
		{
			return true;
		} // each effect has its own slot

		@Override
		List<Object> slotKey()
		{
			return Arrays.asList(style.damage, weapon.gear.entry.twoHanded, set, voidGap, obsidian, bulwark);
		}

		@Override
		List<List<Choice<BudgetOptimizer.Choice>>> choices()
		{
			return MeleeWinnerSearch.this.choices(this);
		}

		/** Weapons that score and cost the same need only the cheapest copy. */
		private List<Object> identity()
		{
			var g = weapon.gear;
			var e = g.entry;
			return Arrays.asList(
				e.name,
				e.ticks,
				e.twoHanded,
				g.stab,
				g.slash,
				g.crush,
				g.str,
				g.defence,
				prayer,
				style.damage,
				style.stance,
				obligator(e) ? style.name : "",
				set,
				voidGap,
				offenceCosts,
				upkeep,
				PrayerSupply.equippedBoost(e.id)
			);
		}
	}

	private static Entry entry(Slot slot, String name)
	{
		return new Entry(999_999, name, slot, 0, 0, 0, 0, 0, 0, 0, false, false, Mechanic.NORMAL, List.of());
	}

	private static Gear named(Slot slot, String name)
	{
		return new CrabOptimizer.Gear(entry(slot, name), 0, 0, 0, 0);
	}

	private List<BudgetOptimizer.Choice> available(Slot slot)
	{
		return by.getOrDefault(slot, List.of());
	}

	@Override
	List<Swing> attacks()
	{
		var possible = EnumSet.of(SetBonus.NONE);
		for (var set : SetBonus.values())
		{
			if (
				set != SetBonus.NONE &&
				set.pieces
					.keySet()
					.stream()
					.allMatch(slot ->
						available(slot)
							.stream()
							.anyMatch(c -> set.has(c.gear.entry))
					)
			)
			{
				possible.add(set);
			}
		}
		var out = new LinkedHashMap<List<Object>, Swing>();
		for (var weapon : available(Slot.WEAPON))
		{
			var e = weapon.gear.entry;
			if (weapon.price > budget)
			{
				continue;
			}
			for (var style : e.styles)
			{
				if (style.stance.share(skill) <= 0 || (!shared && style.stance == TrainingMath.Stance.CONTROLLED))
				{
					continue;
				}
				for (var set : possible)
				{
					if (applies(set, e))
					{
						boolean gaps = set == SetBonus.NONE && chargedScythe(e);
						for (int gap = gaps ? 1 : 0; gap <= (gaps ? VOID_ORDER.size() : 0); gap++)
						{
							work(1);
							var swing = new Swing(weapon, style, set, gap);
							out.merge(swing.identity(), swing, (a, b) ->
								b.cost < a.cost || (b.cost == a.cost && b.weapon.gear.entry.id < a.weapon.gear.entry.id) ? b : a
							);
						}
					}
				}
			}
		}
		return new ArrayList<>(out.values());
	}

	private boolean applies(SetBonus set, Entry weapon)
	{
		switch (set)
		{
			case BLOOD_MOON:
				return weapon.name.toLowerCase(Locale.ROOT).contains("dual macuahuitl");
			case DHAROK:
				return dharok(weapon) && dharokHp(levels) < levels.hp;
			case VERAC:
				return verac(weapon);
			case OBSIDIAN:
				return obsidianWeapon(weapon);
			default:
				return true;
		}
	}

	// ---- Slot choices --------------------------------------------------

	/** NONE never counts a set bonus. A kit that has one is found under that set. */
	private static boolean fits(Entry e, Swing swing)
	{
		if (swing.set.pieces.containsKey(e.slot))
		{
			return swing.set.has(e);
		}
		int at = VOID_ORDER.indexOf(e.slot) + 1;
		if (swing.voidGap == 0 || at == 0 || at > swing.voidGap)
		{
			return true;
		}
		return SetBonus.VOID.has(e) == at < swing.voidGap;
	}

	private static boolean mayBeEmpty(Slot slot, Swing swing)
	{
		int at = VOID_ORDER.indexOf(slot) + 1;
		return !swing.set.pieces.containsKey(slot) && (at == 0 || at >= swing.voidGap);
	}

	private static long repair(Entry e)
	{
		if (e.moon)
		{
			return 1_500_000 * UNIT;
		}
		if (barrows(e))
		{
			switch (e.slot)
			{
				case HEAD:
					return 180_000 * UNIT;
				case BODY:
					return 270_000 * UNIT;
				case LEGS:
					return 240_000 * UNIT;
				default:
					return 0;
			}
		}
		return 0;
	}

	private static int flags(Entry e, Swing swing)
	{
		String n = e.name.toLowerCase(Locale.ROOT);
		int f = PrayerSupply.equippedBoost(e.id) ? RESTORE : 0;
		if (swing.style.damage == Damage.CRUSH)
		{
			if (n.contains("inquisitor's great helm"))
			{
				f |= INQUISITOR_HELM;
			}
			if (n.contains("inquisitor's hauberk"))
			{
				f |= INQUISITOR_BODY;
			}
			if (n.contains("inquisitor's plateskirt"))
			{
				f |= INQUISITOR_LEGS;
			}
		}
		if (swing.obsidian && n.contains("berserker necklace"))
		{
			f |= BERSERKER;
		}
		return f;
	}

	private List<List<Choice<BudgetOptimizer.Choice>>> choices(Swing swing)
	{
		var out = new ArrayList<List<Choice<BudgetOptimizer.Choice>>>();
		for (var slot : Slot.values())
		{
			if (slot == Slot.WEAPON || (slot == Slot.SHIELD && swing.weapon.gear.entry.twoHanded))
			{
				continue;
			}
			var row = new ArrayList<Choice<BudgetOptimizer.Choice>>();
			if (mayBeEmpty(slot, swing) && !BudgetOptimizer.forced(by, slot, levels))
			{
				row.add(new Choice<>(null, null, 0, 0, 0, 0, 0, 0, 0));
			}
			for (var c : available(slot))
			{
				if (fits(c.gear.entry, swing))
				{
					var g = c.gear;
					row.add(
						new Choice<>(
							c,
							null,
							c.price,
							g.attack(swing.style.damage),
							g.str,
							swing.bulwark ? g.defence : 0,
							g.prayer,
							repair(g.entry),
							flags(g.entry, swing)
						)
					);
				}
			}
			out.add(row);
		}
		return out;
	}

	/** Full scoring and settlement of the winner, or null on disagreement. */
	@Override
	WholeKitWinners.MeleeKit confirm(Goal goal, Best<BudgetOptimizer.Choice> best)
	{
		var swing = (Swing) best.attack;
		var kit = new ArrayList<BudgetOptimizer.Choice>();
		kit.add(swing.weapon);
		best.accessories
			.stream()
			.sorted(Comparator.comparing(c -> c.gear.entry.slot))
			.forEach(kit::add);
		var gear = new ArrayList<Gear>();
		var buys = new ArrayList<UpgradePlanner.Quote>();
		long cost = 0;
		int prayer = fuel(swing.weapon.gear.entry) == 0 ? blessing : 0;
		boolean restore = inventoryRestore;
		for (var c : kit)
		{
			gear.add(c.gear);
			cost = CraftingLedger.add(cost, c.price);
			prayer += c.gear.prayer;
			restore |= PrayerSupply.equippedBoost(c.gear.entry.id);
			if (c.price > 0 || c.assembly)
			{
				buys.add(new UpgradePlanner.Quote(c.gear, c.price, c.assembly));
			}
		}
		if (cost == Long.MAX_VALUE || cost > budget)
		{
			return null;
		}
		var result = CrabOptimizer.score(gear, swing.style, levels, skill, uptime, boost);
		double upkeep =
			TrainingUpkeep.melee(result, prices, uptime) +
			fixedUpkeep +
			(autoPrayer ? PrayerSupply.gpPerHour(prices.prayer, points, drain, prayer, restore) : 0);
		double minutes = PrayerSustain.minutes(points, drain, prayer);
		if (!confirms(goal, best, result.xp, cost, upkeep, minutes))
		{
			return null;
		}
		return new WholeKitWinners.MeleeKit(new BudgetOptimizer.Plan(result, cost, buys), upkeep, minutes);
	}
}
