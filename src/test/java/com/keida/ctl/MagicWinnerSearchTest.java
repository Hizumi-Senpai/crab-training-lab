package com.keida.ctl;

import static com.keida.ctl.WinnerSearch.Goal;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

/** Every winner is compared with EconomicSearch, compression disabled. */
public class MagicWinnerSearchTest
{

	private static final Spell[] GOD = { Spell.SARADOMIN_STRIKE, Spell.CLAWS_OF_GUTHIX, Spell.FLAMES_OF_ZAMORAK };

	private static StyleWinnerSearch search(
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		Spell spell,
		boolean allow,
		int drain,
		long limit,
		int live,
		int weapon
	)
	{
		return new StyleWinnerSearch.Query(
			false,
			lv,
			owned,
			prices,
			budget,
			false,
			PrayerBonuses.NONE,
			.9,
			0,
			spell,
			allow,
			99,
			drain,
			true,
			false,
			weapon
		).search(limit, live);
	}

	private static WinnerSearch.Result<WholeKitWinners.StyleKit> run(
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		Spell spell,
		int drain
	)
	{
		return search(lv, owned, prices, budget, spell, false, drain, WinnerSearch.DEFAULT_LIMIT, WinnerSearch.DEFAULT_LIVE_KITS, 0).run();
	}

