package com.keida.ctl;

import static com.keida.ctl.WinnerSearch.Goal;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

/** Every winner is compared with EconomicSearch, compression disabled. */
public class RangedWinnerSearchTest
{

	private static final int[] WEAPONS = {
		861, 859, 9185, 11785, 21902, 26374, 11235, 20997, 25865, 25867, 12926, 31583, 11959, 10034, 810, 868, 28919, 28922, 29000, 29305, 22550, 27610, 10146,
		4212, 4734, 19478, 28869, 25862, 4827, 34681,
	};
	private static final int[] ITEMS = {
		11664, 26475, 8839, 8840, 8842, 13072, 13073, 26469, 26471, 23971, 23975, 23979, 23973, 23977, 23981, 10498, 10499, 22109, 28947, 28951, 28955, 28902,
		9756, 13342, 32879, 12851, 4732, 4736, 4738, 29004, 29007, 29010, 11826, 11828, 11830, 27226, 27229, 27232, 19547, 6585, 6733, 11771, 2550, 13237,
		31088, 31093, 22249, 2577, 7462, 19994, 26235, 21298, 21301, 21304, 10828, 12954, 22322, 1718,
	};

	private static WinnerSearch.Result<WholeKitWinners.StyleKit> run(
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		int ammo,
		boolean allow,
		int drain,
		int weapon
	)
	{
		return new StyleWinnerSearch.Query(true, lv, owned, prices, budget, false, PrayerBonuses.NONE, .9, ammo, null, allow, 99, drain, true, false, weapon)
			.search(WinnerSearch.DEFAULT_LIMIT, WinnerSearch.DEFAULT_LIVE_KITS)
			.run();
	}

	/** Returns how many goals had a winner, or -1 if the reference gave up. */
	private static int compare(
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		int ammo,
		boolean allow,
		int drain,
		int weapon
	)
	{
		var want = EconomicSearch.search(
			true,
			lv,
			owned,
			prices,
			budget,
			false,
			PrayerBonuses.NONE,
			.9,
			ammo,
			null,
			allow,
			99,
			drain,
			1_500_000,
			false,
			true,
			false,
			weapon
		);
		if (!want.complete)
		{
			return -1;
		}
		String label = owned + " " + prices + " " + budget + " " + ammo + " " + drain + " " + lv.extra;
		var got = run(lv, owned, prices, budget, ammo, allow, drain, weapon);
		assertTrue(got.limitReason + label, got.complete && got.verified);
		int winners = 0;
		for (var goal : Goal.values())
		{
			var a = goal == Goal.PRAYER ? want.longestPrayer() : want.best(TrainingEconomics.Order.values()[goal.ordinal()]);
			var b = got.winner(goal);
			assertEquals(goal + label, a.isPresent(), b.isPresent());
			if (a.isEmpty())
			{
				continue;
			}
			winners++;
			var x = a.get();
			var y = b.get();
			assertEquals(goal + label, x.plan.xp, y.plan.xp, 1e-6);
			assertEquals(goal + label, x.plan.cost, y.plan.cost);
			if (goal == Goal.PRAYER)
			{
				assertEquals(goal + label, x.prayerMinutes, y.prayerMinutes, 1e-9);
			}
			else if (goal == Goal.XP)
			{
				assertFalse(goal + label, Double.isFinite(x.upkeep) && !(y.upkeep <= x.upkeep + 1e-6));
			}
			else
			{
				assertEquals(goal + label, x.upkeep, y.upkeep, 1e-6 * Math.max(1, x.upkeep));
			}
		}
		return winners;
	}

