package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;
import static com.keida.ctl.WinnerSearch.Goal;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

/** Every winner is compared with MeleeEconomicSearch, compression disabled. */
public class MeleeWinnerSearchTest
{

	private static MeleeWinnerSearch search(
		MeleeFixture f,
		Levels lv,
		TrainingMath.Skill skill,
		boolean shared,
		CrabOptimizer.Boost boost,
		long budget,
		TrainingUpkeep.Prices prices,
		double fixed,
		boolean auto,
		boolean wrench,
		long limit,
		int live
	)
	{
		return new MeleeWinnerSearch(f.owned, f.ids, f.quotes, lv, skill, shared, .9, boost, budget, budget > 0, prices, fixed, limit, live, auto, wrench);
	}

	private static Map<Goal, WholeKitWinners.MeleeKit> compare(
		MeleeFixture f,
		Levels lv,
		TrainingMath.Skill skill,
		boolean shared,
		CrabOptimizer.Boost boost,
		long budget,
		TrainingUpkeep.Prices prices,
		double fixed,
		boolean auto,
		boolean wrench
	)
	{
		var want = MeleeEconomicSearch.search(
			f.owned,
			f.ids,
			f.quotes,
			lv,
			skill,
			shared,
			.9,
			boost,
			budget,
			budget > 0,
			prices,
			fixed,
			3_000_000,
			false,
			auto,
			wrench
		);
		String label = f.ids + " " + budget + " " + skill + " " + boost + " " + lv.extra.get("dharok_hp");
		assertTrue(label, want.complete);
		var got = search(f, lv, skill, shared, boost, budget, prices, fixed, auto, wrench, WholeKitWinners.MELEE_LIMIT, WinnerSearch.DEFAULT_LIVE_KITS).run();
		assertTrue(got.limitReason + label, got.complete && got.verified);
		for (var goal : Goal.values())
		{
			var a = goal == Goal.PRAYER ? want.longestPrayer() : want.best(TrainingEconomics.Order.values()[goal.ordinal()]);
			var b = got.winner(goal);
			assertEquals(goal + label, a.isPresent(), b.isPresent());
			if (a.isEmpty())
			{
				continue;
			}
			var x = a.get();
			var y = b.get();
			double primary =
				goal == Goal.XP
					? x.plan.result.xp - y.plan.result.xp
					: goal == Goal.PRAYER
						? 0
						: goal == Goal.UPKEEP
							? y.upkeep - x.upkeep
							: TrainingEconomics.costPerMillion(y.plan.result.xp, y.upkeep) - TrainingEconomics.costPerMillion(x.plan.result.xp, x.upkeep);
			assertEquals(goal + label, 0, primary, 1e-5);
			// The reference orders raw doubles, so rounding noise may decide
			// its ties. Equal goals must never give this search less XP.
			assertTrue(goal + label, y.plan.result.xp >= x.plan.result.xp - 1e-5);
			if (y.plan.result.xp <= x.plan.result.xp + 1e-5)
			{
				assertTrue(goal + label, y.plan.cost <= x.plan.cost);
			}
			assertEquals(
				goal + label,
				y.plan.cost,
				y.plan.purchases
					.stream()
					.mapToLong(q -> q.price)
					.sum()
			);
			if (goal == Goal.PRAYER)
			{
				assertEquals(goal + label, x.prayerMinutes, y.prayerMinutes, 1e-9);
			}
			else if (goal == Goal.XP)
			{
				assertFalse(goal + label, Double.isFinite(x.upkeep) && !(y.upkeep <= x.upkeep + 1e-6 * Math.max(1, x.upkeep)));
			}
		}
		return got.winners;
	}

	private static Set<Integer> named(String prefix)
	{
		var out = new TreeSet<Integer>();
		for (var e : ITEMS.values())
		{
			if (e.name.toLowerCase(Locale.ROOT).startsWith(prefix) && e.slot != Slot.WEAPON)
			{
				out.add(e.id);
			}
		}
		return out;
	}

	private static boolean wears(WholeKitWinners.MeleeKit o, MeleeWinnerSearch.SetBonus set)
	{
		return set.pieces
			.keySet()
			.stream()
			.allMatch(s -> o.plan.result.gear.stream().anyMatch(g -> g.entry.slot == s && set.has(g.entry)));
	}

	private static MeleeFixture small(long seed, Set<Integer> must)
	{
		return new MeleeFixture(seed, .0015, .0025, must);
	}

