package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;

import com.bestdps.calc.*;
import com.bestdps.data.*;
import com.keida.ctl.TrainingMath.*;
import java.util.*;

/** XP per hour of one melee kit, from the damage calculator, and the best kits of what the player owns. */
final class CrabOptimizer
{
	private static final DpsCalculator ENGINE = new DpsCalculator();

	static final class Gear
	{
		final Entry entry;
		final int stab, slash, crush, str, defence, prayer;
		final GearItem engineItem;

		Gear(Entry e, int stab, int slash, int crush, int str)
		{
			this(e, stab, slash, crush, str, 0, 0, 0, 0, 0);
		}

		Gear(Entry e, int stab, int slash, int crush, int str, int dstab, int dslash, int dcrush, int drange, int prayer)
		{
			entry = e;
			this.stab = stab;
			this.slash = slash;
			this.crush = crush;
			this.str = str;
			this.defence = dstab + dslash + dcrush + drange;
			this.prayer = prayer;
			engineItem = new GearItem(
				e.id,
				e.name,
				"",
				GearSlot.valueOf(e.slot.name()),
				"",
				e.ticks,
				e.twoHanded,
				new StatBlock(stab, slash, crush, 0, 0, 0, 0, 0, 0),
				new StatBlock(dstab, dslash, dcrush, 0, drange, 0, 0, 0, 0),
				new StatBlock(0, 0, 0, 0, 0, str, 0, 0, prayer)
			);
		}

		int frontierStrength(boolean bulwarkScaled)
		{
			return bulwarkScaled ? 12 * str + defence : str;
		}

		int attack(Damage d)
		{
			return d == Damage.STAB ? stab : d == Damage.SLASH ? slash : crush;
		}
	}

	static final class Result
	{
		final List<Gear> gear;
		final Style style;
		final double dps, xp, accuracy, ticks;
		final int maxHit;

		Result(List<Gear> gear, Style style, double dps, double xp, double accuracy, double ticks, int maxHit)
		{
			this.gear = List.copyOf(gear);
			this.style = style;
			this.dps = dps;
			this.xp = xp;
			this.accuracy = accuracy;
			this.ticks = ticks;
			this.maxHit = maxHit;
		}
	}

	enum Boost
	{
		NONE("No boosts", false, 1, 1),
		SUPER("Super combat (peak)", true, 1, 1),
		BURST("Burst of Strength", false, 1, 1.05),
		SUPER_BURST("Super + Burst of Strength", true, 1, 1.05),
		BASIC("5% melee prayers", false, 1.05, 1.05),
		SUPER_BASIC("Super + 5% prayers", true, 1.05, 1.05),
		MIXED_LOW("Clarity + Superhuman Strength", false, 1.05, 1.10),
		SUPER_MIXED_LOW("Super + Clarity/Superhuman", true, 1.05, 1.10),
		MID("10% melee prayers", false, 1.10, 1.10),
		SUPER_MID("Super + 10% prayers", true, 1.10, 1.10),
		MIXED_HIGH("Improved Reflexes + Ultimate Strength", false, 1.10, 1.15),
		SUPER_MIXED_HIGH("Super + Improved/Ultimate", true, 1.10, 1.15),
		PRAYERS("15% melee prayers", false, 1.15, 1.15),
		SUPER_PRAYERS("Super + 15% prayers", true, 1.15, 1.15),
		CHIVALRY("Chivalry", false, 1.15, 1.18),
		SUPER_CHIVALRY("Super + Chivalry", true, 1.15, 1.18),
		PIETY("Piety", false, 1.20, 1.23),
		SUPER_PIETY("Super + Piety (peak)", true, 1.20, 1.23),
		ZEAL("Zeal", false, 1.25, 1.28),
		SUPER_ZEAL("Super + Zeal (peak)", true, 1.25, 1.28);

		final String label;
		final boolean potion;
		final double accuracy, strength;

		Boost(String label, boolean potion, double a, double s)
		{
			this.label = label;
			this.potion = potion;
			accuracy = a;
			strength = s;
		}

		int level(int base)
		{
			return potion ? base + 5 + (base * 15) / 100 : base;
		}

		boolean prayer()
		{
			return accuracy > 1 || strength > 1;
		}

		Boost withPotion(boolean use)
		{
			return values()[(ordinal() / 2) * 2 + (use ? 1 : 0)];
		}

		public String toString()
		{
			return label;
		}
	}

