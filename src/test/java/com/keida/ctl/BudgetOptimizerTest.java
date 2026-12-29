package com.keida.ctl;

import static com.keida.ctl.GearCatalog.ITEMS;
import static com.keida.ctl.TrainingMath.Skill.*;
import static com.keida.ctl.UpgradePlannerTest.*;
import static org.junit.Assert.*;

import com.keida.ctl.GearCatalog.Slot;
import java.util.*;
import org.junit.Test;

public class BudgetOptimizerTest
{

	private static List<BudgetOptimizer.Plan> run(List<CrabOptimizer.Gear> owned, List<UpgradePlanner.Quote> quotes, long budget)
	{
		var ids = new HashSet<Integer>();
		for (var g : owned)
		{
			ids.add(g.entry.id);
		}
		return BudgetOptimizerCalls.optimize(owned, ids, quotes, MAX, STRENGTH, false, 1, NONE, budget);
	}

	private static BudgetOptimizer.Plan last(List<BudgetOptimizer.Plan> p)
	{
		return p.get(p.size() - 1);
	}

	private static UpgradePlanner.Quote q(CrabOptimizer.Gear g, long price)
	{
		return new UpgradePlanner.Quote(g, price);
	}

	@Test
	public void combinesPurchasesAndKeepsCheaperTradeoffs()
	{
		var owned = List.of(SCIM);
		var ring = g(28307, 0, 12);
		var neck = g(29801, 25, 12);
		var quotes = List.of(q(ring, 3_000_000), q(neck, 4_000_000), q(AXE, 8_000_000));
		var plans = run(owned, quotes, 7_000_000);
		var best = last(plans);
		assertEquals(7_000_000, best.cost);
		assertEquals(2, best.purchases.size());
		assertEquals(0, plans.get(0).cost);
		assertEquals(best(owned).xp, plans.get(0).result.xp, 1e-8);
		assertTrue(best.result.xp > last(run(owned, quotes, 4_000_000)).result.xp);
		assertTrue(best.result.xp > last(run(owned, quotes, 3_000_000)).result.xp);
		for (int i = 1; i < plans.size(); i++)
		{
			assertTrue(plans.get(i).cost > plans.get(i - 1).cost);
			assertTrue(plans.get(i).result.xp > plans.get(i - 1).result.xp);
		}
	}

	@Test
	public void ownedAndUnlimitedAndOverflow()
	{
		var quotes = List.of(q(AXE, 3_000_000_000L), q(RANCOUR, 4_000_000_000L), q(CAPE, 0), q(g(28031, 200, 200), 1));
		assertEquals(0, last(run(List.of(SCIM), quotes, 0)).cost);
		var unlimited = last(run(List.of(SCIM), quotes, Long.MAX_VALUE));
		assertEquals(7_000_000_000L, unlimited.cost);
		assertEquals(2, unlimited.purchases.size());
		var extreme = last(run(List.of(SCIM), List.of(q(AXE, Long.MAX_VALUE - 1), q(RANCOUR, Long.MAX_VALUE - 1)), Long.MAX_VALUE));
		assertTrue(extreme.cost >= 0);
		assertEquals(1, extreme.purchases.size());
	}

	@Test
	public void correctStanceAndRequirementsAndTwoHanded()
	{
		var owned = List.of(SCIM);
		var weapon = g(13263, 100, 100);
		var defender = g(22322, 100, 100);
		var quotes = List.of(q(weapon, 1), q(defender, 1), q(WHIP, 1), q(g(11902, 500, 500), 1));
		var plans = run(owned, quotes, 2);
		for (var p : plans)
		{
			assertTrue(p.result.style.stance.share(STRENGTH) > 0);
			assertTrue(p.result.gear.stream().noneMatch(a -> a.entry.id == 4151 || a.entry.id == 11902));
			if (p.result.gear.get(0).entry.twoHanded)
			{
				assertTrue(p.result.gear.stream().noneMatch(a -> a.entry.slot == Slot.SHIELD));
			}
		}
	}

