package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleScoring.*;

import com.bestdps.calc.DpsCalculator;
import com.bestdps.data.GearSlot;
import java.util.*;

/**
 * Ranged for {@link WinnerSearch}: weapon, ammunition, speed, set bonus, kind of cape and Hopper decide everything but
 * accuracy, strength and crystal armour. StyleWinnerModelTest compares that with the scorer for every item.
 */
final class RangedWinnerSearch extends StyleWinnerSearch
{

	private static final List<GearSlot> ARMOUR = List.of(GearSlot.HEAD, GearSlot.LEGS, GearSlot.BODY);
	private static final int HOPPER = 32879;
	private static final Item[] CRYSTAL = {
		synthetic("R", "crystal helm", "head", 0, 0, 0, 0, 0),
		synthetic("R", "crystal legs", "legs", 0, 0, 0, 0, 0),
		synthetic("R", "crystal body", "body", 0, 0, 0, 0, 0),
	};
	/** Crystal pieces to craft or recharge, by ARMOUR index; null if none. */
	private final Item[] crafted = new Item[3];

	RangedWinnerSearch(Query q, long limit, int liveKits)
	{
		super(q, limit, liveKits);
		if (q.ledger)
		{
			for (int n = 0; n < 3; n++)
			{
				for (var i : available(ARMOUR.get(n)))
				{
					if (shared(i) && (crafted[n] == null || candidates.costs.get(i) < candidates.costs.get(crafted[n])))
					{
						crafted[n] = i;
					}
				}
			}
		}
	}

	/** Crystal pieces share shards and seeds, so they're priced together. Recolours are equal; the cheapest is enough. */
	private boolean shared(Item i)
	{
		return q.ledger && crystalComponent(i.id) && !owns(q.owned, i.id);
	}

	final class Shot extends StyleAttack
	{

		final Object cape;
		final Map<Item, Object> capes;
		final boolean hopper, mayHop, crystal;
		final int craft;

		private Shot(
			long cost,
			Item weapon,
			Item ammo,
			RangedStance stance,
			SetBonus set,
			Map<GearSlot, Item> pieces,
			Item cape,
			Map<Item, Object> capes,
			Item hopper,
			int craft
		)
		{
			super(cost, weapon, ammo, null, stance, set, pieces, cape, hopper);
			this.capes = capes;
			this.cape = capes.get(cape);
			this.hopper = hopper != null;
			mayHop = mayHop(weapon);
			this.craft = craft;
			String n = weapon.plainName;
			crystal = n.contains("crystal bow") || n.contains("bow of faerdhinen");
		}

		/** guard: 1 helm, 2 legs, 3 body, as the crystal bow bonus counts them. */
		@Override
		double xp(int flags, int extraAccuracy, int extraDamage, int guard)
		{
			var kit = fixed;
			if (guard > 0)
			{
				kit = new EnumMap<>(fixed);
				if (guard == 1 || guard == 4 || guard == 6)
				{
					kit.put(GearSlot.HEAD, CRYSTAL[0]);
				}
				if (guard == 2 || guard >= 5)
				{
					kit.put(GearSlot.LEGS, CRYSTAL[1]);
				}
				if (guard >= 3)
				{
					kit.put(GearSlot.BODY, CRYSTAL[2]);
				}
			}
			return scored(kit, guard, accuracy + extraAccuracy, damage + extraDamage);
		}

		@Override
		boolean flagsCombine()
		{
			return true;
		}

		@Override
		List<Object> slotKey()
		{
			return Arrays.asList(twoHanded, set, cape, capes, weapon.atlatl(), hopper, mayHop, crystal, craft);
		}

		@Override
		List<List<Choice<Item>>> choices()
		{
			return RangedWinnerSearch.this.choices(this);
		}
	}

	@Override
	int accuracy(Item i)
	{
		return i.gear.getOffensive().getRanged();
	}

	/** Atlatls use melee Strength. */
	@Override
	int damage(Item i, StyleAttack a)
	{
		return a.weapon.atlatl() ? i.gear.getBonuses().getStrength() : i.gear.getBonuses().getRangedStrength();
	}