	/** Returns how many goals had a winner. */
	private static int compare(
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		Spell spell,
		boolean allow,
		int drain,
		int weapon
	)
	{
		var want = EconomicSearch.search(
			false,
			lv,
			owned,
			prices,
			budget,
			false,
			PrayerBonuses.NONE,
			.9,
			0,
			spell,
			allow,
			99,
			drain,
			2_000_000,
			false,
			true,
			false,
			weapon
		);
		String label = owned + " " + prices + " " + budget + " " + spell + " " + drain + " " + lv.extra;
		assertTrue(want.limitReason + label, want.complete);
		var got = search(lv, owned, prices, budget, spell, allow, drain, WinnerSearch.DEFAULT_LIMIT, WinnerSearch.DEFAULT_LIVE_KITS, weapon).run();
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

	private static GearCatalog.Levels god(int magic, boolean charge, Map<String, Integer> extra)
	{
		return OtherStyleOptimizer.godScenario(new GearCatalog.Levels(99, 99, 99, 99, magic, 99, extra), true, true, true, charge);
	}

	private static Map<Integer, Long> supplies(long price)
	{
		var out = new TreeMap<Integer, Long>();
		for (int id : OtherStyleOptimizer.SUPPLIES)
		{
			out.put(id, price);
		}
		return out;
	}

	@Test
	public void chargeRunesAreNotFree()
	{
		// Independent review finding: the cape is best for XP, not for cost.
		var r = run(god(99, true, Map.of("prayer", 99)), Set.of(2415, 2412), Map.of(556, 100L, 554, 100L, 565, 100L), 0, Spell.SARADOMIN_STRIKE, 0);
		var xp = r.winner(Goal.XP).orElseThrow();
		var cheap = r.winner(Goal.UPKEEP).orElseThrow();
		assertEquals(2412, xp.plan.kit.get(GearSlot.CAPE).gear.getId());
		assertEquals(870942.857142857, xp.upkeep, 1e-6);
		assertFalse(cheap.plan.kit.containsKey(GearSlot.CAPE));
		assertEquals(864000, cheap.upkeep, 1e-6);
	}

	@Test
	public void chargeAndCapeCasesMatchReference()
	{
		int[] staff = { 2415, 2416, 2417 },
			cape = { 2412, 2413, 2414 },
			imbued = { 21791, 21793, 21795 };
		for (int magic : new int[] { 79, 80, 99 })
		{
			for (boolean charge : new boolean[] { false, true })
			{
				for (int n = 0; n < 3; n++)
				{
					for (int mask = 0; mask < 8; mask++)
					{
						var owned = new HashSet<Integer>();
						owned.add(staff[n]);
						if ((mask & 1) != 0)
						{
							owned.add(cape[n]);
						}
						if ((mask & 2) != 0)
						{
							owned.add(imbued[n]);
						}
						if ((mask & 4) != 0)
						{
							owned.add(cape[(n + 1) % 3]);
						}
						for (int drain : new int[] { 0, 12 })
						{
							for (boolean missing : new boolean[] { false, true })
							{
								var prices = new HashMap<>(Map.of(556, 4L, 554, 5L, 565, 201L, 2434, 8000L));
								if (missing)
								{
									prices.remove(565);
								}
								compare(god(magic, charge, Map.of("prayer", 99)), owned, prices, 0, GOD[n], false, drain, 0);
							}
						}
					}
				}
			}
		}
		for (boolean charge : new boolean[] { false, true })
		{
			for (int drain : new int[] { 0, 12 })
			{
				compare(
					god(99, charge, Map.of("prayer", 99)),
					Set.of(22296, 24144, 11791, 2412, 2413, 2414, 21791, 21793, 21795),
					supplies(100),
					0,
					null,
					false,
					drain,
					0
				);
			}
		}
	}

	@Test
	public void randomBanksAndShopsMatchReference()
	{
		int[] weapons = { 1387, 4675, 21006, 30634, 4710, 11905, 31113, 27275, 10148, 24423, 11791, 8841, 22296, 2415, 12902, 22323 };
		int[] items = {
			11663, 8839, 8840, 8842, 13072, 13073, 12851, 4708, 4712, 4714, 31106, 22975, 777, 34425, 34428, 34407, 26241, 26243, 26245, 13202, 13342, 2412,
			2413, 2414, 20714, 25574, 30064, 29013, 29016, 29019, 12002, 21021, 28939, 28313, 13235, 21791, 1718, 4095, 4097, 2579,
		};
		int winners = 0,
			sets = 0;
		for (int i = 0; i < 300; i++)
		{
			var g = new Random(751134L + i);
			var extra = new HashMap<String, Integer>(Map.of("ancient", 1, "kingdom", 1, "prayer", 99, "slayer", 99));
			if (i % 7 == 0)
			{
				extra.put("ctl_defence_training", 1);
			}
			var lv = god(i % 5 == 0 ? 75 : 99, i % 2 == 0, extra);
			var owned = new TreeSet<Integer>();
			owned.add(weapons[i % weapons.length]);
			var prices = new TreeMap<Integer, Long>();
			for (int id : new TreeSet<>(OtherStyleOptimizer.SUPPLIES))
			{
				if (g.nextInt(20) > 0)
				{
					prices.put(id, 1L + g.nextInt(800));
				}
			}
			for (int j = 0; j < 5; j++)
			{
				owned.add(items[g.nextInt(items.length)]);
			}
			for (int j = 0; j < 4; j++)
			{
				prices.put(items[g.nextInt(items.length)], 1000L + g.nextInt(90_000));
			}
			if (i % 3 == 0)
			{
				prices.put(weapons[g.nextInt(weapons.length)], 1000L + g.nextInt(90_000));
			}
			if (i % 16 == 0)
			{
				owned.addAll(Set.of(11663, i % 32 == 0 ? 13072 : 8839, 13073, 8842));
			}
			if (i % 16 == 1)
			{
				owned.addAll(Set.of(4710, 4708, 4712, 4714, 12851));
			}
			if (i % 16 < 2)
			{
				sets++;
			}
			prices.put(10145, 10L);
			var spell = i % 2 == 0 ? null : List.of(Spell.FIRE_BOLT, Spell.ICE_BARRAGE, Spell.FIRE_SURGE, Spell.WATER_BOLT, GOD[i % 3]).get(g.nextInt(5));
			winners += compare(
				lv,
				owned,
				prices,
				new long[] { 0, 60_000, 150_000, Long.MAX_VALUE }[g.nextInt(4)],
				spell,
				i % 4 == 3,
				new int[] { 0, 12, 24 }[i % 3],
				0
			);
		}
		assertTrue(winners > 600);
		assertTrue(sets > 30);
	}

	@Test
	public void sharedTearsArePricedOncePerKit()
	{
		int joint = 0;
		for (int i = 0; i < 60; i++)
		{
			var g = new Random(9100L + i);
			var extra = new HashMap<String, Integer>(Map.of("prayer", 99, "crafting", 99, "smithing", 99, "runecraft", 99, "strength", 99));
			extra.put(CraftingLedger.ACTIVE, 1);
			extra.put(CraftingLedger.key(CraftingLedger.TEARS), g.nextInt(19_000));
			var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, extra);
			long tear = 20 + g.nextInt(100);
			var prices = supplies(50);
			prices.put(CraftingLedger.TEARS, tear);
			prices.put(31115, 40_000L);
			prices.put(31106, 50_000_000L);
			for (int id = 31091; id <= 31097; id++)
			{
				prices.put(id, 1L);
			}
			var owned = new TreeSet<>(Set.of(31109, 19544, 1387, 31088, 13235, 13237, 13239));
			if (g.nextBoolean())
			{
				owned.add(31115);
			}
			long budget = tear * (500 + g.nextInt(20_000));
			compare(lv, owned, prices, budget, i % 2 == 0 ? Spell.FIRE_SURGE : null, false, 12, 0);
			for (var w : run(lv, owned, prices, budget, null, 12).winners.values())
			{
				if (
					w.plan.kit
						.values()
						.stream()
						.filter(x -> x.gear.getId() == 31106 || StyleAcquisition.treadsMask(x.gear.getId()) > 0)
						.count() == 2
				)
				{
					joint++;
				}
			}
		}
		assertTrue(joint > 20);
	}