	private static void enumerate(
		List<List<BudgetOptimizer.Choice>> slots,
		int i,
		List<CrabOptimizer.Gear> kit,
		long spent,
		long budget,
		TreeMap<Long, Double> best
	)
	{
		if (i == slots.size())
		{
			var w = kit.get(0);
			for (var st : w.entry.styles)
			{
				if (st.stance == TrainingMath.Stance.AGGRESSIVE)
				{
					double rate = CrabOptimizerCalls.score(kit, st, MAX, STRENGTH, 1).xp;
					best.merge(spent, rate, Math::max);
				}
			}
			return;
		}
		if (i > 0)
		{
			enumerate(slots, i + 1, kit, spent, budget, best);
		}
		for (var c : slots.get(i))
		{
			if (c.price > budget - spent || (i > 0 && kit.get(0).entry.twoHanded && c.gear.entry.slot == Slot.SHIELD))
			{
				continue;
			}
			kit.add(c.gear);
			enumerate(slots, i + 1, kit, spent + c.price, budget, best);
			kit.remove(kit.size() - 1);
		}
	}

	@Test
	public void randomizedCostFrontierMatchesExhaustive()
	{
		Random random = new Random(20261223);
		int[] ids = { 4587, 28997, 28810, 29028, 24419, 29022, 24420, 29025, 24421, 29801, 19553, 22322 };
		for (int trial = 0; trial < 60; trial++)
		{
			var owned = new ArrayList<CrabOptimizer.Gear>();
			var quotes = new ArrayList<UpgradePlanner.Quote>();
			var by = new EnumMap<Slot, List<BudgetOptimizer.Choice>>(Slot.class);
			for (int id : ids)
			{
				var e = ITEMS.get(id);
				assertNotNull(e);
				var gear = new CrabOptimizer.Gear(e, random.nextInt(35) + 20, random.nextInt(35) + 20, random.nextInt(35) + 20, random.nextInt(35) + 10);
				long price = id == 4587 ? 0 : random.nextInt(7);
				if (price == 0)
				{
					owned.add(gear);
				}
				else
				{
					quotes.add(q(gear, price));
				}
				by.computeIfAbsent(e.slot, k -> new ArrayList<>()).add(new BudgetOptimizer.Choice(gear, price));
			}
			long budget = trial % 18;
			var expected = new TreeMap<Long, Double>();
			enumerate(new ArrayList<>(by.values()), 0, new ArrayList<>(), 0, budget, expected);
			var actual = run(owned, quotes, budget);
			var frontier = new TreeMap<Long, Double>();
			double peak = -1;
			for (var e : expected.entrySet())
			{
				if (e.getValue() > peak)
				{
					frontier.put(e.getKey(), e.getValue());
					peak = e.getValue();
				}
			}
			assertEquals(
				"trial " + trial,
				frontier.keySet(),
				new TreeSet<>(
					actual
						.stream()
						.map(p -> p.cost)
						.collect(java.util.stream.Collectors.toList())
				)
			);
			for (var p : actual)
			{
				assertEquals("trial " + trial, frontier.get(p.cost), p.result.xp, 1e-8);
				assertEquals(
					p.cost,
					p.purchases
						.stream()
						.mapToLong(q -> q.price)
						.sum()
				);
			}
		}
	}

	@Test(timeout = 20000)
	public void syntheticCatalogBudgetSearch()
	{
		var owned = List.of(SCIM);
		var quotes = new ArrayList<UpgradePlanner.Quote>();
		for (var e : ITEMS.values())
		{
			if (e.id != 4587 && MAX.permits(e))
			{
				quotes.add(q(new CrabOptimizer.Gear(e, e.id % 29, e.id % 31, e.id % 37, e.id % 11), 1000L * (1 + (e.id % 200))));
			}
		}
		long start = System.nanoTime();
		var plans = run(owned, quotes, 300_000);
		System.out.printf("Synthetic budget search %d quotes: %.2f ms, %d trade-offs%n", quotes.size(), (System.nanoTime() - start) / 1e6, plans.size());
		assertTrue(last(plans).cost <= 300_000);
	}