	@Test
	public void randomBanksShopsAndEffectsMatchReference()
	{
		int[] weapons = { 4151, 12006, 28810, 26219, 22325, 34715, 34717, 21015, 4718, 4755, 28338, 6528, 6523, 23995, 22545, 10148, 24417, 4587, 20727 };
		int[] pieces = { 11665, 8839, 8840, 8842, 13072, 13073, 24419, 24420, 24421, 4716, 4720, 4722, 4753, 4757, 4759, 11128, 13202, 13342, 9759, 22981 };
		var fuzz = CrabOptimizer.Boost.values();
		int winners = 0;
		for (int i = 0; i < 95; i++)
		{
			var g = new Random(4400L + i);
			var must = new HashSet<Integer>();
			must.add(weapons[i % weapons.length]);
			for (int j = 0; j < 5; j++)
			{
				must.add(pieces[g.nextInt(pieces.length)]);
			}
			var lv = MeleeFixture.levels(
				i % 3 == 0 ? 70 : 99,
				i % 4 == 0 ? 75 : 99,
				Map.of("dharok_hp", 1 + g.nextInt(99), "ctl_soulreaper_stacks", g.nextInt(6))
			);
			winners += compare(
				small(9000L + i, must),
				lv,
				TrainingMath.Skill.values()[i % 3],
				i % 2 == 0,
				fuzz[g.nextInt(fuzz.length)],
				new long[] { 0, 50_000, 2_000_000, Long.MAX_VALUE }[g.nextInt(4)],
				MeleeFixture.prices(i % 9 == 0 ? 0 : 350),
				i % 5 == 0 ? 1234.5 : 0,
				i % 4 != 0,
				i % 6 == 0
			).size();
		}
		assertTrue(winners > 300);
	}

	@Test
	public void roundingNoiseNeverOutranksXp()
	{
		// Viggora's chainmace costs the same per hour in every style, but the
		// computed values differ in the last digits. Keep the faster style.
		var f = new MeleeFixture(3, 0, 0, Set.of(22545));
		var e = ITEMS.get(22545);
		double most = 0;
		for (var style : e.styles)
		{
			if (style.stance.share(TrainingMath.Skill.DEFENCE) > 0)
			{
				most = Math.max(
					most,
					CrabOptimizer.score(f.owned, style, MeleeFixture.levels(99, 99, Map.of()), TrainingMath.Skill.DEFENCE, .9, CrabOptimizer.Boost.NONE).xp
				);
			}
		}
		for (var goal : List.of(Goal.UPKEEP, Goal.GP_PER_XP))
		{
			assertEquals(
				most,
				search(
					f,
					MeleeFixture.levels(99, 99, Map.of()),
					TrainingMath.Skill.DEFENCE,
					true,
					CrabOptimizer.Boost.NONE,
					0,
					MeleeFixture.prices(350),
					0,
					true,
					false,
					10_000,
					1000
				)
					.run()
					.winner(goal)
					.orElseThrow()
					.plan.result.xp,
				1e-6
			);
		}
	}

	@Test
	public void everySetBonusWinsSomewhere()
	{
		var won = EnumSet.noneOf(MeleeWinnerSearch.SetBonus.class);
		for (int seed = 0; seed < 12; seed++)
		{
			for (var set : MeleeWinnerSearch.SetBonus.values())
			{
				if (set == MeleeWinnerSearch.SetBonus.NONE)
				{
					continue;
				}
				var must = new HashSet<Integer>();
				int weapon;
				switch (set)
				{
					case VOID:
						must.addAll(Set.of(11665, seed % 2 == 0 ? 8839 : 13072, 8840, 8842));
						weapon = 4151;
						break;
					case BLOOD_MOON:
						must.addAll(named("blood moon "));
						weapon = ITEMS.values()
							.stream()
							.filter(e -> e.name.equals("Dual macuahuitl"))
							.findFirst()
							.orElseThrow()
							.id;
						break;
					case DHAROK:
						must.addAll(Set.of(4716, 4720, 4722));
						weapon = 4718;
						break;
					case VERAC:
						must.addAll(Set.of(4753, 4757, 4759));
						weapon = 4755;
						break;
					default:
						must.addAll(named("obsidian "));
						weapon = 6528;
				}
				must.add(weapon);
				for (var w : compare(
					small(300L + seed, must),
					MeleeFixture.levels(99, 99, Map.of("dharok_hp", 1)),
					TrainingMath.Skill.STRENGTH,
					true,
					CrabOptimizer.Boost.PIETY,
					0,
					MeleeFixture.prices(350),
					0,
					true,
					false
				).values())
				{
					if (w.plan.result.gear.get(0).entry.id == weapon && wears(w, set))
					{
						won.add(set);
					}
				}
			}
		}
		assertEquals(EnumSet.complementOf(EnumSet.of(MeleeWinnerSearch.SetBonus.NONE)), won);
	}