	/** How likely a Scythe attack is to use a charge: one of its three hits has to do damage. */
	static double scytheChargeProbability(double accuracy, int totalMax)
	{
		int hits = totalMax >= 7 ? 3 : totalMax >= 3 ? 2 : totalMax >= 1 ? 1 : 0;
		return hits == 0 ? 0 : accuracy >= 1 ? 1 : -Math.expm1(hits * Math.log1p(-Math.max(0, accuracy)));
	}

	/** Best owned kit for each weapon, fastest first. */
	static List<Result> rank(List<Gear> owned, Levels levels, Skill skill, boolean shared, double uptime, Boost boost)
	{
		return rank(ownedQuery(owned, levels, skill, shared, boost).calculate(0), levels, skill, uptime, boost);
	}

	static List<Result> rank(BudgetOptimizer.SearchResult found, Levels levels, Skill skill, double uptime, Boost boost)
	{
		var out = new ArrayList<Result>();
		for (var plan : found.weapons)
		{
			out.add(score(plan.result.gear, plan.result.style, levels, skill, uptime, boost));
		}
		return out;
	}

	static Result score(List<Gear> gear, Style style, Levels levels, Skill skill, double uptime, Boost boost)
	{
		return scoreEffective(gear, style, levels, skill, uptime, boost.level(levels.attack), boost.level(levels.strength), boost.accuracy, boost.strength);
	}

	static Result scoreEffective(
		List<Gear> gear,
		Style style,
		Levels levels,
		Skill skill,
		double uptime,
		int attackLevel,
		int strengthLevel,
		double accuracyMultiplier,
		double strengthMultiplier
	)
	{
		Gear weapon = gear.get(0);
		if (weapon.entry.slot != Slot.WEAPON || !weapon.entry.styles.contains(style))
		{
			throw new IllegalArgumentException("invalid weapon style");
		}
		// Soulreaper stacks are the player's assumption, not read from the game.
		var request = new AttackRequest(
			new PlayerLevels(attackLevel, strengthLevel, levels.ranged, levels.magic),
			new PrayerBonuses(accuracyMultiplier, strengthMultiplier, 1, 1, 1, 0),
			null,
			new CombatContext(dharokHp(levels), levels.hp, soulreaper(weapon.entry) ? soulreaperStacks(levels) : 0, false, 1)
		);
		Map<GearSlot, GearItem> items = new EnumMap<>(GearSlot.class);
		for (var g : gear)
		{
			items.put(g.engineItem.getSlot(), g.engineItem);
		}
		int attack = style.stance == Stance.ACCURATE ? 3 : style.stance == Stance.CONTROLLED ? 1 : 0;
		int strength = style.stance == Stance.AGGRESSIVE ? 3 : style.stance == Stance.CONTROLLED ? 1 : 0;
		DpsResult r = ENGINE.melee(request, new Loadout(items), style.damage.name().toLowerCase(Locale.ROOT), attack, strength);
		// Charged Thrust rolls damage twice with a 40% higher max hit; Smash rolls once every 3 ticks. Rounding isn't
		// confirmed in game.
		if (obligator(weapon.entry))
		{
			boolean smash = style.name.equals("Smash"),
				chargedThrust = chargedObligator(weapon.entry) && !smash;
			int max = chargedThrust ? (r.getMaxHit() * 14) / 10 : r.getMaxHit();
			double cycle = smash ? 3 : 5;
			double expected = chargedThrust ? bestOfTwo(max) * r.getAccuracy() : r.getExpectedHit();
			double dps = expected / (cycle * .6);
			return new Result(gear, style, dps, TrainingMath.xpPerHour(skill, style.stance, dps, .875, uptime), r.getAccuracy(), cycle, max);
		}
		double ticks = r.getDps() > 0 ? r.getExpectedHit() / r.getDps() / .6 : weapon.entry.ticks;
		return new Result(
			gear,
			style,
			r.getDps(),
			TrainingMath.xpPerHour(skill, style.stance, r.getDps(), .875, uptime),
			r.getAccuracy(),
			ticks,
			r.getMaxHit()
		);
	}

	/** The average of the better of two hits from 0 to max, where a 0 still counts as 1. */
	static double bestOfTwo(int max)
	{
		double rolls = max + 1.0;
		return max <= 0 ? 0 : ((max * (4.0 * max + 5)) / 6 + 1 / rolls) / rolls;
	}

	/** Searched at full uptime, so that an uptime of zero still has an order. */
	static MeleeQuery ownedQuery(List<Gear> owned, Levels levels, Skill skill, boolean shared, Boost boost)
	{
		return new MeleeQuery(owned, Set.of(), List.of(), levels, skill, shared, 1, boost, false);
	}
}