	@Test
	public void obsidianSetSurvivesCostDominance()
	{
		// Higher raw-stat alternatives must not discard a full set that
		// activates the TzHaar weapon bonus.
		var weapon = g(6523, 70, 70);
		var owned = List.of(weapon, g(26382, 0, 4), g(26384, 0, 4), g(26386, 0, 2));
		var quotes = List.of(q(g(21298, 0, 3), 1), q(g(21301, 0, 3), 1), q(g(21304, 0, 1), 1));
		var by = new EnumMap<Slot, List<BudgetOptimizer.Choice>>(Slot.class);
		for (var gear : owned)
		{
			by.computeIfAbsent(gear.entry.slot, k -> new ArrayList<>()).add(new BudgetOptimizer.Choice(gear, 0));
		}
		for (var quote : quotes)
		{
			by.computeIfAbsent(quote.gear.entry.slot, k -> new ArrayList<>()).add(new BudgetOptimizer.Choice(quote.gear, quote.price));
		}
		var expected = new TreeMap<Long, Double>();
		enumerate(new ArrayList<>(by.values()), 0, new ArrayList<>(), 0, 3, expected);
		var actual = run(owned, quotes, 3);
		assertEquals(expected.values().stream().mapToDouble(Double::doubleValue).max().orElseThrow(), last(actual).result.xp, 1e-8);
		assertEquals(3, last(actual).purchases.size());
	}

	@Test
	public void perWeaponResultsMatchSeparateBudgetSearches()
	{
		var owned = List.of(SCIM, CAPE, g(22322, 20, 8));
		var quotes = List.of(q(AXE, 10), q(g(22325, 110, 75), 80), q(RANCOUR, 20), q(g(28307, 0, 12), 5));
		for (long budget : new long[] { 0, 15, 30, 100, Long.MAX_VALUE })
		{
			var all = BudgetOptimizerCalls.byWeapon(owned, Set.of(4587, 6570, 22322), quotes, MAX, STRENGTH, false, 1, NONE, budget);
			for (var p : all)
			{
				int id = p.result.gear.get(0).entry.id;
				var onlyOwned = owned
					.stream()
					.filter(g -> g.entry.slot != Slot.WEAPON || g.entry.id == id)
					.collect(java.util.stream.Collectors.toList());
				var onlyQuotes = quotes
					.stream()
					.filter(q -> q.gear.entry.slot != Slot.WEAPON || q.gear.entry.id == id)
					.collect(java.util.stream.Collectors.toList());
				var expected = last(run(onlyOwned, onlyQuotes, budget));
				assertEquals(expected.result.xp, p.result.xp, 1e-9);
				assertEquals(expected.cost, p.cost);
			}
		}
	}

	@Test
	public void soulreaperCanUpgradeBloodMoonArmourWhenBudgetAllows()
	{
		var moon = List.of(g(29028, 0, 4), g(29022, 0, 4), g(29025, 0, 2));
		var owned = new ArrayList<CrabOptimizer.Gear>(moon);
		owned.add(SCIM);
		var soul = new CrabOptimizer.Gear(ITEMS.get(28338), 28, 134, 66, 125);
		var helm = new CrabOptimizer.Gear(ITEMS.get(30750), 0, 10, 0, 6);
		var body = new CrabOptimizer.Gear(ITEMS.get(30753), 0, 16, 0, 4);
		var legs = new CrabOptimizer.Gear(ITEMS.get(30756), 0, 12, 0, 2);
		// Actual pinned item bonuses; intentionally synthetic armour prices for deterministic budget QA.
		var quotes = List.of(q(soul, 297_681_146), q(helm, 10_000_000), q(body, 10_000_000), q(legs, 10_000_000));
		var ids = Set.of(4587, 29028, 29022, 29025);
		var tight = BudgetOptimizerCalls.byWeapon(owned, ids, quotes, MAX, STRENGTH, false, 1, NONE, 300_000_000)
			.stream()
			.filter(p -> p.result.gear.get(0).entry.id == 28338)
			.findFirst()
			.orElseThrow();
		var ample = BudgetOptimizerCalls.byWeapon(owned, ids, quotes, MAX, STRENGTH, false, 1, NONE, 400_000_000)
			.stream()
			.filter(p -> p.result.gear.get(0).entry.id == 28338)
			.findFirst()
			.orElseThrow();
		assertEquals(297_681_146, tight.cost);
		assertTrue(tight.result.gear.stream().anyMatch(g -> g.entry.id == 29028));
		assertTrue(ample.result.gear.stream().anyMatch(g -> g.entry.id == 30750));
		assertTrue(ample.result.xp > tight.result.xp);
		assertTrue(ample.cost <= 400_000_000);
		System.out.printf("Soulreaper armour test: %.2f vs %.2f XP/hr (synthetic prices)%n", tight.result.xp, ample.result.xp);
	}