	@Test
	public void scytheRunningCostRisesWithOffence()
	{
		// Cheapest charges come from hitting less, so more offence must not
		// prune less, and accidental full Void must not look cheaper.
		for (int seed = 0; seed < 30; seed++)
		{
			var must = new HashSet<>(Set.of(22325));
			var g = new Random(seed);
			for (int id : new int[] { 11665, 8839, 13072, 8840, 8842, 24419, 24420, 24421, 6585, 1718 })
			{
				if (g.nextInt(4) > 0)
				{
					must.add(id);
				}
			}
			compare(
				new MeleeFixture(700L + seed, .001, seed % 3 == 0 ? .002 : 0, must),
				MeleeFixture.levels(seed % 2 == 0 ? 99 : 60, seed % 5 == 0 ? 60 : 99, Map.of()),
				TrainingMath.Skill.values()[seed % 3],
				true,
				seed % 2 == 0 ? CrabOptimizer.Boost.NONE : CrabOptimizer.Boost.PIETY,
				seed % 3 == 0 ? 60_000 : 0,
				MeleeFixture.prices(350),
				0,
				true,
				false
			);
		}
	}

	@Test
	public void bulwarkTurnsDefenceIntoStrength()
	{
		int defensive = 0;
		for (int seed = 0; seed < 20; seed++)
		{
			var must = new HashSet<Integer>(Set.of(21015));
			var g = new Random(seed);
			for (var slot : List.of(Slot.HEAD, Slot.BODY, Slot.LEGS))
			{
				var row = new ArrayList<Integer>();
				for (var e : new TreeMap<>(ITEMS).values())
				{
					if (e.slot == slot)
					{
						row.add(e.id);
					}
				}
				for (int n = 0; n < 4; n++)
				{
					must.add(row.get(g.nextInt(row.size())));
				}
			}
			var f = new MeleeFixture(500L + seed, 0, .002, must);
			var lv = MeleeFixture.levels(99, 99, Map.of());
			var xp = compare(
				f,
				lv,
				TrainingMath.Skill.ATTACK,
				true,
				CrabOptimizer.Boost.PIETY,
				seed % 2 == 0 ? 0 : 60_000,
				MeleeFixture.prices(350),
				0,
				true,
				false
			)
				.get(Goal.XP)
				.plan.result.gear;
			// Would the best kit ignoring defence have been a different one?
			for (var slot : List.of(Slot.HEAD, Slot.BODY, Slot.LEGS))
			{
				for (var worn : xp)
				{
					if (worn.entry.slot == slot)
					{
						for (var other : f.owned)
						{
							if (other.entry.slot == slot && other.crush >= worn.crush && other.str > worn.str && other.defence < worn.defence)
							{
								defensive++;
							}
						}
					}
				}
			}
		}
		assertTrue(defensive > 0);
	}

	@Test
	public void fullCatalogUnlimitedBudgetCompletes()
	{
		// Today's reference stops at 30 times its production limit here.
		var f = new MeleeFixture(7, .03, 1, Set.of(4151));
		assertTrue(f.quotes.size() > 1300);
		for (var skill : List.of(TrainingMath.Skill.ATTACK, TrainingMath.Skill.STRENGTH, TrainingMath.Skill.DEFENCE))
		{
			for (long budget : new long[] { 10_000_000, Long.MAX_VALUE })
			{
				var r = search(
					f,
					MeleeFixture.levels(99, 99, Map.of()),
					skill,
					false,
					CrabOptimizer.Boost.PIETY,
					budget,
					MeleeFixture.prices(350),
					0,
					true,
					false,
					WholeKitWinners.MELEE_LIMIT,
					WinnerSearch.DEFAULT_LIVE_KITS
				).run();
				assertTrue(r.limitReason, r.complete);
				assertEquals(4, r.winners.size());
				// Independent XP optimizer, full accessory frontier per weapon.
				var xp = BudgetOptimizer.detailed(
					f.owned,
					f.ids,
					f.quotes,
					MeleeFixture.levels(99, 99, Map.of()),
					skill,
					false,
					.9,
					CrabOptimizer.Boost.PIETY,
					budget,
					true
				).frontier;
				assertEquals(
					xp
						.stream()
						.mapToDouble(p -> p.result.xp)
						.max()
						.orElseThrow(),
					r.winner(Goal.XP).orElseThrow().plan.result.xp,
					1e-6
				);
				assertTrue("work " + r.work, r.work < WholeKitWinners.MELEE_LIMIT / 3);
			}
		}
	}

