package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleAcquisitionCalls.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class EconomicScalingTest
{

	static Set<Integer> ordinaryBank(boolean range)
	{
		var ids = new HashSet<Integer>();
		for (var i : ITEMS.values())
		{
			if (i.eligible(XpBenchmark.MAX, range) && legacyOrdinary(i))
			{
				ids.add(i.gear.getId());
			}
		}
		if (range)
		{
			ids.addAll(Set.of(861, 10499, 22109, 12926));
		}
		else
		{
			ids.addAll(Set.of(1381, 1387, 11905, 20714));
		}
		return Set.copyOf(ids);
	}

	// Freeze the pre-expansion benchmark pool. Catalog reviews can add
	// compression candidates without changing the workload being compared.
	private static boolean legacyOrdinary(Item i)
	{
		return (
			i.gear.getSlot() != GearSlot.WEAPON &&
			i.gear.getSlot() != GearSlot.AMMO &&
			i.gear.getSlot() != GearSlot.CAPE &&
			i.gear.getSlot() != GearSlot.SHIELD &&
			(EconomicCompression.ordinary(i.gear.getName()) ||
				Set.of(
					4089,
					4091,
					4093,
					4095,
					4097,
					4099,
					4101,
					4103,
					4105,
					4107,
					4109,
					4111,
					4113,
					4115,
					4117,
					23047,
					23050,
					23053,
					23056,
					23059,
					26531,
					26533,
					26535,
					26537,
					26539,
					6916,
					6918,
					6924,
					12419,
					12420,
					12421,
					12457,
					12458,
					12459,
					11826,
					11828,
					11830,
					21018,
					21021,
					21024,
					24664,
					24666,
					24668,
					24288,
					24291,
					24294,
					27226,
					27229,
					27232,
					27235,
					27238,
					27241
				).contains(i.gear.getId()))
		);
	}

	@Test
	public void largeOrdinaryBankCompletesUnderExistingLimit()
	{
		for (boolean range : new boolean[] { true, false })
		{
			var owned = ordinaryBank(range);
			var result = EconomicSearch.search(
				range,
				XpBenchmark.MAX,
				owned,
				XpBenchmark.quotes(),
				0,
				false,
				PrayerBonuses.NONE,
				.9,
				range ? 882 : 0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				EconomicSearch.DEFAULT_LIMIT,
				true,
				true,
				false
			);
			var brute = EconomicSearch.search(
				range,
				XpBenchmark.MAX,
				owned,
				XpBenchmark.quotes(),
				0,
				false,
				PrayerBonuses.NONE,
				.9,
				range ? 882 : 0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				EconomicSearch.DEFAULT_LIMIT,
				false,
				true,
				false
			);
			System.out.println(
				"large " +
					range +
					" bank " +
					owned.size() +
					" optimized " +
					result.visited +
					" / " +
					result.scored +
					" complete=" +
					result.complete +
					" brute " +
					brute.visited +
					" complete=" +
					brute.complete
			);
			assertTrue(result.complete);
			assertTrue(result.best(TrainingEconomics.Order.XP).isPresent());
			assertTrue(!brute.complete || result.visited < brute.visited);
			var normal = search(
				range,
				XpBenchmark.MAX,
				owned,
				XpBenchmark.quotes(),
				0,
				false,
				PrayerBonuses.NONE,
				.9,
				range ? 882 : 0,
				range ? null : Spell.FIRE_STRIKE
			);
			assertEquals(normal.get(0).xp, result.best(TrainingEconomics.Order.XP).orElseThrow().plan.xp, 1e-8);
		}
	}

	@Test
	public void pricedTradeoffsAndSpecialEffectsAgreeWithExhaustiveSearch()
	{
		var rng = new Random(4128);
		for (boolean range : new boolean[] { true, false })
		{
			for (int n = 0; n < 8; n++)
			{
				var lv = n % 2 == 0 ? XpBenchmark.MAX : new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 99, CraftingLedger.ACTIVE, 1));
				var owned = range ? Set.of(861, 10499, 13072, 13073, 13202) : Set.of(1381, 20714, 13202, 21018);
				var quotes = new HashMap<Integer, Long>();
				for (int id : SUPPLIES)
				{
					quotes.put(id, 100L);
				}
				quotes.put(882, 100L);
				int[] choices = range
					? new int[] { 2503, 2497, 2491, 1731, 1718, 19547, 6733, 11771, 2577, 22954 }
					: new int[] { 1731, 1718, 12002, 19544, 2579, 6920, 22954, 6731, 11770, 28313 };
				for (int id : choices)
				{
					quotes.put(id, 100L + rng.nextInt(1000));
				}
				long budget = 800 + rng.nextInt(1800);
				var a = EconomicSearch.search(
					range,
					lv,
					owned,
					quotes,
					budget,
					false,
					PrayerBonuses.NONE,
					.9,
					range ? 882 : 0,
					range ? null : Spell.FIRE_STRIKE,
					false,
					99,
					12,
					100000,
					true,
					true,
					false
				);
				var b = EconomicSearch.search(
					range,
					lv,
					owned,
					quotes,
					budget,
					false,
					PrayerBonuses.NONE,
					.9,
					range ? 882 : 0,
					range ? null : Spell.FIRE_STRIKE,
					false,
					99,
					12,
					100000,
					false,
					true,
					false
				);
				assertTrue(a.complete);
				assertTrue(b.complete);
				for (var order : TrainingEconomics.Order.values())
				{
					var x = a.best(order).orElseThrow();
					var y = b.best(order).orElseThrow();
					assertEquals(y.plan.xp, x.plan.xp, 1e-8);
					if (order != TrainingEconomics.Order.XP)
					{
						assertEquals(y.upkeep, x.upkeep, 1e-7);
					}
				}
				assertEquals(b.longestPrayer().orElseThrow().prayerMinutes, a.longestPrayer().orElseThrow().prayerMinutes, 1e-8);
				// Each exhaustive frontier point has a no-worse optimized point.
				for (var y : b.options)
				{
					assertTrue(
						a.options
							.stream()
							.anyMatch(
								x ->
									x.plan.xp + 1e-8 >= y.plan.xp &&
									x.plan.cost <= y.plan.cost &&
									(Double.isNaN(y.upkeep) ? Double.isNaN(x.upkeep) : x.upkeep <= y.upkeep + 1e-7) &&
									x.prayerMinutes + 1e-8 >= y.prayerMinutes
							)
					);
				}
			}
		}
	}

	@Test
	public void meleePricedAndPrayerTradeoffsAgreeWithOracle()
	{
		var lv = XpBenchmark.MAX;
		var rng = new Random(112);
		for (int n = 0; n < 12; n++)
		{
			var owned = new ArrayList<CrabOptimizer.Gear>();
			var quotes = new ArrayList<UpgradePlanner.Quote>();
			var ids = new HashSet<Integer>();
			for (int id : new int[] { 4151, 12006, 1718, 6585, 1731, 1127, 2615, 1079, 2617, 7462, 7461, 13202, 11773, 6737, 11840 })
			{
				var e = GearCatalog.ITEMS.get(id);
				if (e == null || !lv.permits(e))
				{
					continue;
				}
				var g = new CrabOptimizer.Gear(
					e,
					rng.nextInt(25),
					id == 4151 ? 82 : id == 12006 ? 90 : rng.nextInt(25),
					rng.nextInt(25),
					id == 4151 ? 82 : id == 12006 ? 86 : rng.nextInt(15),
					30,
					30,
					30,
					30,
					rng.nextInt(9)
				);
				if (id == 4151 || id == 1718 || rng.nextBoolean())
				{
					owned.add(g);
					ids.add(id);
				}
				else
				{
					quotes.add(new UpgradePlanner.Quote(g, 100 + rng.nextInt(1000)));
				}
			}
			long budget = 1000 + rng.nextInt(2000);
			var prices = new TrainingUpkeep.Prices(0, 0, 8000, 0, 0, 1000000);
			var a = MeleeEconomicSearch.search(
				owned,
				ids,
				quotes,
				lv,
				TrainingMath.Skill.ATTACK,
				false,
				.9,
				CrabOptimizer.Boost.PIETY,
				budget,
				false,
				prices,
				0,
				100000,
				true,
				true,
				false
			);
			var b = MeleeEconomicSearch.search(
				owned,
				ids,
				quotes,
				lv,
				TrainingMath.Skill.ATTACK,
				false,
				.9,
				CrabOptimizer.Boost.PIETY,
				budget,
				false,
				prices,
				0,
				100000,
				false,
				true,
				false
			);
			assertTrue(a.complete);
			assertTrue(b.complete);
			for (var y : b.options)
			{
				assertTrue(
					a.options
						.stream()
						.anyMatch(
							x ->
								x.plan.result.xp + 1e-8 >= y.plan.result.xp &&
								x.plan.cost <= y.plan.cost &&
								x.upkeep <= y.upkeep + 1e-7 &&
								x.prayerMinutes + 1e-8 >= y.prayerMinutes
						)
				);
			}
		}
	}

	@Test
	public void prefixDoesNotMergeDifferentEffectsOrDiscardTradeoffs()
	{
		var p = new ReferenceCompression.PrefixFront(2);
		assertTrue(p.accept(1, List.of(8839), new int[] { 1, 2 }, 100));
		assertFalse(p.accept(1, List.of(8839), new int[] { 0, 2 }, 100));
		assertTrue(p.accept(1, List.of(8839), new int[] { 0, 2 }, 99));
		assertTrue(p.accept(1, List.of(13072), new int[] { 0, 2 }, 100));
		assertTrue(p.accept(2, List.of(8839), new int[] { 0, 2 }, 100));
		assertTrue(p.accept(1, List.of(8839), new int[] { 2, 2 }, 100));
	}

	@Test
	public void reviewedStatArmourMatchesExhaustiveEconomicFrontier()
	{
		var lv = XpBenchmark.MAX;
		for (boolean range : new boolean[] { true, false })
		{
			var owned = range
				? Set.of(861, 10499, 27226, 27235, 11826, 27229, 11828, 27232, 11830)
				: Set.of(1387, 4089, 4099, 4109, 23047, 6918, 21018, 24664, 4091, 4101, 21021, 4093, 4103, 6916, 6924);
			var prices = XpBenchmark.quotes();
			var a = EconomicSearch.search(
				range,
				lv,
				owned,
				prices,
				0,
				false,
				PrayerBonuses.NONE,
				.9,
				range ? 882 : 0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				100000,
				true,
				true,
				false
			);
			var b = EconomicSearch.search(
				range,
				lv,
				owned,
				prices,
				0,
				false,
				PrayerBonuses.NONE,
				.9,
				range ? 882 : 0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				100000,
				false,
				true,
				false
			);
			assertTrue(a.complete);
			assertTrue(b.complete);
			assertTrue(a.visited < b.visited);
			for (var y : b.options)
			{
				assertTrue(
					a.options
						.stream()
						.anyMatch(
							x ->
								x.plan.xp + 1e-8 >= y.plan.xp &&
								x.plan.cost <= y.plan.cost &&
								x.upkeep <= y.upkeep + 1e-7 &&
								x.prayerMinutes + 1e-8 >= y.prayerMinutes
						)
				);
			}
			System.out.println("Reviewed armour " + range + " nodes " + b.visited + " -> " + a.visited);
		}
	}

	@Test
	public void exactWeaponScopeRetainsAllObjectivesAndNoOtherWeapon()
	{
		var owned = Set.of(839, 861, 10499, 1718, 1731, 2577, 10334, 1095, 28933);
		var quotes = XpBenchmark.quotes();
		var a = EconomicSearch.search(
			true,
			XpBenchmark.MAX,
			owned,
			quotes,
			0,
			false,
			PrayerBonuses.NONE,
			.9,
			882,
			null,
			false,
			99,
			12,
			100000,
			true,
			true,
			false,
			861
		);
		var b = EconomicSearch.search(
			true,
			XpBenchmark.MAX,
			owned,
			quotes,
			0,
			false,
			PrayerBonuses.NONE,
			.9,
			882,
			null,
			false,
			99,
			12,
			100000,
			false,
			true,
			false,
			861
		);
		assertTrue(a.complete);
		assertTrue(b.complete);
		assertFalse(a.options.isEmpty());
		for (var x : a.options)
		{
			assertEquals(861, x.plan.kit.get(GearSlot.WEAPON).gear.getId());
		}
		for (var y : b.options)
		{
			assertTrue(
				a.options
					.stream()
					.anyMatch(
						x ->
							x.plan.xp + 1e-8 >= y.plan.xp &&
							x.plan.cost <= y.plan.cost &&
							x.upkeep <= y.upkeep + 1e-8 &&
							x.prayerMinutes + 1e-8 >= y.prayerMinutes
					)
			);
		}
	}

	@Test
	public void reviewedOffhandsAndPrayerArmourMatchExhaustivePricedFrontier()
	{
		for (boolean range : new boolean[] { true, false })
		{
			int weapon = range ? 9185 : 1387;
			var owned = Set.of(weapon);
			var q = new HashMap<Integer, Long>();
			for (int id : SUPPLIES)
			{
				q.put(id, 100L);
			}
			for (int id : range
				? new int[] { 11926, 12807, 21000, 22275, 22284, 1718, 1731, 10334, 28933, 28936, 28939, 12437 }
				: new int[] { 6889, 11924, 12806, 25985, 20714, 1718, 1731, 10342, 28933, 28936, 28939, 12437 })
				{
				q.put(id, 100L + (id % 97));
			}
			var a = EconomicSearch.search(
				range,
				XpBenchmark.MAX,
				owned,
				q,
				700,
				false,
				PrayerBonuses.NONE,
				.9,
				range ? 9244 : 0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				100000,
				true,
				true,
				false,
				weapon
			);
			var b = EconomicSearch.search(
				range,
				XpBenchmark.MAX,
				owned,
				q,
				700,
				false,
				PrayerBonuses.NONE,
				.9,
				range ? 9244 : 0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				100000,
				false,
				true,
				false,
				weapon
			);
			assertTrue(a.complete);
			assertTrue(b.complete);
			assertFalse(b.options.isEmpty());
			for (var y : b.options)
			{
				assertTrue(
					a.options
						.stream()
						.anyMatch(
							x ->
								x.plan.xp + 1e-8 >= y.plan.xp &&
								x.plan.cost <= y.plan.cost &&
								(Double.isNaN(y.upkeep) ? Double.isNaN(x.upkeep) : x.upkeep <= y.upkeep + 1e-8) &&
								x.prayerMinutes + 1e-8 >= y.prayerMinutes
						)
				);
			}
		}
	}

	@Test
	public void memoryBatchesPreserveFullFrontierAndReportResidentLimit()
	{
		var owned = Set.of(861, 10499, 1718, 1731, 19547, 10334, 1095, 28933, 28936, 28939, 4732, 4736, 4738, 29010, 29004, 29007);
		var quotes = XpBenchmark.quotes();
		var a = EconomicSearch.search(
			true,
			XpBenchmark.MAX,
			owned,
			quotes,
			0,
			false,
			PrayerBonuses.NONE,
			.9,
			882,
			null,
			false,
			99,
			12,
			100000,
			true,
			true,
			false,
			861,
			48,
			16384
		);
		var b = EconomicSearch.search(
			true,
			XpBenchmark.MAX,
			owned,
			quotes,
			0,
			false,
			PrayerBonuses.NONE,
			.9,
			882,
			null,
			false,
			99,
			12,
			100000,
			false,
			true,
			false,
			861
		);
		assertTrue(a.complete);
		assertTrue(b.complete);
		assertTrue(a.peakPrefixes <= 48);
		for (var y : b.options)
		{
			assertTrue(
				a.options
					.stream()
					.anyMatch(
						x ->
							x.plan.xp + 1e-8 >= y.plan.xp &&
							x.plan.cost <= y.plan.cost &&
							(Double.isNaN(y.upkeep) ? Double.isNaN(x.upkeep) : x.upkeep <= y.upkeep + 1e-7) &&
							x.prayerMinutes + 1e-8 >= y.prayerMinutes
					)
			);
		}
		var limited = EconomicSearch.search(
			true,
			XpBenchmark.MAX,
			owned,
			quotes,
			0,
			false,
			PrayerBonuses.NONE,
			.9,
			882,
			null,
			false,
			99,
			12,
			100000,
			true,
			true,
			false,
			861,
			1,
			16384
		);
		assertFalse(limited.complete);
		assertEquals("prefix memory limit", limited.limitReason);
		assertTrue(limited.options.isEmpty());
	}

	@Test
	public void effectProjectionDoesNotEraseAncientOrRecoveryOrBarrowsSet()
	{
		var fire = ITEMS.get(1387);
		var ahrim = ITEMS.get(4710);
		var bow = ITEMS.get(861);
		assertEquals(0, ReferenceCompression.projection(ITEMS.get(26241), false, fire, List.of(Spell.FIRE_STRIKE)).token);
		assertNotEquals(0, ReferenceCompression.projection(ITEMS.get(26241), false, ahrim, List.of(Spell.ICE_BARRAGE)).token);
		assertNotEquals(
			ReferenceCompression.projection(ITEMS.get(10499), true, bow, List.of()).token,
			ReferenceCompression.projection(ITEMS.get(22109), true, bow, List.of()).token
		);
		assertEquals(0, ReferenceCompression.projection(ITEMS.get(4708), false, fire, List.of(Spell.FIRE_STRIKE)).token);
		var set = ReferenceCompression.projection(ITEMS.get(4708), false, ahrim, List.of(Spell.FIRE_STRIKE));
		assertNotEquals(0, set.token);
		assertEquals(-180000, set.stats[set.stats.length - 1]);
		assertNull(ReferenceCompression.projection(ITEMS.get(13202), true, bow, List.of()));
	}

	@Test
	public void pricedRepairAndVirtusEffectsMatchReference()
	{
		var ex = new HashMap<>(XpBenchmark.MAX.extra);
		ex.put("ancient", 1);
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, ex);
		for (var spell : List.of(Spell.FIRE_STRIKE, Spell.ICE_BARRAGE))
		{
			var owned = Set.of(4675, 4708, 4712, 4714, 26241, 26243, 26245, 30437, 29013, 29016, 29019, 12851, 13202, 20714);
			var quotes = new HashMap<Integer, Long>();
			for (int id : SUPPLIES)
			{
				quotes.put(id, 100L);
			}
			for (int id : List.of(4089, 4091, 4093, 21018, 21021, 21024, 6889, 12002))
			{
				quotes.put(id, 100L + (id % 300));
			}
			var a = EconomicSearch.search(
				false,
				lv,
				owned,
				quotes,
				700,
				false,
				PrayerBonuses.NONE,
				.9,
				0,
				spell,
				false,
				99,
				12,
				100000,
				true,
				true,
				false,
				4675,
				128,
				16384
			);
			var b = EconomicSearch.search(
				false,
				lv,
				owned,
				quotes,
				700,
				false,
				PrayerBonuses.NONE,
				.9,
				0,
				spell,
				false,
				99,
				12,
				100000,
				false,
				true,
				false,
				4675
			);
			assertTrue(a.complete);
			assertTrue(b.complete);
			assertFalse(b.options.isEmpty());
			for (var y : b.options)
			{
				assertTrue(
					a.options
						.stream()
						.anyMatch(
							x ->
								x.plan.xp + 1e-8 >= y.plan.xp &&
								x.plan.cost <= y.plan.cost &&
								(Double.isNaN(y.upkeep) ? Double.isNaN(x.upkeep) : x.upkeep <= y.upkeep + 1e-7) &&
								x.prayerMinutes + 1e-8 >= y.prayerMinutes
						)
				);
			}
		}
	}

	@Test
	public void crossWeaponSharingMatchesExhaustiveWithDifferentWeaponCosts()
	{
		for (boolean range : new boolean[] { true, false })
		{
			var owned = range ? Set.of(839, 10499, 1718, 1095) : Set.of(1381, 1718, 4089, 20714);
			var q = new HashMap<Integer, Long>();
			for (int id : SUPPLIES)
			{
				q.put(id, 100L);
			}
			for (int id : range
				? new int[] { 841, 843, 849, 861, 1731, 10334, 28933, 2497, 2577 }
				: new int[] { 1383, 1385, 1387, 1393, 1731, 4091, 4093, 6889, 12002 })
				{
				q.put(id, 100L + (id % 300));
			}
			var a = EconomicSearch.search(
				range,
				XpBenchmark.MAX,
				owned,
				q,
				700,
				false,
				PrayerBonuses.NONE,
				.9,
				range ? 882 : 0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				100000,
				true,
				true,
				false
			);
			var b = EconomicSearch.search(
				range,
				XpBenchmark.MAX,
				owned,
				q,
				700,
				false,
				PrayerBonuses.NONE,
				.9,
				range ? 882 : 0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				100000,
				false,
				true,
				false
			);
			assertTrue(a.complete);
			assertTrue(b.complete);
			assertTrue(a.sharedWeapons > 0);
			assertTrue(a.visited < b.visited);
			assertFalse(b.options.isEmpty());
			for (var y : b.options)
			{
				assertTrue(
					a.options
						.stream()
						.anyMatch(
							x ->
								x.plan.xp + 1e-8 >= y.plan.xp &&
								x.plan.cost <= y.plan.cost &&
								(Double.isNaN(y.upkeep) ? Double.isNaN(x.upkeep) : x.upkeep <= y.upkeep + 1e-7) &&
								x.prayerMinutes + 1e-8 >= y.prayerMinutes
						)
				);
			}
		}
	}

	@Test
	public void sharedMaterialScenarioSharesOnlyAdditiveWeaponContexts()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 99, CraftingLedger.ACTIVE, 1));
		var a = EconomicSearch.search(
			false,
			lv,
			Set.of(1381, 1387, 1718),
			XpBenchmark.quotes(),
			0,
			false,
			PrayerBonuses.NONE,
			.9,
			0,
			Spell.FIRE_STRIKE,
			false,
			99,
			12,
			100000,
			true,
			true,
			false
		);
		assertTrue(a.complete);
		assertTrue(a.sharedWeapons > 0);
		var b = EconomicSearch.search(
			false,
			lv,
			Set.of(1381, 1387, 1718),
			XpBenchmark.quotes(),
			0,
			false,
			PrayerBonuses.NONE,
			.9,
			0,
			Spell.FIRE_STRIKE,
			false,
			99,
			12,
			100000,
			false,
			true,
			false
		);
		assertTrue(b.complete);
		for (var y : b.options)
		{
			assertTrue(
				a.options
					.stream()
					.anyMatch(
						x ->
							x.plan.xp + 1e-8 >= y.plan.xp &&
							x.plan.cost <= y.plan.cost &&
							x.upkeep <= y.upkeep + 1e-7 &&
							x.prayerMinutes + 1e-8 >= y.prayerMinutes
					)
			);
		}
	}

	@Test
	public void meleeSharesOnlyCompatibleSlotContextsAndPreservesOracle()
	{
		var pool = new ArrayList<CrabOptimizer.Gear>();
		var ids = new HashSet<Integer>();
		for (int id : new int[] { 4151, 4587, 11802, 1718, 1731, 6585, 1127, 2615, 1079, 2617, 12954, 7462 })
		{
			var e = GearCatalog.ITEMS.get(id);
			if (e == null || !XpBenchmark.MAX.permits(e))
			{
				continue;
			}
			var g = new CrabOptimizer.Gear(e, id % 120, id % 120, id % 120, id % 90, 30, 30, 30, 30, id % 7);
			pool.add(g);
			ids.add(id);
		}
		var p = new TrainingUpkeep.Prices(0, 0, 8000, 0, 0, 1000000);
		var a = MeleeEconomicSearch.search(
			pool,
			ids,
			List.of(),
			XpBenchmark.MAX,
			TrainingMath.Skill.ATTACK,
			false,
			.9,
			CrabOptimizer.Boost.PIETY,
			0,
			false,
			p,
			0,
			100000,
			true,
			true,
			false
		);
		var b = MeleeEconomicSearch.search(
			pool,
			ids,
			List.of(),
			XpBenchmark.MAX,
			TrainingMath.Skill.ATTACK,
			false,
			.9,
			CrabOptimizer.Boost.PIETY,
			0,
			false,
			p,
			0,
			100000,
			false,
			true,
			false
		);
		assertTrue(a.complete);
		assertTrue(b.complete);
		assertTrue(a.sharedWeapons > 0);
		assertTrue(a.peakPrefixes <= EconomicSearch.DEFAULT_LIVE_PREFIXES);
		for (var y : b.options)
		{
			assertTrue(
				a.options
					.stream()
					.anyMatch(
						x ->
							x.plan.result.xp + 1e-8 >= y.plan.result.xp &&
							x.plan.cost <= y.plan.cost &&
							x.upkeep <= y.upkeep + 1e-7 &&
							x.prayerMinutes + 1e-8 >= y.prayerMinutes
					)
			);
		}
		for (var x : a.options)
		{
			if (x.plan.result.gear.get(0).entry.twoHanded)
			{
				assertTrue(x.plan.result.gear.stream().noneMatch(g -> g.entry.slot == GearCatalog.Slot.SHIELD));
			}
		}
	}

	@Test
	public void sharedRecipeCostsAreSettledAfterDirectLowerBound()
	{
		var ex = new HashMap<String, Integer>(
			Map.of("prayer", 99, CraftingLedger.ACTIVE, 1, "runecraft", 60, "elves", 1, "agility", 99, "crafting", 99, "smithing", 99)
		);
		ex.put(CraftingLedger.key(CraftingLedger.TEARS), 4000);
		ex.put(CraftingLedger.key(CraftingLedger.SHARDS), 50);
		ex.put(CraftingLedger.key(CraftingLedger.ARMOUR_SEED), 1);
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, ex);
		var owned = Set.of(1381, 1387, 1718, 31088, 13235, 31109, 19544);
		var q = new HashMap<Integer, Long>();
		for (int id : SUPPLIES)
		{
			q.put(id, 100L);
		}
		q.putAll(Map.of(31088, 100L, 13235, 200L, 31111, 1L, 31106, 20000L, 23956, 1000L, 23959, 1500L, 12002, 100L));
		var a = EconomicSearch.search(
			false,
			lv,
			owned,
			q,
			11000,
			false,
			PrayerBonuses.NONE,
			.9,
			0,
			Spell.FIRE_STRIKE,
			false,
			99,
			12,
			100000,
			true,
			true,
			false
		);
		var b = EconomicSearch.search(
			false,
			lv,
			owned,
			q,
			11000,
			false,
			PrayerBonuses.NONE,
			.9,
			0,
			Spell.FIRE_STRIKE,
			false,
			99,
			12,
			100000,
			false,
			true,
			false
		);
		assertTrue(a.complete);
		assertTrue(b.complete);
		assertTrue(a.sharedWeapons > 0);
		for (var x : a.options)
		{
			assertEquals(x.plan.cost, kitCost(x.plan.kit, owned, q, lv));
		}
		for (var y : b.options)
		{
			assertTrue(
				a.options
					.stream()
					.anyMatch(
						x ->
							x.plan.xp + 1e-8 >= y.plan.xp &&
							x.plan.cost <= y.plan.cost &&
							x.upkeep <= y.upkeep + 1e-7 &&
							x.prayerMinutes + 1e-8 >= y.prayerMinutes
					)
			);
		}
	}

	@Test
	public void rangedAffordableSuffixPreservesAllObjectivesWithSharedRecipes()
	{
		var rng = new Random(621331);
		for (int n = 0; n < 10; n++)
		{
			var ex = new HashMap<String, Integer>(
				Map.of("prayer", 99, CraftingLedger.ACTIVE, 1, "runecraft", 60, "elves", 1, "agility", 99, "crafting", 99, "smithing", 99)
			);
			ex.put(CraftingLedger.key(CraftingLedger.TEARS), 4000);
			ex.put(CraftingLedger.key(CraftingLedger.ARMOUR_SEED), 1);
			ex.put(CraftingLedger.key(CraftingLedger.SHARDS), 50);
			var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, ex);
			var owned = Set.of(9185, 10499, 1718, 31088, 13237, 31109, 19544, 32879);
			var q = new HashMap<Integer, Long>();
			for (int id : SUPPLIES)
			{
				q.put(id, 100L);
			}
			for (int id : new int[] { 1731, 19547, 2577, 2497, 2503, 13237, 31088, 31106, 28933, 28936, 28939 })
			{
				q.put(id, 30L + rng.nextInt(200));
			}
			q.putAll(Map.of(31111, 1L, 23956, 1000L, 23959, 1500L, 9144, 1L));
			long budget = n * 70 + 120;
			var a = EconomicSearch.search(
				true,
				lv,
				owned,
				q,
				budget,
				false,
				PrayerBonuses.NONE,
				.9,
				9144,
				null,
				false,
				99,
				12,
				200000,
				true,
				true,
				false,
				9185,
				128,
				16384
			);
			var b = EconomicSearch.search(
				true,
				lv,
				owned,
				q,
				budget,
				false,
				PrayerBonuses.NONE,
				.9,
				9144,
				null,
				false,
				99,
				12,
				200000,
				false,
				true,
				false,
				9185
			);
			assertTrue(a.limitReason, a.complete);
			assertTrue(b.limitReason, b.complete);
			assertTrue(a.peakPrefixes <= 128);
			for (var x : a.options)
			{
				assertEquals(kitCost(x.plan.kit, owned, q, lv), x.plan.cost);
			}
			for (var x : a.options)
			{
				assertTrue("optimized " + n, b.options.stream().anyMatch(y -> covers(y, x)));
			}
			for (var y : b.options)
			{
				assertTrue("oracle " + n, a.options.stream().anyMatch(x -> covers(x, y)));
			}
		}
	}

	private static boolean covers(WholeKitWinners.StyleKit a, WholeKitWinners.StyleKit b)
	{
		return (
			a.plan.cost <= b.plan.cost &&
			a.plan.xp + 1e-8 >= b.plan.xp &&
			a.prayerMinutes + 1e-8 >= b.prayerMinutes &&
			(Double.isNaN(b.upkeep) ? Double.isNaN(a.upkeep) : a.upkeep <= b.upkeep + 1e-7)
		);
	}

	@Test
	public void allAmmoTenMillionCompletesWithinProductionAllowance()
	{
		var ex = new HashMap<>(XpBenchmark.MAX.extra);
		ex.put(CraftingLedger.ACTIVE, 1);
		ex.put("ancient", 1);
		ex.put("kingdom", 1);
		ex.put("slayer", 99);
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, ex);
		var result = EconomicSearch.search(
			true,
			lv,
			Set.of(861, 10499, 11212, 892),
			XpBenchmark.quotes(),
			10_000_000,
			false,
			PrayerBonuses.NONE,
			.9,
			0,
			null,
			false,
			99,
			12,
			EconomicSearch.EXTENDED_LIMIT,
			true,
			true,
			false,
			0
		);
		assertTrue(result.limitReason, result.complete);
		assertTrue(result.visited < EconomicSearch.EXTENDED_LIMIT);
		assertTrue(result.peakPrefixes <= EconomicSearch.DEFAULT_LIVE_PREFIXES);
		var objectives = new TreeSet<String>();
		for (var o : result.options)
		{
			objectives.add(String.format(Locale.US, "%.9f/%d/%.9f/%.9f", o.plan.xp, o.plan.cost, o.upkeep, o.prayerMinutes));
		}
		// Previous f3bedca engine, separate offline 2m diagnostic only.
		assertEquals(4374, result.options.size());
		assertEquals(0x8f31525a, objectives.hashCode());
	}
}
