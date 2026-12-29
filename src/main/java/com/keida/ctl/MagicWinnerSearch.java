package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;

import com.bestdps.data.GearSlot;
import java.util.*;

/**
 * Magic for {@link WinnerSearch}: weapon, spell, set bonus, tome and Charge decide everything but accuracy, damage and a
 * few effects. StyleWinnerModelTest compares that with the scorer for every item.
 */
final class MagicWinnerSearch extends StyleWinnerSearch
{

	// ELEMENT: matching elemental amulet; CHAOS: chaos gauntlets on a bolt.
	static final int ELEMENT = 1,
		CHAOS = 2,
		CONFLICTION = 4,
		BRIMSTONE = 8;
	private static final int EFFECTS = 15;

	MagicWinnerSearch(Query q, long limit, int liveKits)
	{
		super(q, limit, liveKits);
	}

	/** A legal weapon/spell with fixed set bonus, tome and Charge state. */
	final class Cast extends StyleAttack
	{

		final Item tome;
		final boolean charged;
		private final List<EnumMap<GearSlot, Item>> effectKits = new ArrayList<>(Collections.nCopies(EFFECTS + 1, null));

		private Cast(Item weapon, Item ammo, Spell spell, SetBonus set, Item tome, Item cape, Map<GearSlot, Item> pieces)
		{
			super(candidates.costs.get(weapon), weapon, ammo, spell, RangedStance.AUTO, set, pieces, cape, tome);
			this.tome = tome;
			charged = cape != null;
		}

		private String element()
		{
			return spell == null ? "" : spell.stats.getElement();
		}

		private boolean bolt()
		{
			return spell != null && spell.stats.getName().endsWith("Bolt");
		}

		private boolean ancient()
		{
			return spell != null && spell.ancient();
		}

		@Override
		double xp(int flags, int extraAccuracy, int extraDamage, int guard)
		{
			flags &= EFFECTS;
			return scored(effects(flags), flags, accuracy + extraAccuracy, damage + extraDamage);
		}

		private EnumMap<GearSlot, Item> effects(int flags)
		{
			var kit = effectKits.get(flags);
			if (kit == null)
			{
				kit = new EnumMap<>(fixed);
				for (var slot : List.of(GearSlot.NECK, GearSlot.HANDS, GearSlot.RING))
				{
					for (var i : available(slot))
					{
						int f = MagicWinnerSearch.this.flags(i, this) & EFFECTS;
						if (f != 0 && (flags & f) == f)
						{
							kit.put(slot, i);
							break;
						}
					}
				}
				effectKits.set(flags, kit);
			}
			return kit;
		}

		@Override
		List<Object> slotKey()
		{
			return Arrays.asList(
				twoHanded,
				set,
				tomeRune(tome),
				spell == null ? 0 : spell.god(),
				charged,
				element(),
				bolt(),
				ancient(),
				q.ledger && weapon.id == 31113
			);
		}

		@Override
		List<List<Choice<Item>>> choices()
		{
			return MagicWinnerSearch.this.choices(this);
		}
	}

	@Override
	int accuracy(Item i)
	{
		return i.gear.getOffensive().getMagic();
	}

	@Override
	int damage(Item i, StyleAttack attack)
	{
		return i.gear.getBonuses().getMagicDamage();
	}

	@Override
	Item statsOnly(int accuracy, int damage)
	{
		return synthetic("M", "stats only", "feet", 0, 0, accuracy, damage, 0);
	}

	@Override
	List<Cast> attacks()
	{
		var tomes = new ArrayList<Item>();
		tomes.add(null);
		var runes = new HashSet<Integer>();
		for (var i : available(GearSlot.SHIELD))
		{
			if (tomeRune(i) != 0 && runes.add(tomeRune(i)))
			{
				tomes.add(i);
			}
		}
		var sets = sets();
		var out = new ArrayList<Cast>();
		for (var weapon : available(GearSlot.WEAPON))
		{
			if (!usable(weapon) || (weapon.powered() && q.spell != null))
			{
				continue;
			}
			var spells = weapon.powered() ? Collections.<Spell>singletonList(null) : StyleIndex.casts(weapon, q.lv, q.spell);
			var ammo = Collections.<Item>singletonList(null);
			if (weapon.salamander())
			{
				ammo = new ArrayList<>(StyleIndex.of(false).projectiles(weapon));
				ammo.removeIf(a -> !candidates.costs.containsKey(a));
			}
			for (var a : ammo)
			{
				for (var spell : spells)
				{
					for (var set : sets.entrySet())
					{
						if (set.getKey() == SetBonus.AHRIM && !weapon.plainName.startsWith("ahrim's "))
						{
							continue;
						}
						work(1);
						for (var tome : tomes)
						{
							if (tome != null && weapon.gear.isTwoHanded())
							{
								continue;
							}
							for (var cape : capes(spell))
							{
								var attack = new Cast(weapon, a, spell, set.getKey(), tome, cape, set.getValue());
								if ((spell == null || spell.allowed(weapon, q.lv, attack.fixed)) && attack.ready())
								{
									out.add(attack);
								}
							}
						}
					}
				}
			}
		}
		return out;
	}