	@Test
	public void combinedSearchMatchesBothIndependentViews()
	{
		var owned = List.of(SCIM, CAPE, g(22322, 20, 8));
		var quotes = List.of(q(AXE, 10), q(g(22325, 110, 75), 80), q(RANCOUR, 20), q(g(28307, 0, 12), 5));
		var ids = Set.of(4587, 6570, 22322);
		for (long budget : new long[] { 0, 15, 30, 100, Long.MAX_VALUE })
		{
			var both = BudgetOptimizerCalls.detailed(owned, ids, quotes, MAX, STRENGTH, false, 1, NONE, budget);
			var single = BudgetOptimizerCalls.optimize(owned, ids, quotes, MAX, STRENGTH, false, 1, NONE, budget);
			var weapons = BudgetOptimizerCalls.byWeapon(owned, ids, quotes, MAX, STRENGTH, false, 1, NONE, budget);
			assertEquals(single.size(), both.frontier.size());
			assertEquals(weapons.size(), both.weapons.size());
			for (int j = 0; j < single.size(); j++)
			{
				assertEquals(single.get(j).cost, both.frontier.get(j).cost);
				assertEquals(single.get(j).result.xp, both.frontier.get(j).result.xp, 0);
			}
			for (int j = 0; j < weapons.size(); j++)
			{
				assertEquals(weapons.get(j).cost, both.weapons.get(j).cost);
				assertEquals(weapons.get(j).result.xp, both.weapons.get(j).result.xp, 0);
			}
		}
	}

	@Test
	public void ownedOathplateDoesNotConsumeAxePurchaseBudget()
	{
		var owned = List.of(
			SCIM,
			g(29028, 0, 4),
			g(29022, 0, 4),
			g(29025, 0, 2),
			new CrabOptimizer.Gear(ITEMS.get(30750), 0, 10, 0, 6),
			new CrabOptimizer.Gear(ITEMS.get(30753), 0, 16, 0, 4),
			new CrabOptimizer.Gear(ITEMS.get(30756), 0, 12, 0, 2)
		);
		var axe = new CrabOptimizer.Gear(ITEMS.get(28338), 28, 134, 66, 125);
		var plan = last(run(owned, List.of(q(axe, 297_681_146)), 300_000_000));
		assertEquals(297_681_146, plan.cost);
		assertEquals(1, plan.purchases.size());
		assertEquals(28338, plan.result.gear.get(0).entry.id);
		assertTrue(plan.result.gear.stream().anyMatch(g -> g.entry.id == 30750));
	}