	@Test
	public void unlimitedAllSpellSearchCompletesWithTheReferenceWinners()
	{
		// Reference values: EconomicSearch without its production limits,
		// 78,147,148 visits. The normal limits stop before an answer.
		var extra = new HashMap<>(XpBenchmark.MAX.extra);
		extra.put(CraftingLedger.ACTIVE, 1);
		extra.put("ancient", 1);
		extra.put("kingdom", 1);
		extra.put("slayer", 99);
		var r = run(new GearCatalog.Levels(99, 99, 99, 99, 99, 99, extra), Set.of(1381, 1387, 4675, 11905), XpBenchmark.quotes(), Long.MAX_VALUE, null, 12);
		assertTrue(r.limitReason, r.complete);
		double[][] want = {
			{ 111343.727228528, 23_850_000 },
			{ 74576.281917276, 27_050_000 },
			{ 81036.456114522, 19_750_000 },
			{ 75792.915860934, 32_200_000 },
		};
		for (var goal : Goal.values())
		{
			var w = r.winner(goal).orElseThrow();
			assertEquals(want[goal.ordinal()][0], w.plan.xp, 1e-6);
			assertEquals((long) want[goal.ordinal()][1], w.plan.cost);
		}
		assertEquals(92167.496937526, r.winner(Goal.UPKEEP).orElseThrow().upkeep, 1e-6);
		assertEquals(92459.824046921, r.winner(Goal.GP_PER_XP).orElseThrow().upkeep, 1e-6);
		assertEquals(14.85, r.winner(Goal.PRAYER).orElseThrow().prayerMinutes, 1e-9);
		System.out.println("magic winners unlimited all-spell work " + r.work);
	}

	@Test
	public void oneWeaponScopeKeepsThatWeapon()
	{
		var prices = supplies(100);
		prices.put(1718, 5000L);
		prices.put(4095, 9000L);
		compare(god(99, false, Map.of("prayer", 99)), Set.of(1381, 1387, 11905), prices, 20_000, null, false, 12, 1381);
		for (var w : search(god(99, false, Map.of()), Set.of(1381, 1387, 11905), prices, 20_000, null, false, 12, 100_000, 1000, 1381)
			.run()
			.winners.values())
			{
			assertEquals(1381, w.plan.kit.get(GearSlot.WEAPON).gear.getId());
		}
	}

