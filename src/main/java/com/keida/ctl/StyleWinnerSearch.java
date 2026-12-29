package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleScoring.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;

/** What Ranged and Magic share in {@link WinnerSearch}. */
abstract class StyleWinnerSearch extends WinnerSearch<Item, WholeKitWinners.StyleKit>
{

	/** Everything the player and sidebar fix before a search. */
	static final class Query
	{

		final boolean range, potion, allowLevels, autoPrayer, inventoryRestore, ledger;
		final GearCatalog.Levels lv;
		final Set<Integer> owned;
		final Map<Integer, Long> prices;
		final long budget;
		final PrayerBonuses prayers;
		final double uptime;
		final int ammo, prayerPoints, drain, weapon;
		final Spell spell;

		Query(
			boolean range,
			GearCatalog.Levels lv,
			Set<Integer> owned,
			Map<Integer, Long> prices,
			long budget,
			boolean potion,
			PrayerBonuses prayers,
			double uptime,
			int ammo,
			Spell spell,
			boolean allowLevels,
			int prayerPoints,
			int drain,
			boolean autoPrayer,
			boolean inventoryRestore,
			int weapon
		)
		{
			this.range = range;
			this.lv = lv;
			this.owned = Set.copyOf(owned);
			this.prices = scenarioPrices(prices, owned, spell, lv);
			this.budget = budget;
			this.potion = potion;
			this.prayers = prayers;
			this.uptime = uptime;
			this.ammo = ammo;
			this.spell = spell;
			this.allowLevels = allowLevels;
			this.prayerPoints = prayerPoints;
			this.drain = drain;
			this.autoPrayer = autoPrayer;
			this.inventoryRestore = inventoryRestore;
			this.weapon = weapon;
			ledger = CraftingLedger.active(lv);
		}

		StyleWinnerSearch search(long limit, int liveKits)
		{
			return range ? new RangedWinnerSearch(this, limit, liveKits) : new MagicWinnerSearch(this, limit, liveKits);
		}
	}

	enum SetBonus
	{
		NONE,
		VOID,
		ELITE_VOID,
		AHRIM,
	}

	final Query q;
	final StyleCandidates.Candidates candidates;
	private final int blessing;

	StyleWinnerSearch(Query q, long limit, int liveKits)
	{
		super(q.budget, limit, liveKits);
		this.q = q;
		blessing = blessingPrayer(bestBlessing(q.owned, 0));
		candidates = StyleCandidates.eligibleCandidates(q.range, q.lv, q.owned, q.prices, budget, q.allowLevels);
	}

	final List<Item> available(GearSlot slot)
	{
		return candidates.by.getOrDefault(slot, List.of());
	}

	final boolean forced(GearSlot slot)
	{
		return StyleCandidates.forced(candidates.by, slot, q.lv);
	}

	final boolean usable(Item weapon)
	{
		int id = weapon.id;
		return (q.weapon == 0 || id == q.weapon) && candidates.costs.get(weapon) <= budget && !(defenceTraining(q.lv) && weapon.salamander());
	}

	/** A legal attack; fixed holds every item that has more than additive effects. */
	abstract class StyleAttack extends Attack
	{

		final Item weapon, ammo;
		final Spell spell;
		final RangedStance stance;
		final SetBonus set;
		final boolean twoHanded;
		final Map<GearSlot, Item> fixed;
		final int accuracy, damage;
		private final int prayer;
		private double upkeep;
		private final Map<Long, Double> scored = new HashMap<>();

		StyleAttack(long cost, Item weapon, Item ammo, Spell spell, RangedStance stance, SetBonus set, Map<GearSlot, Item> pieces, Item cape, Item shield)
		{
			super(cost, false);
			this.weapon = weapon;
			this.ammo = ammo;
			this.spell = spell;
			this.stance = stance;
			this.set = set;
			twoHanded = weapon.gear.isTwoHanded();
			fixed = new EnumMap<>(GearSlot.class);
			fixed.putAll(pieces);
			fixed.put(GearSlot.WEAPON, weapon);
			if (ammo != null)
			{
				fixed.put(GearSlot.AMMO, ammo);
			}
			if (shield != null)
			{
				fixed.put(GearSlot.SHIELD, shield);
			}
			if (cape != null)
			{
				fixed.put(GearSlot.CAPE, cape);
			}
			accuracy = accuracy(weapon) + (ammo == null ? 0 : accuracy(ammo));
			damage = damage(weapon, this) + (ammo == null ? 0 : damage(ammo, this));
			prayer = weapon.gear.getBonuses().getPrayer() + (ammo == null || weapon.blowpipe() ? blessing : 0);
		}

