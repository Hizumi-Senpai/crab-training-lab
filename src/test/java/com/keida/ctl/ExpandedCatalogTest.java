package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;
import static com.keida.ctl.TrainingMath.Skill.*;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class ExpandedCatalogTest
{

	private static final Levels MAX = new Levels(99, 99, 99, 99, 99, 99);

	static Entry get(int id)
	{
		return Objects.requireNonNull(ITEMS.get(id));
	}

	static CrabOptimizer.Gear g(int id, int attack, int strength)
	{
		return new CrabOptimizer.Gear(get(id), attack, attack, attack, strength);
	}

	@Test
	public void requirementsAndLegalStyles()
	{
		assertTrue(ITEMS.size() > 350);
		assertEquals(5100, DISCOVERED.size());
		assertTrue(DISCOVERED.contains(34715));
		assertTrue(ITEMS.containsKey(34715));
		assertEquals(85, get(34715).a);
		assertEquals(34717, purchaseId(get(34715)));
		assertEquals(80, get(22325).a);
		assertEquals(90, get(22325).s);
		assertTrue(ITEMS.containsKey(22486));
		assertEquals(80, get(22324).a);
		assertEquals(80, get(24417).a);
		assertEquals(65, get(28810).a);
		assertEquals(90, get(29801).h);
		assertEquals(0, get(13576).a);
		assertEquals(60, get(13576).s);
		assertEquals(75, get(27690).a);
		assertEquals(0, get(27690).s);
		assertEquals(0, get(27690).m);
		assertFalse(new Levels(79, 99, 99, 99, 99, 99).permits(get(24417)));
		assertTrue(new Levels(1, 60, 1, 1, 1, 10).permits(get(13576)));
		assertTrue(
			get(13263)
				.styles.stream()
				.allMatch(s -> s.stance == TrainingMath.Stance.AGGRESSIVE)
		);
		assertFalse(CrabOptimizerCalls.best(List.of(g(13263, 100, 85)), MAX, ATTACK, true, 1).isPresent());
		assertFalse(ITEMS.containsKey(23997));
		assertFalse(ITEMS.containsKey(22441));
		assertTrue(
			ITEMS.values()
				.stream()
				.filter(e -> e.slot == Slot.WEAPON)
				.allMatch(e -> e.ticks > 0 && !e.styles.isEmpty())
		);
	}

	@Test
	public void independentDoubleHit()
	{
		var w = g(29084, 70, 64);
		var s = w.entry.styles.get(1);
		var r = CrabOptimizerCalls.score(List.of(w), s, MAX, STRENGTH, 1);
		double expect = r.accuracy * (meanHit(r.maxHit / 2) + meanHit(r.maxHit - r.maxHit / 2));
		assertEquals(expect / (r.ticks * .6), r.dps, 1e-12);
	}

	@Test
	public void frontierMatchesExhaustiveOnRandomTradeoffs()
	{
		Random random = new Random(20261223L);
		for (int trial = 0; trial < 80; trial++)
		{
			var w = g(trial % 2 == 0 ? 28997 : 28810, 100, 80);
			List<CrabOptimizer.Gear> pool = new ArrayList<>(List.of(w));
			List<List<CrabOptimizer.Gear>> slots = new ArrayList<>();
			// Resolve set IDs from stable slot metadata rather than assuming IDs.
			Slot[] ss = { Slot.HEAD, Slot.BODY, Slot.LEGS, Slot.CAPE };
			for (int i = 0; i < ss.length; i++)
			{
				var entries = new ArrayList<Entry>();
				for (var e : ITEMS.values())
				{
					if (
						e.slot == ss[i] &&
						(e.moon ||
							e.name.startsWith("Inquisitor") ||
							e.name.startsWith("Torva") ||
							e.name.startsWith("Oathplate") ||
							e.name.equals("Fire cape") ||
							e.name.equals("Infernal cape") ||
							e.name.equals("Mythical cape"))
					)
					{
						entries.add(e);
					}
				}
				var opts = new ArrayList<CrabOptimizer.Gear>();
				for (var e : entries)
				{
					var item = new CrabOptimizer.Gear(e, random.nextInt(35) - 5, random.nextInt(35) - 5, random.nextInt(35) - 5, random.nextInt(15) - 2);
					opts.add(item);
					pool.add(item);
				}
				slots.add(opts);
			}
			double brute = 0;
			for (var style : w.entry.styles)
			{
				if (style.stance == TrainingMath.Stance.AGGRESSIVE)
				{
					brute = Math.max(brute, enumerate(slots, 0, new ArrayList<>(List.of(w)), style));
				}
			}
			assertEquals(brute, CrabOptimizerCalls.best(pool, MAX, STRENGTH, false, 1).orElseThrow().xp, 1e-8);
		}
	}

	static double enumerate(List<List<CrabOptimizer.Gear>> slots, int i, List<CrabOptimizer.Gear> kit, Style style)
	{
		if (i == slots.size())
		{
			return CrabOptimizerCalls.score(kit, style, MAX, STRENGTH, 1).xp;
		}
		double best = enumerate(slots, i + 1, kit, style);
		for (var g : slots.get(i))
		{
			kit.add(g);
			best = Math.max(best, enumerate(slots, i + 1, kit, style));
			kit.remove(kit.size() - 1);
		}
		return best;
	}

	@Test(timeout = 10000)
	public void fullCatalogSyntheticSearch()
	{
		var pool = new ArrayList<CrabOptimizer.Gear>();
		for (var e : ITEMS.values())
		{
			pool.add(new CrabOptimizer.Gear(e, e.id % 31, e.id % 37, e.id % 29, e.id % 13));
		}
		long start = System.nanoTime();
		var ranked = CrabOptimizerCalls.rank(pool, MAX, STRENGTH, false, 1);
		System.out.printf(
			"Catalog: %d IDs, %d weapon IDs, %d ranked Strength families, synthetic search %.2f ms%n",
			ITEMS.size(),
			ITEMS.values()
				.stream()
				.filter(e -> e.slot == Slot.WEAPON)
				.count(),
			ranked.size(),
			(System.nanoTime() - start) / 1e6
		);
		assertTrue(ranked.size() > 50);
	}

	@Test
	public void aliasesPreserveEligibilityAndActualItemId()
	{
		var base = get(4151);
		var alias = get(26482);
		assertEquals(26482, alias.id);
		assertEquals(4151, equivalentId(26482));
		assertEquals(base.name, alias.name);
		assertEquals(base.styles, alias.styles);
		assertEquals(base.a, alias.a);
		assertFalse(new Levels(69, 99, 99, 99, 99, 99).permits(alias));
		assertFalse(ALIASES.containsKey(24143)); // locked dragon defender
		assertTrue(ITEMS.containsKey(22486)); // weaker, usable uncharged scythe
		assertFalse(chargedScythe(get(22486)));
		assertFalse(CrabOptimizerCalls.best(List.of(g(26482, 82, 82)), MAX, STRENGTH, false, 1).isPresent());
		assertEquals(
			26482,
			CrabOptimizerCalls.best(List.of(g(26482, 82, 82)), MAX, ATTACK, false, 1)
				.orElseThrow()
				.gear.get(0)
				.entry.id
		);
		assertEquals(
			28031,
			UpgradePlanner.worn(List.of(g(28031, 67, 66)), Set.of(28031), MAX, STRENGTH, false, 1, CrabOptimizer.Boost.NONE)
				.orElseThrow()
				.gear.get(0)
				.entry.id
		);
	}

	@Test
	public void importedAdditionalSkillsFailClosed()
	{
		var weapon = get(11902); // leaf-bladed sword
		assertEquals(Map.of("slayer", 55), weapon.extra);
		assertFalse(MAX.permits(weapon));
		assertFalse(new Levels(99, 99, 99, 99, 99, 99, Map.of("slayer", 54)).permits(weapon));
		assertTrue(new Levels(99, 99, 99, 99, 99, 99, Map.of("slayer", 55)).permits(weapon));
		var mace = get(11061);
		assertFalse(new Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 24)).permits(mace));
		assertTrue(new Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 25)).permits(mace));
		assertFalse(ITEMS.containsKey(23862)); // temporary Gauntlet gear
	}

	@Test
	public void endgameWeaponPurchaseAndLevelGates()
	{
		assertEquals(22486, purchaseId(get(22325)));
		assertEquals(25738, purchaseId(get(25736)));
		assertEquals(25741, purchaseId(get(25739)));
		assertEquals(26219, purchaseId(get(26219)));
		assertEquals(28338, equivalentId(33335));
		assertTrue(new Levels(80, 80, 99, 99, 99, 99).permits(get(28338)));
		assertFalse(new Levels(79, 99, 99, 99, 99, 99).permits(get(28338)));
		assertFalse(new Levels(81, 99, 99, 99, 99, 99).permits(get(26219)));
		assertFalse(new Levels(99, 89, 99, 99, 99, 99).permits(get(22325)));
	}

	@Test
	public void obligatorModesMatchIndependentCrabDistribution()
	{
		var charged = g(34715, 120, 40);
		var uncharged = g(34717, 120, 40);
		var thrust = CrabOptimizerCalls.score(List.of(charged), charged.entry.styles.get(1), MAX, STRENGTH, 1);
		var smash = CrabOptimizerCalls.score(List.of(charged), charged.entry.styles.get(2), MAX, STRENGTH, 1);
		var plain = CrabOptimizerCalls.score(List.of(uncharged), uncharged.entry.styles.get(1), MAX, STRENGTH, 1);
		assertEquals(5, thrust.ticks, 1e-8);
		assertEquals(3, smash.ticks, 1e-8);
		assertEquals(5, plain.ticks, 1e-8);
		assertEquals((plain.maxHit * 14) / 10, thrust.maxHit);
		assertEquals(plain.maxHit, smash.maxHit);
		double sum = 0;
		for (int a = 0; a <= thrust.maxHit; a++)
		{
			for (int b = 0; b <= thrust.maxHit; b++)
			{
				sum += Math.max(1, Math.max(a, b));
			}
		}
		double expected = sum / Math.pow(thrust.maxHit + 1, 2);
		assertEquals((expected * thrust.accuracy) / 3, thrust.dps, 1e-10);
		assertEquals((plain.dps * 5) / 3, smash.dps, 1e-10);
		assertNotEquals(equivalentId(34715), equivalentId(34717));
		assertTrue(CrabOptimizerCalls.best(List.of(charged), new Levels(84, 99, 99, 99, 99, 99), STRENGTH, false, 1).isEmpty());
		var prices = new TrainingUpkeep.Prices(0, 0, 0, 0, 0, 0, 900, 100, 200);
		assertEquals(630 * 1200, TrainingUpkeepCalls.obligator(prices, 5, 1), 1e-8);
		assertEquals(18900, TrainingUpkeepCalls.obligatorStarter(900, 100, 200));
	}

	@Test
	public void meleeVoidSetSurvivesDominance()
	{
		var lv = new Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 99));
		var w = g(4587, 67, 66);
		var voidSet = List.of(g(11665, 0, 0), g(8839, 0, 0), g(8840, 0, 0), g(8842, 0, 0));
		var pool = new ArrayList<CrabOptimizer.Gear>();
		pool.add(w);
		pool.addAll(voidSet);
		pool.addAll(List.of(g(10828, 1, 1), g(11832, 1, 1), g(11834, 1, 1), g(7462, 1, 1)));
		var result = CrabOptimizerCalls.rank(pool, lv, STRENGTH, false, 1).get(0);
		assertEquals(
			4,
			result.gear
				.stream()
				.filter(q -> voidPiece(q.entry) > 0)
				.count()
		);
		var budget = BudgetOptimizerCalls.detailed(pool, Set.of(), List.of(), lv, STRENGTH, false, 1, CrabOptimizer.Boost.NONE, 0).frontier.get(0);
		assertEquals(result.xp, budget.result.xp, 1e-8);
		assertFalse(MAX.permits(get(11665)));
	}

	@Test
	public void dharokHealthAndCompleteSetAreSeparateFromNormalDamage()
	{
		var axe = g(4718, 103, 105);
		var set = List.of(axe, g(4716, 0, 0), g(4720, 0, 0), g(4722, 0, 0));
		var style = axe.entry.styles.get(1);
		var full = CrabOptimizerCalls.score(set, style, MAX, STRENGTH, 1);
		var low = withDharokHp(MAX, 1);
		var boosted = CrabOptimizerCalls.score(set, style, low, STRENGTH, 1);
		assertEquals((int) ((full.maxHit * 19702L) / 10000), boosted.maxHit);
		double sum = 0;
		for (int hit = 0; hit <= full.maxHit; hit++)
		{
			sum += Math.max(1, (hit * 19702) / 10000);
		}
		assertEquals(((sum / (full.maxHit + 1)) * boosted.accuracy) / (7 * .6), boosted.dps, 1e-10);
		assertEquals(
			CrabOptimizerCalls.score(List.of(axe), style, MAX, STRENGTH, 1).xp,
			CrabOptimizerCalls.score(List.of(axe), style, low, STRENGTH, 1).xp,
			1e-8
		);
		var candidates = new ArrayList<>(set);
		candidates.addAll(List.of(g(10828, 1, 1), g(11832, 1, 1), g(11834, 1, 1)));
		var best = CrabOptimizerCalls.best(candidates, low, STRENGTH, false, 1).orElseThrow();
		assertEquals(
			4,
			best.gear
				.stream()
				.filter(q -> dharok(q.entry))
				.count()
		);
		var budget = BudgetOptimizerCalls.detailed(candidates, Set.of(), List.of(), low, STRENGTH, false, 1, CrabOptimizer.Boost.NONE, 0).frontier.get(0);
		assertEquals(best.xp, budget.result.xp, 1e-8);
		assertEquals(22000, TrainingUpkeep.barrows(set, 1), 0);
		assertFalse(ITEMS.containsKey(4890));
		assertTrue(ITEMS.containsKey(4889));
		assertEquals(99, dharokHp(MAX));
		assertEquals(1, dharokHp(low));
		assertEquals(70, get(4718).a);
		assertEquals(70, get(4718).s);
	}

	private static double meanHit(int max)
	{
		return com.bestdps.calc.RollMath.expectedHit(1, 0, max, 1);
	}
}