	@Test
	public void equalXpPrefersLowerRunningCost()
	{
		// Two free kits with the same XP; only one needs Ahrim's repairs.
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of());
		var r = run(lv, Set.of(1387, 4712, 4091), supplies(1), 0, Spell.FIRE_STRIKE, 0);
		var ref = EconomicSearch.search(
			false,
			lv,
			Set.of(1387, 4712, 4091),
			supplies(1),
			0,
			false,
			PrayerBonuses.NONE,
			.9,
			0,
			Spell.FIRE_STRIKE,
			false,
			99,
			0,
			100_000,
			false,
			true,
			false
		);
		double most = ref.best(TrainingEconomics.Order.XP).orElseThrow().plan.xp;
		double cheapest = ref.options
			.stream()
			.filter(o -> o.plan.xp == most)
			.mapToDouble(o -> o.upkeep)
			.min()
			.orElseThrow();
		assertEquals(most, r.winner(Goal.XP).orElseThrow().plan.xp, 1e-9);
		assertEquals(cheapest, r.winner(Goal.XP).orElseThrow().upkeep, 1e-9);
	}

	@Test
	public void limitsNeverPublishAWinner()
	{
		var lv = XpBenchmark.MAX;
		var q = XpBenchmark.quotes();
		var work = search(lv, Set.of(1387), q, 10_000_000, Spell.FIRE_STRIKE, false, 12, 500, 1000, 0).run();
		assertFalse(work.complete);
		assertTrue(work.verified);
		assertEquals("work limit", work.limitReason);
		assertTrue(work.winners.isEmpty());
		assertEquals(500, work.work);
		var memory = search(lv, Set.of(1387), q, 10_000_000, Spell.FIRE_STRIKE, false, 12, 1_000_000, 1, 0).run();
		assertFalse(memory.complete);
		assertEquals("partial-kit memory limit", memory.limitReason);
		assertTrue(memory.winners.isEmpty());
		assertFalse(WholeKitWinners.of(work).complete);
		assertTrue(WholeKitWinners.of(work).best(TrainingEconomics.Order.XP).isEmpty());
	}

	@Test
	public void sidebarWinnersMatchReference()
	{
		var lv = XpBenchmark.MAX;
		var q = XpBenchmark.quotes();
		for (boolean range : new boolean[] { false, true })
		{
			var owned = range ? Set.of(861) : Set.of(1387);
			var ref = EconomicSearch.search(
				range,
				lv,
				owned,
				q,
				5_000_000,
				false,
				PrayerBonuses.NONE,
				.9,
				range ? 882 : 0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				1_000_000,
				true,
				true,
				false,
				0
			);
			var got = WholeKitWinners.style(
				range,
				lv,
				owned,
				q,
				5_000_000,
				false,
				PrayerBonuses.NONE,
				.9,
				range ? 882 : 0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				true,
				false,
				0
			);
			assertTrue(ref.complete && got.complete && !got.empty);
			for (var order : TrainingEconomics.Order.values())
			{
				assertEquals(ref.best(order).orElseThrow().plan.xp, got.best(order).orElseThrow().plan.xp, 1e-6);
			}
			assertEquals(ref.longestPrayer().orElseThrow().prayerMinutes, got.longestPrayer().orElseThrow().prayerMinutes, 1e-9);
		}
		var none = WholeKitWinners.style(
			false,
			new GearCatalog.Levels(1, 1, 1, 1, 1, 1, Map.of()),
			Set.of(),
			Map.of(),
			0,
			false,
			PrayerBonuses.NONE,
			.9,
			0,
			null,
			false,
			1,
			0,
			false,
			false,
			0
		);
		assertTrue(none.complete && none.empty);
	}

	@Test
	public void interruptedWorkerStops()
	{
		Thread.currentThread().interrupt();
		try
		{
			run(XpBenchmark.MAX, Set.of(1387), XpBenchmark.quotes(), 10_000_000, Spell.FIRE_STRIKE, 12);
			fail("not cancelled");
		}
		catch (java.util.concurrent.CancellationException expected)
		{
		}
		finally
		{
			Thread.interrupted();
		}
	}
}