	@Override
	Item statsOnly(int accuracy, int damage)
	{
		return synthetic("R", "stats only", "feet", accuracy, damage, 0, 0, damage);
	}

	@Override
	long repair(Item i)
	{
		String n = i.plainName;
		if (!n.startsWith("crystal helm") && !n.startsWith("crystal body") && !n.startsWith("crystal legs"))
		{
			return super.repair(i);
		}
		int hits = q.lv.extra.getOrDefault("ctl_crystal_hits", -1);
		long seed = q.prices.getOrDefault(23959, 0L);
		// One seed is worth 15,000 charges; one is used per hit taken.
		return hits == 0 ? 0 : hits < 0 || seed <= 0 || seed > UNPRICED / 3 / hits ? UNPRICED : 3 * hits * seed;
	}

	private static boolean mayHop(Item weapon)
	{
		return !weapon.gear.isTwoHanded() && weapon.gear.getCategory().equalsIgnoreCase("Crossbow");
	}

	/** What a cape does besides stats: how much ammo it saves, the quiver's bonus, and whether that uses splinters. */
	private Object behaviour(Item cape, Item weapon, Item ammo)
	{
		boolean saves = ammo == null ? weapon.thrown() && !weapon.chin() : ammo.id != 4740 && !weapon.salamander();
		var kit = new EnumMap<GearSlot, Item>(GearSlot.class);
		kit.put(GearSlot.WEAPON, weapon);
		if (ammo != null)
		{
			kit.put(GearSlot.AMMO, ammo);
		}
		if (cape != null)
		{
			kit.put(GearSlot.CAPE, cape);
		}
		boolean quiver = DpsCalculator.quiverApplies(loadout(kit));
		return List.of(saves ? recovery(cape, q.lv) : 1.0, quiver, quiver && cape.id == 28951 && !weapon.venator());
	}

	/** Ordinary projectiles differ only in stats and price; drop worse ones. */
	private List<Item> projectiles(Item weapon)
	{
		var rows = new ArrayList<>(StyleIndex.of(true).projectiles(weapon));
		rows.removeIf(a -> !candidates.costs.containsKey(a) || (q.ammo != 0 && a.id != q.ammo));
		var out = new ArrayList<Item>();
		next: for (var a : rows)
		{
			for (var b : rows)
			{
				if (a != b && family(a).equals(family(b)) && covers(b, a) && (!covers(a, b) || b.id < a.id))
				{
					continue next;
				}
			}
			out.add(a);
		}
		return out;
	}

	private static Object family(Item a)
	{
		String n = a.plainName;
		return n.endsWith("(e)") || a.id == 4740 ? a.id : List.of(n.startsWith("seeking "), n.contains("arrow") || n.contains("bolt"));
	}

	private boolean covers(Item a, Item b)
	{
		double p = price(q.prices, a.id),
			r = price(q.prices, b.id);
		return (
			(p <= r || Double.isNaN(r)) &&
			accuracy(a) >= accuracy(b) &&
			a.gear.getBonuses().getRangedStrength() >= b.gear.getBonuses().getRangedStrength() &&
			a.gear.getBonuses().getStrength() >= b.gear.getBonuses().getStrength() &&
			a.gear.getBonuses().getPrayer() >= b.gear.getBonuses().getPrayer()
		);
	}

