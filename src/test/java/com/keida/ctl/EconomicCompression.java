package com.keida.ctl;

import com.keida.ctl.GearCatalog.Slot;
import com.keida.ctl.OtherStyleOptimizer.Item;
import java.util.*;
import java.util.function.*;
import java.util.regex.Pattern;

/** Used by the slow reference searches. Treats plain armour with the same stats as one item. Charged pieces and anything with an effect stay apart. */
final class EconomicCompression
{

	private static final Pattern PLAIN = Pattern.compile(
		"(?:(?:bronze|iron|steel|black|mithril|adamant|rune) (?:full helm|med helm|platebody|platelegs|plateskirt|chainbody)|(?:green|blue|red|black) d'hide (?:body|chaps|vambraces))(?: \\([gt]\\))?"
	);
	// Accessories that are nothing but stats: no sets, charges, prayer or recovery effects.
	private static final Set<String> SIMPLE = Set.of(
		(
			"amulet of power,amulet of glory,amulet of fury,amulet of torture,necklace of anguish,occult necklace,holy symbol,unholy symbol,tormented bracelet,barr" +
			"ows gloves,dragon gloves,rune gloves,adamant gloves,mithril gloves,black gloves,steel gloves,iron gloves,bronze gloves,ranger boots,wizard boots,infin" +
			"ity boots,devout boots,archers ring,archers ring (i),venator ring,magus ring,berserker ring,berserker ring (i),warrior ring,warrior ring (i),seers rin" +
			"g,seers ring (i),tyrannical ring,tyrannical ring (i),brimstone boots,dragon boots,climbing boots"
		).split(",")
	);
	// Ranged and Magic armour that is nothing but stats, by exact ID.
	private static final Set<Integer> STYLE_ARMOUR = Arrays.stream(
		(
			"4089,4091,4093,4095,4097,4099,4101,4103,4105,4107,4109,4111,4113,4115,4117,23047,23050,23053,23056,23059,26531,26533,26535,26537,26539,6916,6918,6920," +
			"6924,12419,12420,12421,12457,12458,12459,11826,11828,11830,21018,21021,21024,24664,24666,24668,24288,24291,24294,27226,27229,27232,27235,27238,27241,4" +
			"26,428,538,540,542,544,546,548,577,579,581,656,658,660,662,664,1017,1033,1035,1063,1095,1129,1167,1169,2581,2900,2910,2920,2930,2940,2655,2657,2663,26" +
			"65,2671,2673,3478,3479,3480,12462,12464,12466,12472,12474,12476,12482,12484,12486,7390,7392,7394,7396,12449,12451,12453,12455,23258,23381,23384,10330," +
			"10332,10334,10336,10338,10340,10342,10344,10364,10366,20199,20202,23336,23339,26221,26223,26225,26227,26229,28933,28936,28939,10370,10378,10386,12492," +
			"12500,12508,19921,19924,19927,19930,19933,19936,3385,3387,3389,3391,3393,13385,13387,13389,20517,20520,20595,27115,27117,27119,5574,5575,5576,9672,967" +
			"4,9676,9678,1725,1727,19707,22249,23354,778,10077,11126,19997,12598,13235,13237,13239,26235,4129,4131,12391,22234,2659,2667,2675,12468,12478,12488,688" +
			"9,11924,11926,12806,12807,12829,12831,21000,22275,22278,22281,22284,25985,12437,23345"
		).split(",")
	)
		.map(Integer::valueOf)
		.collect(java.util.stream.Collectors.toSet());

	private EconomicCompression() {}

	static boolean ordinary(String name)
	{
		return family(name) != null || SIMPLE.contains(name.toLowerCase(Locale.ROOT));
	}

