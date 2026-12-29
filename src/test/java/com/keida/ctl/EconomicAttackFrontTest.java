package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class EconomicAttackFrontTest
{

	private static final GearCatalog.Levels MAX = XpBenchmark.MAX;

	@Test
	public void ordinaryAmmoCompressionKeepsUnknownAndSpecialEffects()
	{
		var rows = List.of(
			ITEMS.get(882),
			ITEMS.get(892),
			ITEMS.get(11212),
			ITEMS.get(33553),
			ITEMS.get(9140),
			ITEMS.get(9144),
			ITEMS.get(9242),
			ITEMS.get(9243)
		);
		var q = Map.of(882, 100L, 892, 100L, 9140, 20L, 9144, 100L, 33553, 100L, 9242, 100L, 9243, 100L);
		var keep = EconomicAttackFront.ammo(rows, q, MAX);
		assertFalse(keep.contains(ITEMS.get(882)));
		assertTrue(
			keep.containsAll(List.of(ITEMS.get(892), ITEMS.get(11212), ITEMS.get(33553), ITEMS.get(9140), ITEMS.get(9144), ITEMS.get(9242), ITEMS.get(9243)))
		);
	}

	@Test
	public void reviewedCastFrontMatchesFullScorerAcrossElementAndTomeContexts()
	{
		var random = new Random(14029);
		int comparisons = 0,
			removed = 0;
		for (int n = 0; n < 20; n++)
		{
			var ex = new HashMap<>(MAX.extra);
			if (n % 3 == 0)
			{
				ex.put("fragment_fire", 1);
			}
			int magic = n % 4 == 0 ? 59 : n % 4 == 1 ? 75 : 99;
			var lv = defenceTraining(new GearCatalog.Levels(99, 99, 99, 99, magic, 99, ex), n % 2 == 0);
			boolean potion = n % 3 == 1;
			var prayers = prayers(false, 99, 99, true, true, false, false, n % 2 == 1);
			var q = new HashMap<Integer, Long>();
			for (int id : SUPPLIES)
			{
				if (n % 5 != 0 || id != 560)
				{
					q.put(id, 10L + random.nextInt(100));
				}
			}
			Item shield = ITEMS.get(new int[] { 0, 20714, 25574, 30064, 6889 }[n % 5]);
			Item neck = ITEMS.get(new int[] { 12002, 34407, 34413, 34419, 34425, 34428 }[n % 6]);
			if (shield != null && !shield.eligible(lv, false))
			{
				shield = null;
			}
			if (neck != null && !neck.eligible(lv, false))
			{
				neck = null;
			}
			var accessories = new EnumMap<GearSlot, Item>(GearSlot.class);
			if (shield != null)
			{
				accessories.put(GearSlot.SHIELD, shield);
			}
			if (neck != null)
			{
				accessories.put(GearSlot.NECK, neck);
			}
			for (int id : new int[] { n % 2 == 0 ? 777 : 31106, 22975, 4089, 4091, 4093 })
			{
				var i = ITEMS.get(id);
				if (i.eligible(lv, false))
				{
					accessories.put(i.gear.getSlot(), i);
				}
			}
			var rows = new ArrayList<EconomicAttackFront.Cast>();
			var full = new HashMap<EconomicAttackFront.Cast, Plan>();
			for (int id : new int[] { 1381, 1387, 1393, 1405, 12000, 4675, 11791, 21006, 24422, 24423, 30634, 29594, 30070 })
			{
				var w = ITEMS.get(id);
				for (var spell : Spell.values())
				{
					if (EconomicAttackFront.ordinary(w, spell, lv))
					{
						long cost = 100L + (id % 17);
						var c = new EconomicAttackFront.Cast(w, spell, cost, shield, neck, q, .9, lv, potion);
						var kit = new EnumMap<>(accessories);
						kit.put(GearSlot.WEAPON, w);
						var p = score(kit, false, lv, potion, prayers, .9, spell, cost, q);
						assertNotNull(w.gear.getName() + " " + spell, p);
						rows.add(c);
						full.put(c, p);
						var ceiling = SpellCeiling.create(w, spell, lv, potion, prayers, .9);
						assertNotNull(ceiling);
						int accuracy = kit
							.values()
							.stream()
							.mapToInt(i -> i.gear.getOffensive().getMagic())
							.sum();
						int damage = kit
							.values()
							.stream()
							.mapToInt(i -> i.gear.getBonuses().getMagicDamage())
							.sum();
						var scratch = new SpellCeiling.Roll();
						assertEquals(p.xp, ceiling.evaluate(new State(kit, accuracy, damage, cost), scratch), 1e-8);
						assertEquals(p.upkeep, TrainingResources.styleCost(kit, false, lv, potion, .9, scratch.ticks, spell, q, null), 0);
					}
				}
			}
			var keep = EconomicAttackFront.casts(rows);
			removed += rows.size() - keep.size();
			for (var a : rows)
			{
				if (!keep.contains(a))
				{
					var y = full.get(a);
					assertTrue(
						XpBenchmark.witness(y),
						keep.stream().anyMatch(b ->
						{
							var x = full.get(b);
							return (
								b.covers(a) &&
								x.cost <= y.cost &&
								x.xp + 1e-8 >= y.xp &&
								(Double.isNaN(y.upkeep) ? Double.isNaN(x.upkeep) : x.upkeep <= y.upkeep + 1e-7)
							);
						})
					);
					comparisons++;
				}
			}
		}
		assertTrue(removed > 100);
		assertTrue(comparisons > 100);
	}

	@Test
	public void ancientAndGraspCastFrontMatchesDirectScorer()
	{
		var random = new Random(71920);
		int removed = 0,
			checked = 0;
		for (int n = 0; n < 16; n++)
		{
			var ex = new HashMap<>(MAX.extra);
			ex.put("ancient", 1);
			ex.put("kingdom", 1);
			ex.put("secrets", 1);
			ex.put("strength", 99);
			var lv = defenceTraining(new GearCatalog.Levels(99, 99, 99, 99, n % 4 == 0 ? 75 : 99, 99, ex), n % 2 == 0);
			boolean potion = n % 3 == 0;
			var prayers = prayers(false, 99, 99, true, true, false, false, n % 2 == 1);
			var q = new HashMap<Integer, Long>();
			for (int id : SUPPLIES)
			{
				if (n % 4 != 0 || id != 560)
				{
					q.put(id, 10L + random.nextInt(100));
				}
			}
			var accessories = new EnumMap<GearSlot, Item>(GearSlot.class);
			for (int id : new int[] { 34428, n % 2 == 0 ? 25574 : 20714, 26241, 26243, 26245, 31106, 22975 })
			{
				var i = ITEMS.get(id);
				if (i != null && i.eligible(lv, false))
				{
					accessories.put(i.gear.getSlot(), i);
				}
			}
			var rows = new ArrayList<EconomicAttackFront.Cast>();
			var full = new HashMap<EconomicAttackFront.Cast, Plan>();
			// One-handed weapons only: same accessory compatibility group.
			for (int id : new int[] { 4675, 6914, 21006, 24422, 24424, 24425, 27624, 30070, 9013, 21276, 11791, 12902, 29594 })
			{
				var w = ITEMS.get(id);
				if (w == null || w.gear.isTwoHanded())
				{
					continue;
				}
				for (var spell : Spell.values())
				{
					if ((spell.ancient() || spell.arceuus()) && EconomicAttackFront.ordinary(w, spell, lv))
					{
						long cost = 100L + (id % 17);
						var c = new EconomicAttackFront.Cast(
							w,
							spell,
							cost,
							accessories.get(GearSlot.SHIELD),
							accessories.get(GearSlot.NECK),
							q,
							.9,
							lv,
							potion
						);
						var kit = new EnumMap<>(accessories);
						kit.put(GearSlot.WEAPON, w);
						var plan = score(kit, false, lv, potion, prayers, .9, spell, cost, q);
						assertNotNull(w.gear.getName() + " " + spell, plan);
						rows.add(c);
						full.put(c, plan);
						var ceiling = SpellCeiling.create(w, spell, lv, potion, prayers, .9);
						assertNotNull(ceiling);
						int a = kit
							.values()
							.stream()
							.mapToInt(i -> i.gear.getOffensive().getMagic())
							.sum();
						int d = kit
							.values()
							.stream()
							.mapToInt(i -> i.gear.getBonuses().getMagicDamage())
							.sum();
						var scratch = new SpellCeiling.Roll();
						assertEquals(plan.xp, ceiling.evaluate(new State(kit, a, d, cost), scratch), 1e-8);
						assertEquals(plan.upkeep, TrainingResources.styleCost(kit, false, lv, potion, .9, scratch.ticks, spell, q, null), 0);
						checked++;
					}
				}
			}
			var keep = EconomicAttackFront.casts(rows);
			removed += rows.size() - keep.size();
			for (var a : rows)
			{
				if (!keep.contains(a))
				{
					var y = full.get(a);
					assertTrue(
						XpBenchmark.witness(y),
						keep.stream().anyMatch(b ->
						{
							var x = full.get(b);
							return (
								b.covers(a) &&
								x.cost <= y.cost &&
								x.xp + 1e-8 >= y.xp &&
								(Double.isNaN(y.upkeep) ? Double.isNaN(x.upkeep) : x.upkeep <= y.upkeep + 1e-7)
							);
						})
					);
				}
			}
		}
		assertTrue(checked > 100);
		assertTrue(removed > 100);
	}

	@Test
	public void allAutomaticSpellsAndProjectilesMatchExhaustiveEconomics()
	{
		for (boolean range : new boolean[] { true, false })
		{
			var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 99, "ancient", 1, "kingdom", 1));
			var owned = range ? Set.of(861, 9185, 10499, 1718) : Set.of(1381, 1387, 4675, 20714, 34428, 777, 22975);
			var q = new HashMap<Integer, Long>();
			for (int id : SUPPLIES)
			{
				q.put(id, 100L);
			}
			for (int id : List.of(882, 884, 892, 11212, 9144, 9242, 9243, 33553))
			{
				q.put(id, 100L + (id % 3));
			}
			// Scope the reference catalog to a small bank; non-tradeable
			// and enchanted ammunition remains eligible under existing rules.
			var a = EconomicSearch.search(range, lv, owned, q, 0, false, PrayerBonuses.NONE, .9, 0, null, false, 99, 12, 100000, true, true, false);
			var b = EconomicSearch.search(range, lv, owned, q, 0, false, PrayerBonuses.NONE, .9, 0, null, false, 99, 12, 100000, false, true, false);
			assertTrue(a.complete);
			assertTrue(b.complete);
			assertFalse(b.options.isEmpty());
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
								(Double.isNaN(y.upkeep) ? Double.isNaN(x.upkeep) : x.upkeep <= y.upkeep + 1e-7) &&
								x.prayerMinutes + 1e-8 >= y.prayerMinutes
						)
				);
			}
			for (var x : a.options)
			{
				assertTrue(
					b.options
						.stream()
						.anyMatch(
							y ->
								y.plan.xp + 1e-8 >= x.plan.xp &&
								y.plan.cost <= x.plan.cost &&
								(Double.isNaN(x.upkeep) ? Double.isNaN(y.upkeep) : y.upkeep <= x.upkeep + 1e-7) &&
								y.prayerMinutes + 1e-8 >= x.prayerMinutes
						)
				);
			}
		}
	}
}