	static int fuzz(long seed, int count)
	{
		int winners = 0;
		for (int i = 0; i < count; i++)
		{
			var g = new Random(seed + i);
			var extra = new HashMap<String, Integer>();
			for (var item : OtherStyleOptimizer.ITEMS.values())
			{
				for (String k : item.extra.keySet())
				{
					extra.put(k, 99);
				}
			}
			extra.put("prayer", 99);
			extra.put("crafting", g.nextInt(2) * 99);
			extra.put("smithing", 99);
			if (i % 7 == 0)
			{
				extra.put("ctl_defence_training", 1);
			}
			extra.put("ctl_crystal_hits", new int[] { -1, 0, 200 }[g.nextInt(3)]);
			extra.put("ctl_quiver_recovery", new int[] { 0, 72, 80 }[g.nextInt(3)]);
			extra.put("ctl_skillcape_vorkath", g.nextInt(2));
			extra.put("kandarin_hard", g.nextInt(2));
			if (g.nextInt(3) > 0)
			{
				extra.put(CraftingLedger.ACTIVE, 1);
				extra.put(CraftingLedger.key(CraftingLedger.SHARDS), g.nextInt(400));
				extra.put(CraftingLedger.key(CraftingLedger.ARMOUR_SEED), g.nextInt(5));
			}
			int lvl = i % 5 == 0 ? 75 : 99;
			var lv = new GearCatalog.Levels(99, 99, lvl, lvl, 99, 99, extra);
			var owned = new TreeSet<Integer>();
			var prices = new TreeMap<Integer, Long>();
			owned.add(WEAPONS[i % WEAPONS.length]);
			for (var a : OtherStyleOptimizer.ITEMS.values())
			{
				if (a.gear.getSlot() == GearSlot.AMMO && g.nextInt(3) == 0)
				{
					prices.put(a.gear.getId(), 1L + g.nextInt(900));
				}
			}
			for (int id : new TreeSet<>(OtherStyleOptimizer.SUPPLIES))
			{
				if (g.nextInt(20) > 0)
				{
					prices.put(id, 1L + g.nextInt(800));
				}
			}
			prices.put(23959, 20_000L + g.nextInt(90_000));
			prices.put(23956, 1000L + g.nextInt(60_000));
			if (g.nextInt(3) == 0)
			{
				prices.put(25859, 1000L + g.nextInt(60_000));
			}
			for (int j = 0; j < 5; j++)
			{
				owned.add(ITEMS[g.nextInt(ITEMS.length)]);
			}
			for (int j = 0; j < 4; j++)
			{
				prices.put(ITEMS[g.nextInt(ITEMS.length)], 1000L + g.nextInt(90_000));
			}
			if (i % 3 == 0)
			{
				prices.put(WEAPONS[g.nextInt(WEAPONS.length)], 1000L + g.nextInt(90_000));
			}
			if (i % 8 == 0)
			{
				owned.addAll(Set.of(11664, i % 16 == 0 ? 13072 : 8839, 13073, 8842));
			}
			if (i % 8 == 1)
			{
				owned.addAll(Set.of(25865, 23971, 23975));
			}
			if (i % 8 == 2)
			{
				for (int id : new int[] { 23971, 23975, 23979 })
				{
					prices.put(id, StyleAcquisition.crystalAcquisition(id, prices, lv));
				}
			}
			int ammo = g.nextInt(3) > 0 ? 0 : List.of(892, 11212, 21905, 9244, 811).get(g.nextInt(5));
			int n = compare(
				lv,
				owned,
				prices,
				new long[] { 0, 60_000, 150_000, Long.MAX_VALUE }[g.nextInt(4)],
				ammo,
				i % 4 == 3,
				new int[] { 0, 12, 24 }[i % 3],
				0
			);
			if (n > 0)
			{
				winners += n;
			}
		}
		return winners;
	}

	@Test
	public void randomBanksAndShopsMatchReference()
	{
		assertTrue(fuzz(86400, 300) > 600);
	}

	@Test
	public void crystalArmourSharesShardsAndSeeds()
	{
		// Two pieces and the bow fit the stored shards only when priced together.
		for (int shards : new int[] { 0, 100, 160, 260, 400 })
		{
			for (int seeds : new int[] { 0, 1, 3, 6 })
			{
				for (long budget : new long[] { 0, 20_000, 45_000, 90_000, Long.MAX_VALUE })
				{
					var extra = new HashMap<String, Integer>();
					for (var item : OtherStyleOptimizer.ITEMS.values())
					{
						for (String k : item.extra.keySet())
						{
							extra.put(k, 99);
						}
					}
					extra.putAll(Map.of("prayer", 99, "crafting", 99, "smithing", 99, "ctl_crystal_hits", 0, CraftingLedger.ACTIVE, 1));
					extra.put(CraftingLedger.key(CraftingLedger.SHARDS), shards);
					extra.put(CraftingLedger.key(CraftingLedger.ARMOUR_SEED), seeds);
					var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, extra);
					var prices = new TreeMap<Integer, Long>(Map.of(23959, 30_000L, 23956, 10_000L, 25859, 40_000L, 892, 40L, 2434, 9000L));
					for (int id : new int[] { 25865, 23971, 23975, 23979 })
					{
						prices.put(id, StyleAcquisition.crystalAcquisition(id, prices, lv));
					}
					assertTrue(compare(lv, Set.of(861, 2577, 23977), prices, budget, 0, false, 12, 0) > 0);
				}
			}
		}
	}

	@Test
	public void unlimitedShopCompletes()
	{
		var extra = new HashMap<>(XpBenchmark.MAX.extra);
		extra.put(CraftingLedger.ACTIVE, 1);
		for (var item : OtherStyleOptimizer.ITEMS.values())
		{
			for (String k : item.extra.keySet())
			{
				extra.put(k, 99);
			}
		}
		long start = System.nanoTime();
		var r = run(new GearCatalog.Levels(99, 99, 99, 99, 99, 99, extra), Set.of(861, 10499), XpBenchmark.quotes(), Long.MAX_VALUE, 0, false, 12, 0);
		assertTrue(r.limitReason, r.complete && r.verified);
		assertEquals(4, r.winners.size());
		System.out.println("ranged winners unlimited work " + r.work + ", " + (System.nanoTime() - start) / 1_000_000 + " ms");
	}
}
