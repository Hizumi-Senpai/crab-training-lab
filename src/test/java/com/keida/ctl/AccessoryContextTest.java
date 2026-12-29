package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleAcquisitionCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import java.util.*;
import org.junit.Test;

public class AccessoryContextTest
{

	private AccessoryContext context(int id, boolean range)
	{
		return new AccessoryContext(ITEMS.get(id), null, range, true, Set.of());
	}

	@Test
	public void incompatibleDependenciesStaySeparate()
	{
		assertEquals(context(861, true), context(841, true));
		for (int id : new int[] { 9185, 29000, 25865, 4734 })
		{
			assertNotEquals(context(861, true), context(id, true));
		}
		for (int id : new int[] { 4710, 31113 })
		{
			assertNotEquals(context(1381, false), context(id, false));
		}
		assertNotEquals(context(31113, false), new AccessoryContext(ITEMS.get(31113), null, false, true, Set.of(31113)));
	}

	@Test
	public void sharedAndIsolatedMatchEveryWeapon()
	{
		var owned = Set.of(841, 861, 9185, 4734, 29000, 1381, 1383, 2415, 4710, 10499, 22109, 12002, 31109, 31088, 31115, 13239);
		var prices = new HashMap<Integer, Long>();
		for (int id : new int[] { 845, 853, 1391, 1393, 21000, 31106, 31111, 31091, 560, 562, 20714, 20716, 20718, 892, 882 })
		{
			prices.put(id, (long) (1 + (id % 7)));
		}
		var lv = new GearCatalog.Levels(
			99,
			99,
			99,
			99,
			99,
			99,
			Map.of(CraftingLedger.ACTIVE, 1, CraftingLedger.key(31111), 4000, "smithing", 99, "crafting", 99, "runecraft", 99, "ancient", 1)
		);
		for (boolean r : new boolean[] { true, false })
		{
			for (long b : new long[] { 0, 5, 50, Long.MAX_VALUE })
			{
				var a = search(r, lv, owned, prices, b, false, PrayerBonuses.NONE, .9, 0, null, false);
				var c = reference(r, lv, owned, prices, b, false, PrayerBonuses.NONE, .9, 0, null, false).at(b);
				assertEquals(c.size(), a.size());
				for (int i = 0; i < a.size(); i++)
				{
					// Equally good kits may differ in which item they show.
					assertEquals(c.get(i).xp, a.get(i).xp, 1e-8);
					assertEquals(c.get(i).cost, a.get(i).cost);
					assertEquals(c.get(i).upkeep, a.get(i).upkeep, 1e-6);
				}
			}
		}
	}

	@Test
	public void exhaustiveFixedWeaponsAcrossBudgets()
	{
		var lv = XpBenchmark.MAX;
		for (boolean r : new boolean[] { true, false })
		{
			int weapon = r ? 861 : 1381;
			int[][] choices = r
				? new int[][] {
						{ 0, 10499, 22109 },
						{ 0, 19547, 6585 },
						{ 0, 27235, 27226 },
						{ 882, 892 },
					}
				: new int[][] {
						{ 0, 34425, 12002 },
						{ 0, 20714, 21000 },
						{ 0, 31106, 777 },
						{ 0, 22975, 28313 },
					};
			var owned = Set.of(weapon, 10499, 22109);
			var prices = new HashMap<Integer, Long>();
			for (int[] slot : choices)
			{
				for (int id : slot)
				{
					if (id != 0)
					{
						prices.put(id, 1L + (id % 7));
					}
				}
			}
			var spell = r ? null : Spell.FIRE_SURGE;
			for (long cap : new long[] { 0, 2, 5, 9, 24 })
			{
				var plans = search(r, lv, owned, prices, cap, false, PrayerBonuses.NONE, .9, r ? 892 : 0, spell);
				var actual = plans
					.stream()
					.filter(p -> p.kit.get(com.bestdps.data.GearSlot.WEAPON).gear.getId() == weapon)
					.findFirst()
					.orElseThrow();
				Plan best = null;
				for (int a : choices[0])
				{
					for (int b : choices[1])
					{
						for (int c : choices[2])
						{
							for (int d : choices[3])
							{
								if (r && d != 892)
								{
									continue;
								}
								var kit = new EnumMap<com.bestdps.data.GearSlot, Item>(com.bestdps.data.GearSlot.class);
								for (int id : new int[] { weapon, a, b, c, d })
								{
									if (id != 0)
									{
										var i = ITEMS.get(id);
										kit.put(i.gear.getSlot(), i);
									}
								}
								long cost = kitCost(kit, owned, prices, lv);
								if (cost > cap || cost == Long.MAX_VALUE)
								{
									continue;
								}
								var q = score(kit, r, lv, false, PrayerBonuses.NONE, .9, spell, cost, prices);
								if (better(q, best))
								{
									best = q;
								}
							}
						}
					}
				}
				assertNotNull(best);
				assertEquals(best.xp, actual.xp, 1e-8);
				assertEquals(best.cost, actual.cost);
			}
		}
	}
}