		/**
		 * Prices everything but the accessories; false if it can't attack. The made-up stats keep a weak weapon from
		 * looking useless.
		 */
		boolean ready()
		{
			var kit = new EnumMap<>(fixed);
			kit.put(GearSlot.FEET, statsOnly(300, 100));
			var plan = plan(kit, this, 0);
			if (plan == null)
			{
				return false;
			}
			upkeep = TrainingResources.styleCost(fixed, q.range, q.lv, q.potion, q.uptime, plan.result.getAttackSpeed(), spell, q.prices, loadout(fixed));
			for (var i : fixed.values())
			{
				if (i != weapon)
				{
					upkeep -= (repair(i) / HOURS) * q.uptime;
				}
			}
			return true;
		}

		/** It doesn't matter which slot gives the stats, so the scorer gets them all on one made-up item. */
		final double scored(Map<GearSlot, Item> effects, int flags, int a, int d)
		{
			long key = ((long) flags << 48) | ((long) (a + (1 << 20)) << 24) | (d + (1 << 20));
			var known = scored.get(key);
			if (known == null)
			{
				var kit = new EnumMap<>(effects);
				int ha = 0,
					hd = 0;
				for (var i : kit.values())
				{
					ha += accuracy(i);
					hd += damage(i, this);
				}
				kit.put(GearSlot.FEET, statsOnly(a - ha, d - hd));
				var plan = plan(kit, this, 0);
				known = plan == null || !(plan.xp > 0) ? Double.NaN : plan.xp;
				scored.put(key, known);
			}
			return known;
		}

		@Override
		final double upkeep(long repair, int extraPrayer, int flags, int accuracy, int damage)
		{
			if (repair >= UNPRICED || !Double.isFinite(upkeep))
			{
				return Double.POSITIVE_INFINITY;
			}
			double restore = !q.autoPrayer
				? 0
				: PrayerSupply.gpPerHour(
						q.prices.getOrDefault(2434, 0L),
						q.prayerPoints,
						q.drain,
						prayer + extraPrayer,
						q.inventoryRestore || (flags & RESTORE) != 0 || PrayerSupply.equippedBoost(weapon.id)
					);
			double total = upkeep + (repair / HOURS) * q.uptime + restore;
			return Double.isFinite(total) ? total : Double.POSITIVE_INFINITY;
		}

		@Override
		final double minutes(int extraPrayer)
		{
			return PrayerSustain.minutes(q.prayerPoints, q.drain, prayer + extraPrayer);
		}
	}

	private Plan plan(Map<GearSlot, Item> kit, StyleAttack a, long cost)
	{
		return score(kit, q.range, q.lv, q.potion, q.prayers, q.uptime, a.spell, cost, q.prices, q.allowLevels, a.stance);
	}

	/** The stats this style adds up. */
	abstract int accuracy(Item i);

	abstract int damage(Item i, StyleAttack attack);

	abstract Item statsOnly(int accuracy, int damage);

	static Item synthetic(String mode, String name, String slot, int... stats)
	{
		return new Item(
			(
				mode +
				"\t999999\t" +
				name +
				"\t" +
				slot +
				"\t\t0\t0\t\t0\t0\t0\t0\t0\t" +
				stats[0] +
				"\t" +
				stats[1] +
				"\t" +
				stats[2] +
				"\t" +
				stats[3] +
				"\t-\tbuy\t" +
				stats[4] +
				"\t0"
			).split("\t", -1)
		);
	}

	// ---- Set bonuses ---------------------------------------------------

	private static final Set<GearSlot> VOID_SLOTS = Set.of(GearSlot.HEAD, GearSlot.BODY, GearSlot.LEGS, GearSlot.HANDS);
	static final Map<SetBonus, Set<GearSlot>> SET_SLOTS = Map.of(
		SetBonus.NONE,
		Set.of(),
		SetBonus.VOID,
		VOID_SLOTS,
		SetBonus.ELITE_VOID,
		VOID_SLOTS,
		SetBonus.AHRIM,
		Set.of(GearSlot.HEAD, GearSlot.BODY, GearSlot.LEGS, GearSlot.NECK)
	);