	@Test
	public void futureAccessoriesUseCurrentStatsAndComponentAcquisition()
	{
		var lv = new GearCatalog.Levels(79, 89, 79, 99, 99, 89);
		var owned = List.of(SCIM);
		var quotes = List.of(q(g(29801, 25, 12), 90_000_000), q(g(22981, 16, 14), 8_000_000));
		var strict = BudgetOptimizerCalls.detailed(owned, Set.of(SCIM.entry.id), quotes, lv, STRENGTH, false, 1, NONE, Long.MAX_VALUE).frontier;
		assertEquals(0, last(strict).cost);
		var future = last(BudgetOptimizer.detailed(owned, Set.of(SCIM.entry.id), quotes, lv, STRENGTH, false, 1, NONE, Long.MAX_VALUE, true).frontier);
		assertEquals(98_000_000, future.cost);
		assertTrue(future.result.gear.stream().anyMatch(g -> g.entry.id == 29801));
		assertTrue(future.result.gear.stream().anyMatch(g -> g.entry.id == 22981));
		assertEquals(CrabOptimizer.score(future.result.gear, future.result.style, lv, STRENGTH, 1, NONE).xp, future.result.xp, 1e-8);
		assertEquals(22983, GearCatalog.purchaseId(ITEMS.get(22981)));
		assertTrue(GearExplanation.requiredQuests(ITEMS.get(22981)).contains(net.runelite.api.Quest.DRAGON_SLAYER_II));
		assertEquals(80, ITEMS.get(34719).d);
	}

	@Test
	public void verifiedZeroGpAssemblyIsNotOwnedOrUnknown()
	{
		var boots = g(31091, 100, 100);
		var owned = List.of(SCIM);
		var ids = Set.of(SCIM.entry.id);
		var assembly = new UpgradePlanner.Quote(boots, 0, true);
		var missing = new UpgradePlanner.Quote(boots, 0);
		var p = last(run(owned, List.of(assembly), 1));
		assertEquals(0, p.cost);
		assertEquals(1, p.purchases.size());
		assertTrue(p.purchases.get(0).assembly);
		assertTrue(p.result.xp > best(owned).xp);
		assertTrue(last(run(owned, List.of(missing), 1)).purchases.isEmpty());
		assertTrue(last(run(owned, List.of(assembly), 0)).purchases.isEmpty());
		var swap = SlotAlternativesCalls.compare(best(owned), Slot.FEET, owned, ids, List.of(assembly), MAX, STRENGTH, false, 1, NONE, 1).get(0);
		assertTrue(TrainingComparison.swapPurchases(swap, List.of()).get(0).assembly);
	}

	@Test
	public void reviewedSingleHitWeaponsKeepExactBudgetFrontier()
	{
		var random = new Random(314627);
		int[] ids = { 6773, 6779, 13141, 13144, 34027, 4587, 25171, 28945, 22322 };
		for (int trial = 0; trial < 20; trial++)
		{
			var owned = new ArrayList<CrabOptimizer.Gear>();
			var quotes = new ArrayList<UpgradePlanner.Quote>();
			var by = new EnumMap<Slot, List<BudgetOptimizer.Choice>>(Slot.class);
			for (int id : ids)
			{
				var e = ITEMS.get(id);
				var g = new CrabOptimizer.Gear(e, random.nextInt(100), random.nextInt(100), random.nextInt(100), random.nextInt(100));
				long price = id == 4587 ? 0 : random.nextInt(8);
				if (price == 0)
				{
					owned.add(g);
				}
				else
				{
					quotes.add(q(g, price));
				}
				by.computeIfAbsent(e.slot, k -> new ArrayList<>()).add(new BudgetOptimizer.Choice(g, price));
			}
			long budget = trial % 12;
			var expected = new TreeMap<Long, Double>();
			enumerate(new ArrayList<>(by.values()), 0, new ArrayList<>(), 0, budget, expected);
			var frontier = new TreeMap<Long, Double>();
			double peak = -1;
			for (var e : expected.entrySet())
			{
				if (e.getValue() > peak)
				{
					frontier.put(e.getKey(), e.getValue());
					peak = e.getValue();
				}
			}
			var actual = run(owned, quotes, budget);
			assertEquals(
				frontier.keySet(),
				new TreeSet<>(
					actual
						.stream()
						.map(p -> p.cost)
						.collect(java.util.stream.Collectors.toList())
				)
			);
			for (var p : actual)
			{
				assertEquals(frontier.get(p.cost), p.result.xp, 1e-8);
			}
		}
	}
}
