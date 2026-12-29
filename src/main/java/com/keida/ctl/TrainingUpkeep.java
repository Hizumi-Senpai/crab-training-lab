package com.keida.ctl;

import java.util.*;

/** Running costs in GP per hour. A missing price is NaN, never free. */
final class TrainingUpkeep
{

	static final class Prices
	{

		final long superCombat, divine, prayer, blood, vial, whip, ascension, nature, death, ether;
		final Map<Integer, Long> tar;
		private final Map<Integer, Long> weaponPrices;

		Prices(long s, long d, long p, long b, long v, long w)
		{
			this(s, d, p, b, v, w, 0, 0, 0);
		}

		Prices(long s, long d, long p, long b, long v, long w, long a, long n, long de)
		{
			this(s, d, p, b, v, w, a, n, de, 0, Map.of());
		}

		Prices(long s, long d, long p, long b, long v, long w, long a, long n, long de, long ether, Map<Integer, Long> tar)
		{
			superCombat = s;
			divine = d;
			prayer = p;
			blood = b;
			vial = v;
			whip = w;
			ascension = a;
			nature = n;
			death = de;
			this.ether = ether;
			this.tar = Map.copyOf(tar);
			var rates = new HashMap<Integer, Long>(tar);
			rates.put(565, b);
			rates.put(22446, v);
			rates.put(4151, w);
			rates.put(34669, a);
			rates.put(561, n);
			rates.put(560, de);
			rates.put(21820, ether);
			rates.put(23685, d);
			rates.put(12695, s);
			rates.put(Upkeep.PRAYER_POTION, p);
			weaponPrices = Map.copyOf(rates);
		}

		Map<Integer, Long> weaponPrices()
		{
			return weaponPrices;
		}

		boolean same(Prices o)
		{
			return (
				o != null &&
				superCombat == o.superCombat &&
				divine == o.divine &&
				prayer == o.prayer &&
				blood == o.blood &&
				vial == o.vial &&
				whip == o.whip &&
				ascension == o.ascension &&
				nature == o.nature &&
				death == o.death &&
				ether == o.ether &&
				tar.equals(o.tar)
			);
		}
	}

	static double doses(long fourDose, double dosesPerHour)
	{
		if (dosesPerHour == 0)
		{
			return 0;
		}
		return fourDose > 0 ? (fourDose * dosesPerHour) / 4 : Double.NaN;
	}

	static double attacks(double ticks, double uptime)
	{
		return ticks > 0 ? (6000 / ticks) * uptime : Double.NaN;
	}

	static double barrows(List<CrabOptimizer.Gear> gear, double uptime)
	{
		int cost = 0;
		for (var g : gear)
		{
			if (GearCatalog.barrows(g.entry))
			{
				switch (g.entry.slot)
				{
					case HEAD:
						cost += 60000;
						break;
					case BODY:
						cost += 90000;
						break;
					case LEGS:
						cost += 80000;
						break;
					case WEAPON:
						cost += 100000;
						break;
					default:
						break;
				}
			}
		}
		return (cost / 15.0) * uptime;
	}

	/** The weapon's charges or fuel, and repairs. */
	static double melee(CrabOptimizer.Result kit, Prices p, double uptime)
	{
		int moon = (int) kit.gear
			.stream()
			.filter(g -> g.entry.moon && g.entry.slot != GearCatalog.Slot.WEAPON)
			.count();
		return TrainingResources.meleeWeaponCost(kit, uptime, p) + moonArmour(moon, uptime) + barrows(kit.gear, uptime);
	}

	static double moonArmour(int pieces, double uptime)
	{
		return ((pieces * 1500000.0) / 45) * uptime;
	}
}