	/** null: any cape that does not trigger Charge, or none. */
	private List<Item> capes(Spell spell)
	{
		var out = new ArrayList<Item>();
		out.add(null);
		if (spell != null && spell.god() != 0)
		{
			for (var i : available(GearSlot.CAPE))
			{
				if (charges(spell, i))
				{
					out.add(i);
					break;
				}
			}
		}
		return out;
	}

	private boolean charges(Spell spell, Item cape)
	{
		return spell != null && spell.charge(q.lv, Map.of(GearSlot.CAPE, cape));
	}

	private int flags(Item i, Cast attack)
	{
		int id = i.id,
			f = PrayerSupply.equippedBoost(id) ? RESTORE : 0;
		String element = attack.element();
		if (!element.isEmpty() && i.slot == GearSlot.NECK && (id == 34428 || i.plainName.equals("amulet of " + element)))
		{
			f |= ELEMENT;
		}
		if (id == 777 && attack.bolt())
		{
			f |= CHAOS;
		}
		if (id == 31106 && !attack.twoHanded)
		{
			f |= CONFLICTION;
		}
		if (id == 22975)
		{
			f |= BRIMSTONE;
		}
		return f;
	}

	private Choice<Item> choice(Item first, Item second, long cost, Cast attack)
	{
		int a = 0,
			d = 0,
			p = 0,
			f = 0;
		long r = 0;
		for (var i : pair(first, second))
		{
			if (i != null)
			{
				a += accuracy(i);
				d += damage(i, attack);
				p += i.gear.getBonuses().getPrayer();
				r += repair(i);
				f |= flags(i, attack);
				// Virtus adds its Ancient bonus per piece, so it is additive too.
				if (attack.ancient() && virtus(i))
				{
					d += 30;
				}
			}
		}
		return new Choice<>(first, second, cost, a, d, 0, p, r, f);
	}

	private static boolean virtus(Item i)
	{
		String n = i.plainName;
		return n.contains("virtus mask") || n.contains("virtus robe top") || n.contains("virtus robe bottom");
	}

	private boolean fits(Item i, GearSlot slot, Cast attack)
	{
		if (!inSet(i, attack.set, false))
		{
			return false;
		}
		if (slot == GearSlot.SHIELD)
		{
			return !attack.twoHanded && tomeRune(i) == tomeRune(attack.tome);
		}
		// Real capes must agree with the attack on Charge XP and rune cost.
		return slot != GearSlot.CAPE || charges(attack.spell, i) == attack.charged;
	}

	private boolean mayBeEmpty(GearSlot slot, Cast attack)
	{
		return !SET_SLOTS.get(attack.set).contains(slot) && !(slot == GearSlot.SHIELD && attack.tome != null) && !(slot == GearSlot.CAPE && attack.charged);
	}

	private List<List<Choice<Item>>> choices(Cast attack)
	{
		var out = new ArrayList<List<Choice<Item>>>();
		var pair = new EnumMap<GearSlot, List<Item>>(GearSlot.class);
		for (var slot : List.of(
			GearSlot.HEAD,
			GearSlot.BODY,
			GearSlot.LEGS,
			GearSlot.NECK,
			GearSlot.CAPE,
			GearSlot.RING,
			GearSlot.SHIELD,
			GearSlot.HANDS,
			GearSlot.FEET
		))
		{
			var items = new ArrayList<Item>();
			if (!forced(slot) && mayBeEmpty(slot, attack))
			{
				items.add(null);
			}
			for (var i : available(slot))
			{
				if (fits(i, slot, attack))
				{
					items.add(i);
				}
			}
			if (slot == GearSlot.HANDS || slot == GearSlot.FEET)
			{
				pair.put(slot, items);
				continue;
			}
			var row = new ArrayList<Choice<Item>>();
			for (var i : items)
			{
				long c = capital(pair(i, null));
				if (c <= budget && c != Long.MAX_VALUE)
				{
					row.add(choice(i, null, c, attack));
				}
			}
			out.add(row);
		}
		// Confliction gauntlets, Avernic treads and the Eye of Ayak can share demon tears, so they're priced together.
		boolean eye = q.ledger && attack.weapon.id == 31113;
		long weapon = eye ? attack.cost : 0;
		var row = new ArrayList<Choice<Item>>();
		for (var h : pair.get(GearSlot.HANDS))
		{
			for (var f : pair.get(GearSlot.FEET))
			{
				long c;
				if (eye)
				{
					c = capital(List.of(attack.weapon, h == null ? attack.weapon : h, f == null ? attack.weapon : f));
					if (c != Long.MAX_VALUE)
					{
						c -= weapon;
					}
				}
				else if (q.ledger && h != null && f != null && CraftingLedger.recipe(h.id) && CraftingLedger.recipe(f.id))
				{
					c = capital(pair(h, f));
				}
				else
				{
					c = CraftingLedger.add(capital(pair(h, null)), capital(pair(f, null)));
				}
				if (c >= 0 && c <= budget && c != Long.MAX_VALUE)
				{
					row.add(choice(h, f, c, attack));
				}
			}
		}
		out.add(row);
		return out;
	}
}