	/** NONE never counts a set bonus. A kit that has one is found under that set. */
	static boolean inSet(Item i, SetBonus set, boolean range)
	{
		var slot = i.slot;
		if (!SET_SLOTS.get(set).contains(slot))
		{
			return true;
		}
		String n = i.plainName;
		if (set == SetBonus.AHRIM)
		{
			return slot == GearSlot.NECK ? damnedAmulet(i) : n.startsWith("ahrim's ");
		}
		switch (slot)
		{
			case HEAD:
				return n.contains(range ? "void ranger helm" : "void mage helm");
			case HANDS:
				return n.contains("void knight gloves");
			case BODY:
				return n.contains("elite void top") || (set == SetBonus.VOID && n.contains("void knight top"));
			default:
				return n.contains("elite void robe") || (set == SetBonus.VOID && n.contains("void knight robe"));
		}
	}

	private static boolean damnedAmulet(Item i)
	{
		return i.id == 12851 || i.id == 12853;
	}

	/** Sets the player can complete, with real wearable pieces for each. */
	final Map<SetBonus, Map<GearSlot, Item>> sets()
	{
		var out = new EnumMap<SetBonus, Map<GearSlot, Item>>(SetBonus.class);
		sets: for (var set : SetBonus.values())
		{
			var pieces = new EnumMap<GearSlot, Item>(GearSlot.class);
			for (var slot : SET_SLOTS.get(set))
			{
				Item found = null;
				// Ordinary Void must not use two elite pieces: that is elite Void.
				for (var i : available(slot))
				{
					if (inSet(i, set, q.range) && (found == null || (set == SetBonus.VOID && elite(found) && !elite(i))))
					{
						found = i;
					}
				}
				if (found == null)
				{
					continue sets;
				}
				pieces.put(slot, found);
			}
			if (set != SetBonus.VOID || !elite(pieces.get(GearSlot.BODY)) || !elite(pieces.get(GearSlot.LEGS)))
			{
				out.put(set, pieces);
			}
		}
		return out;
	}

	private boolean elite(Item i)
	{
		return inSet(i, SetBonus.ELITE_VOID, q.range);
	}

	// ---- Slot choices --------------------------------------------------

	/** Upkeep that depends only on wearing the item. */
	long repair(Item i)
	{
		String n = i.plainName;
		var slot = i.slot;
		if (n.startsWith(q.range ? "eclipse moon " : "blue moon ") && slot != GearSlot.WEAPON)
		{
			return 1_500_000 * UNIT;
		}
		if (n.startsWith("ahrim's ") || n.startsWith("karil's "))
		{
			switch (slot)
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
		return damnedAmulet(i) ? UNPRICED : 0;
	}

	final long capital(Collection<Item> items)
	{
		var kit = new EnumMap<GearSlot, Item>(GearSlot.class);
		for (var i : items)
		{
			if (i != null)
			{
				kit.put(i.slot, i);
			}
		}
		return kitCost(kit, q.owned, q.prices, q.lv);
	}

	static List<Item> pair(Item a, Item b)
	{
		return Arrays.asList(a, b);
	}

	@Override
	final WholeKitWinners.StyleKit confirm(Goal goal, Best<Item> best)
	{
		var attack = (StyleAttack) best.attack;
		var kit = new EnumMap<GearSlot, Item>(GearSlot.class);
		kit.put(GearSlot.WEAPON, attack.weapon);
		if (attack.ammo != null)
		{
			kit.put(GearSlot.AMMO, attack.ammo);
		}
		for (var i : best.accessories)
		{
			kit.put(i.slot, i);
		}
		long cost = kitCost(kit, q.owned, q.prices, q.lv);
		if (cost == Long.MAX_VALUE || cost > budget)
		{
			return null;
		}
		var plan = plan(kit, attack, cost);
		if (plan == null)
		{
			return null;
		}
		int prayer = freeAmmoSlot(plan, q.range) ? blessing : 0;
		boolean restore = q.inventoryRestore;
		for (var i : kit.values())
		{
			prayer += i.gear.getBonuses().getPrayer();
			restore |= PrayerSupply.equippedBoost(i.id);
		}
		double upkeep = plan.upkeep + (q.autoPrayer ? PrayerSupply.gpPerHour(q.prices.getOrDefault(2434, 0L), q.prayerPoints, q.drain, prayer, restore) : 0);
		double minutes = PrayerSustain.minutes(q.prayerPoints, q.drain, prayer);
		return confirms(goal, best, plan.xp, cost, upkeep, minutes) ? new WholeKitWinners.StyleKit(plan, minutes, upkeep) : null;
	}
}