	static int[] styleStats(Item i)
	{
		if (
			i == null ||
			(!ordinary(i.gear.getName()) && !STYLE_ARMOUR.contains(i.id)) ||
			i.slot == com.bestdps.data.GearSlot.WEAPON ||
			i.slot == com.bestdps.data.GearSlot.AMMO ||
			((i.slot == com.bestdps.data.GearSlot.CAPE || i.slot == com.bestdps.data.GearSlot.SHIELD) && !STYLE_ARMOUR.contains(i.id)) ||
			PrayerSupply.equippedBoost(i.id)
		)
		{
			return null;
		}
		var o = i.gear.getOffensive();
		var b = i.gear.getBonuses();
		return new int[] { o.getRanged(), o.getMagic(), b.getRangedStrength(), b.getMagicDamage(), b.getStrength(), b.getPrayer() };
	}

	/** The stats this weapon uses. Ranged keeps melee strength for the atlatl and hunter's spear. */
	static int[] styleStats(Item i, boolean range)
	{
		int[] all = styleStats(i);
		if (all == null)
		{
			return null;
		}
		return range ? new int[] { all[0], all[2], all[4], all[5] } : new int[] { all[1], all[3], all[5] };
	}

	static int[] styleStats(Item i, boolean range, Item weapon)
	{
		var all = styleStats(i, range);
		if (all == null || !range)
		{
			return all;
		}
		String name = weapon.plainName;
		return weapon.atlatl() || name.contains("hunter's spear") ? all : new int[] { all[0], all[1], all[3] };
	}

	static int[] meleeStats(BudgetOptimizer.Choice c)
	{
		if (c == null || c.assembly)
		{
			return null;
		}
		var g = c.gear;
		var e = g.entry;
		if (!ordinary(e.name) || e.slot == Slot.WEAPON || e.slot == Slot.CAPE || e.slot == Slot.SHIELD || e.moon || e.mechanic != GearCatalog.Mechanic.NORMAL)
		{
			return null;
		}
		return new int[] { g.stab, g.slash, g.crush, g.str, g.defence, g.prayer };
	}

	/** When running cost depends on damage, offence has to be equal, not just better. */
	static int[] chargeSensitiveMelee(int[] stats)
	{
		if (stats == null)
		{
			return null;
		}
		var v = Arrays.copyOf(stats, stats.length + 4);
		for (int i = 0; i < 4; i++)
		{
			v[stats.length + i] = -stats[i];
		}
		return v;
	}

	static boolean covers(int[] better, int[] worse)
	{
		if (better == null || worse == null || better.length != worse.length)
		{
			return false;
		}
		for (int i = 0; i < better.length; i++)
		{
			if (better[i] < worse[i])
			{
				return false;
			}
		}
		return true;
	}

	static <T> List<T> ordinaryFront(List<T> values, Function<T, int[]> stats, Function<T, Object> partition, ToLongFunction<T> cost, ToIntFunction<T> id)
	{
		var kept = new ArrayList<T>();
		for (T x : values)
		{
			var xs = stats.apply(x);
			boolean dominated = false;
			if (xs != null)
			{
				for (T y : values)
				{
					if (x == y || !Objects.equals(partition.apply(x), partition.apply(y)))
					{
						continue;
					}
					long xc = cost.applyAsLong(x),
						yc = cost.applyAsLong(y);
					var ys = stats.apply(y);
					if (yc <= xc && covers(ys, xs) && (yc < xc || !covers(xs, ys) || id.applyAsInt(y) < id.applyAsInt(x)))
					{
						dominated = true;
						break;
					}
				}
			}
			if (!dominated)
			{
				kept.add(x);
			}
		}
		return List.copyOf(kept);
	}

	static boolean freeNonnegative(int[] stats, long cost)
	{
		return cost == 0 && stats != null && covers(stats, new int[stats.length]);
	}

	static String family(String name)
	{
		String n = name.toLowerCase(Locale.ROOT);
		return PLAIN.matcher(n).matches() ? n.replaceFirst(" \\([gt]\\)$", "") : null;
	}
}
