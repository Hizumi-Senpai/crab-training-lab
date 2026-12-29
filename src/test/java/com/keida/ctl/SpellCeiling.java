package com.keida.ctl;

import static com.keida.ctl.GearTraits.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;

import com.bestdps.calc.*;
import com.bestdps.data.*;
import com.keida.ctl.GearCatalog.Levels;
import java.util.*;

/**
 * Gemstone Crab only. An ordinary elemental hit with min 0 has maximum
 * expectation at accuracy 1. Use the same tier, integer rounding and casting
 * XP as the reference. Never bound manual supplies or unsupported procs.
 */
final class SpellCeiling
{

	private final Spell spell;
	private final int base, bonus, ticks, effective;
	private static final long DEFENCE = DpsCalculator.DEFENCE_ROLL;
	/** The amulet and tome that strengthen this spell. */
	private final long amulet, tome;
	private final boolean bolt, smoke, defensive;
	private final double uptime;

	private static final Set<Integer> STAFF = Set.of(
		1379,
		1381,
		1383,
		1385,
		1387,
		1389,
		1391,
		1393,
		1395,
		1397,
		1399,
		1401,
		1403,
		1405,
		1407,
		3053,
		3054,
		6562,
		6563,
		6603,
		11787,
		11789,
		12795,
		12796,
		20730,
		20733,
		20736,
		20739,
		21198,
		21200,
		4675,
		6908,
		6910,
		6912,
		6914,
		9084,
		10440,
		10442,
		10444,
		12199,
		12263,
		12275,
		11791,
		11998,
		12000,
		12422,
		12902,
		21006,
		22296,
		22368,
		23342,
		23363,
		24144,
		24422,
		24423,
		24424,
		24425,
		30634,
		27624,
		28260,
		28262,
		28264,
		28266,
		28988,
		29594,
		30070
	);
	// Explicit reviewed direct-hit autocast contexts. Secondary effects
	// (freeze, poison, healing, debuffs, grasp) do not enter this economic
	// XP model. Keep spellbooks separate for Virtus and staff modifiers.
	private static final Set<Integer> ANCIENT = Set.of(4675, 6914, 21006, 24422, 24424, 24425, 27624, 28988, 30070);
	private static final Set<Integer> ARCEUUS = Set.of(9013, 21276, 28988, 11791, 12902, 29594, 6914, 21006, 24422, 24424, 24425);

	static boolean ordinary(Item w, Spell spell, Levels lv)
	{
		if (spell == null || spell.manualSupply() || !w.eligible(lv, false) || !spell.unlocked(lv))
		{
			return false;
		}
		int id = w.id;
		if (spell.ancient())
		{
			return ANCIENT.contains(id) && spell.allowed(w, lv, Map.of());
		}
		if (spell.arceuus())
		{
			return ARCEUUS.contains(id) && spell.allowed(w, lv, Map.of());
		}
		return STAFF.contains(id) && !spell.stats.getElement().isEmpty();
	}

	static SpellCeiling create(Item weapon, Spell spell, Levels lv, boolean potion, PrayerBonuses prayers, double uptime)
	{
		String name = weapon.plainName;
		if (
			spell.manualSupply() ||
			(spell.stats.getElement().isEmpty() && !spell.ancient() && !spell.arceuus()) ||
			uptime <= 0 ||
			(name.contains("twinflame") && weapon.id != 30634) ||
			name.contains("sanguinesti") ||
			name.contains("dawnbringer")
		)
		{
			return null;
		}
		return new SpellCeiling(name, spell, lv, potion, prayers, uptime);
	}