	@Test
	public void prayerRestoreTradeOffStaysBoundedOnLargeShops()
	{
		// Prayer rings and the restore-boost ring compete for one slot. An
		// estimate that credits both cannot rule anything out.
		long most = 0;
		for (int seed = 8; seed < 14; seed++)
		{
			for (var boost : List.of(CrabOptimizer.Boost.MID, CrabOptimizer.Boost.SUPER_PIETY))
			{
				var f = new MeleeFixture(seed, .05, 1, Set.of(4151, 22325, 21015));
				var r = search(
					f,
					MeleeFixture.levels(99, 99, Map.of("dharok_hp", 1)),
					TrainingMath.Skill.ATTACK,
					true,
					boost,
					seed % 3 == 0 ? 5_000_000 : Long.MAX_VALUE,
					MeleeFixture.prices(350),
					0,
					true,
					false,
					WholeKitWinners.MELEE_LIMIT,
					WinnerSearch.DEFAULT_LIVE_KITS
				).run();
				assertTrue(seed + " " + boost + " " + r.limitReason, r.complete);
				most = Math.max(most, r.work);
			}
		}
		assertTrue("work " + most, most < WholeKitWinners.MELEE_LIMIT / 2);
		System.out.println("melee winners largest shop work " + most);
	}

	@Test
	public void limitsAndCancellationNeverPublishAWinner()
	{
		var f = new MeleeFixture(7, .03, .05, Set.of(4151));
		var lv = MeleeFixture.levels(99, 99, Map.of());
		var work = search(
			f,
			lv,
			TrainingMath.Skill.ATTACK,
			false,
			CrabOptimizer.Boost.PIETY,
			10_000_000,
			MeleeFixture.prices(350),
			0,
			true,
			false,
			200,
			1000
		).run();
		assertFalse(work.complete);
		assertTrue(work.verified);
		assertTrue(work.winners.isEmpty());
		assertEquals("work limit", work.limitReason);
		var memory = search(
			f,
			lv,
			TrainingMath.Skill.ATTACK,
			false,
			CrabOptimizer.Boost.PIETY,
			10_000_000,
			MeleeFixture.prices(350),
			0,
			true,
			false,
			3_000_000,
			1
		).run();
		assertFalse(memory.complete);
		assertTrue(memory.winners.isEmpty());
		Thread.currentThread().interrupt();
		try
		{
			search(
				f,
				lv,
				TrainingMath.Skill.ATTACK,
				false,
				CrabOptimizer.Boost.PIETY,
				10_000_000,
				MeleeFixture.prices(350),
				0,
				true,
				false,
				3_000_000,
				1000
			).run();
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

	@Test
	public void sidebarResultMatchesReference()
	{
		var f = small(41, Set.of(4151, 1718));
		var lv = MeleeFixture.levels(99, 99, Map.of());
		var p = MeleeFixture.prices(350);
		var want = MeleeEconomicSearch.search(
			f.owned,
			f.ids,
			f.quotes,
			lv,
			TrainingMath.Skill.ATTACK,
			true,
			.9,
			CrabOptimizer.Boost.PIETY,
			50_000,
			true,
			p,
			0,
			3_000_000,
			false,
			true,
			false
		);
		var got = WholeKitWinners.melee(
			f.owned,
			f.ids,
			f.quotes,
			lv,
			TrainingMath.Skill.ATTACK,
			true,
			.9,
			CrabOptimizer.Boost.PIETY,
			50_000,
			true,
			p,
			0,
			true,
			false
		);
		assertTrue(want.complete && got.complete && !got.empty);
		for (var order : TrainingEconomics.Order.values())
		{
			assertEquals(want.best(order).orElseThrow().plan.result.xp, got.best(order).orElseThrow().plan.result.xp, 1e-6);
		}
		assertTrue(
			WholeKitWinners.melee(
				List.of(),
				Set.of(),
				List.of(),
				lv,
				TrainingMath.Skill.ATTACK,
				true,
				.9,
				CrabOptimizer.Boost.NONE,
				0,
				false,
				p,
				0,
				true,
				false
			).empty
		);
	}
}