	@Override
	List<Shot> attacks()
	{
		var sets = sets();
		var out = new ArrayList<Shot>();
		var stances = defenceTraining(q.lv) ? List.of(RangedStance.AUTO) : List.of(RangedStance.RAPID, RangedStance.ACCURATE);
		var hoppers = new ArrayList<Item>();
		hoppers.add(null);
		for (var i : available(GearSlot.SHIELD))
		{
			if (i.id == HOPPER)
			{
				hoppers.add(i);
			}
		}
		for (var weapon : available(GearSlot.WEAPON))
		{
			if (!usable(weapon) || (weapon.selfAmmo() && q.ammo != 0))
			{
				continue;
			}
			for (var ammo : weapon.selfAmmo() ? Collections.<Item>singletonList(null) : projectiles(weapon))
			{
				// Capes that this weapon can wear, and one of each kind.
				var capes = new HashMap<Item, Object>();
				capes.put(null, behaviour(null, weapon, ammo));
				for (var i : available(GearSlot.CAPE))
				{
					if (supportsWeapon(i, weapon, true))
					{
						capes.put(i, behaviour(i, weapon, ammo));
					}
				}
				var kinds = new HashMap<Object, Item>();
				capes.forEach((i, b) ->
				{
					if (i != null)
					{
						kinds.put(b, i);
					}
				});
				kinds.put(capes.get(null), null);
				for (var set : sets.entrySet())
				{
					for (int craft = 0; craft < 8; craft++)
					{
						long cost = cost(weapon, craft, set.getKey());
						if (cost < 0 || cost > budget)
						{
							continue;
						}
						for (var cape : kinds.values())
						{
							for (var hopper : mayHop(weapon) ? hoppers : hoppers.subList(0, 1))
							{
								for (var stance : stances)
								{
									if (stance == RangedStance.ACCURATE && weapon.salamander())
									{
										continue;
									}
									work(1);
									var shot = new Shot(cost, weapon, ammo, stance, set.getKey(), set.getValue(), cape, capes, hopper, craft);
									if (shot.ready())
									{
										out.add(shot);
									}
								}
							}
						}
					}
				}
			}
		}
		return out;
	}

	/** The weapon plus the crystal pieces in this bit mask, or -1 if impossible. */
	private long cost(Item weapon, int craft, SetBonus set)
	{
		var kit = new ArrayList<Item>();
		kit.add(weapon);
		for (int n = 0; n < 3; n++)
		{
			if ((craft & (1 << n)) != 0)
			{
				if (crafted[n] == null || SET_SLOTS.get(set).contains(ARMOUR.get(n)))
				{
					return -1;
				}
				kit.add(crafted[n]);
			}
		}
		long cost = craft == 0 ? candidates.costs.get(weapon) : capital(kit);
		return cost == Long.MAX_VALUE ? -1 : cost;
	}

	private Choice<Item> choice(Item i, long cost, Shot shot)
	{
		if (i == null)
		{
			return new Choice<>(null, null, 0, 0, 0, 0, 0, 0, 0);
		}
		int at = ARMOUR.indexOf(i.slot) + 1;
		boolean crystal = shot.crystal && at > 0 && i.plainName.contains(CRYSTAL[at - 1].gear.getName());
		return new Choice<>(
			i,
			null,
			cost,
			accuracy(i),
			damage(i, shot),
			crystal ? at : 0,
			i.gear.getBonuses().getPrayer(),
			repair(i),
			PrayerSupply.equippedBoost(i.id) ? RESTORE : 0
		);
	}

	private List<List<Choice<Item>>> choices(Shot shot)
	{
		var out = new ArrayList<List<Choice<Item>>>();
		for (var slot : GearSlot.values())
		{
			if (slot == GearSlot.WEAPON || slot == GearSlot.AMMO || (slot == GearSlot.SHIELD && shot.twoHanded))
			{
				continue;
			}
			var row = new ArrayList<Choice<Item>>();
			out.add(row);
			int at = ARMOUR.indexOf(slot);
			// Its price is already part of the attack.
			if (at >= 0 && (shot.craft & (1 << at)) != 0)
			{
				row.add(choice(crafted[at], 0, shot));
				continue;
			}
			if (
				!forced(slot) &&
				!SET_SLOTS.get(shot.set).contains(slot) &&
				!(slot == GearSlot.SHIELD && shot.hopper) &&
				(slot != GearSlot.CAPE || shot.cape.equals(shot.capes.get(null)))
			)
			{
				row.add(choice(null, 0, shot));
			}
			for (var i : available(slot))
			{
				if (
					!supportsWeapon(i, shot.weapon, true) ||
					shared(i) ||
					!inSet(i, shot.set, true) ||
					(slot == GearSlot.SHIELD && shot.mayHop && (i.id == HOPPER) != shot.hopper) ||
					(slot == GearSlot.CAPE && !shot.capes.get(i).equals(shot.cape))
				)
				{
					continue;
				}
				long cost = candidates.costs.get(i);
				if (cost <= budget)
				{
					row.add(choice(i, cost, shot));
				}
			}
		}
		return out;
	}
}