	private SpellCeiling(String name, Spell spell, Levels lv, boolean potion, PrayerBonuses prayers, double uptime)
	{
		this.spell = spell;
		this.uptime = uptime;
		defensive = defenceTraining(lv);
		var stats = effectiveSpell(spell, lv);
		effective = RollMath.prayerLevel(lv.magic + (potion ? 4 : 0), prayers.getMagicAccuracy()) + 9;
		base = DpsCalculator.elementalMaxHit(stats, lv.magic + (potion ? 4 : 0)) + stats.getElementalUnlockBonus();
		smoke =
			!stats.getElement().isEmpty() && (name.contains("smoke battlestaff") || name.contains("mystic smoke staff") || name.contains("twinflame staff"));
		bonus = (int) Math.round(prayers.getMagicDamagePercent() * 10) + (smoke ? 100 : 0);
		// Twinflame's secondary hit is intentionally absent from XP_ENGINE.
		ticks = name.contains("twinflame staff") ? 6 : !stats.getElement().isEmpty() && name.contains("harmonised nightmare staff") ? 4 : 5;
		amulet = GearTraits.relevant(OtherStyleOptimizer.ITEMS.get(1381), spell, false) & GearTraits.ANY_AMULET;
		bolt = stats.getName().endsWith("Bolt");
		String element = stats.getElement();
		tome = element.equals("fire")
			? GearTraits.TOME_FIRE
			: element.equals("water")
				? GearTraits.TOME_WATER
				: element.equals("earth")
					? GearTraits.TOME_EARTH
					: 0;
	}

	// Scratch belongs to a single worker. No gear references escape the inner loop.
	static final class Roll
	{

		int hit, ticks;
		double accuracy, expected, xp;
	}

	double upper(State state)
	{
		return evaluate(state, null);
	}

	// A finite result with scratch is the ordinary direct-hit XP. Full scoring
	// remains authoritative for winners, ties, repairs and special effects.
	double evaluate(State state, Roll scratch)
	{
		long traits = state.traits;
		if (has(traits, AHRIM) && state.kit.get(GearSlot.WEAPON).plainName.startsWith("ahrim's "))
		{
			return Double.POSITIVE_INFINITY;
		}
		boolean mageVoid = has(traits, VOID_BODY | VOID_MAGE_HELM),
			matchingTome = (traits & tome) != 0;
		int hit = base;
		if (bolt && has(traits, CHAOS_GAUNTLETS))
		{
			hit += 3;
		}
		if ((traits & amulet) != 0)
		{
			hit += 2;
		}
		int damage = state.damage + bonus + (mageVoid && has(traits, ELITE) ? 50 : 0);
		if (spell.ancient())
		{
			damage += 30 * (int) (traits & ALL_VIRTUS);
		}
		hit += Math.floorDiv(hit * damage, 1000);
		if (matchingTome)
		{
			hit = (hit * 11) / 10;
		}
		if (scratch == null)
		{
			return targetRate(RollMath.expectedHit(1, 0, hit, 1) / (ticks * .6));
		}
		long attack = RollMath.attackRoll(mageVoid ? (effective * 29) / 20 : effective, state.accuracy);
		if (smoke)
		{
			attack = Math.floorDiv(attack * 11, 10);
		}
		if (matchingTome && tome == TOME_WATER)
		{
			attack = Math.floorDiv(attack * 11, 10);
		}
		boolean confliction = has(traits, CONFLICTION) && !state.kit.get(GearSlot.WEAPON).gear.isTwoHanded();
		double accuracy = chance(attack, DEFENCE, confliction);
		if (has(traits, BRIMSTONE))
		{
			accuracy = accuracy * .75 + chance(attack, (DEFENCE * 9) / 10, confliction) * .25;
		}
		scratch.hit = hit;
		scratch.ticks = ticks;
		scratch.accuracy = accuracy;
		scratch.expected = RollMath.expectedHit(accuracy, 0, hit, 1);
		scratch.xp = targetRate(scratch.expected / (ticks * .6));
		return scratch.xp;
	}

	private double targetRate(double dps)
	{
		return defensive ? defenceRate(false, dps, uptime) : rate(false, dps, ticks, spell.baseXp, uptime);
	}

	private static double chance(long attack, long defence, boolean confliction)
	{
		return confliction ? DpsCalculator.conflictionAccuracy(attack, defence) : RollMath.normalAccuracy(attack, defence);
	}
}
