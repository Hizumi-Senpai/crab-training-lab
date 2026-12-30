package com.keida.ctl;

import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import com.bestdps.data.Tables;
import com.keida.ctl.StyleScoring.Plan;
import java.lang.reflect.Proxy;
import java.util.*;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import org.junit.Test;

/** Which cape is picked, from what's owned, at every budget. */
public class OwnedCapeTest
{
	private static final int MIXED_HIDE = 29289,
		ATTRACTOR = 10498,
		ACCUMULATOR = 10499,
		ASSEMBLER = 22109,
		FIRE_CAPE = 6570;
	private static final int SHORTBOW = 861,
		CROSSBOW = 9185,
		BLOWPIPE = 12926;
	private static final long[] BUDGETS = { 0, 20_000, 1_000_000, 100_000_000 };
	private static final Map<Integer, Long> PRICES = Map.of(MIXED_HIDE, 17_859L, 892, 60L, 9144, 90L, 11230, 1_100L, 12934, 150L, 2503, 7_000L);
	private static final GearCatalog.Levels LEVELS = new GearCatalog.Levels(90, 90, 90, 90, 90, 90);

	private static Plan best(long budget, GearCatalog.Levels lv, Integer... owned)
	{
		return OtherStyleOptimizerCalls.search(true, lv, Set.of(owned), PRICES, budget, false, PrayerBonuses.NONE, 1).get(0);
	}

	private static int cape(Plan plan)
	{
		var cape = plan.kit.get(GearSlot.CAPE);
		return cape == null ? 0 : cape.id;
	}

	@Test
	public void anAvasDeviceIsKeptAtEveryBudget()
	{
		for (int weapon : new int[] { SHORTBOW, CROSSBOW, BLOWPIPE })
		{
			for (int device : new int[] { ATTRACTOR, ACCUMULATOR, ASSEMBLER })
			{
				for (long budget : BUDGETS)
				{
					assertEquals(weapon + " at " + budget, device, cape(best(budget, LEVELS, weapon, device)));
					assertEquals("owning both", device, cape(best(budget, LEVELS, weapon, device, MIXED_HIDE)));
				}
			}
		}
	}

	@Test
	public void withoutOneTheMixedHideCapeIsStillBought()
	{
		assertEquals(0, cape(best(0, LEVELS, SHORTBOW)));
		assertEquals(MIXED_HIDE, cape(best(20_000, LEVELS, SHORTBOW)));
		assertEquals(MIXED_HIDE, cape(best(20_000, LEVELS, SHORTBOW, FIRE_CAPE)));
	}

	@Test
	public void aPinnedCapeStaysPinned()
	{
		var pins = new Pins();
		pins.style("ranged");
		pins.pin(GearSlot.CAPE, MIXED_HIDE);
		assertEquals(MIXED_HIDE, cape(best(20_000, pins.apply(LEVELS, "ranged"), SHORTBOW, ACCUMULATOR, MIXED_HIDE)));
	}

	@Test
	public void theHintPointsToTheCapeThatSavesAmmo()
	{
		var hide = best(20_000, LEVELS, SHORTBOW);
		var device = best(20_000, LEVELS, SHORTBOW, ACCUMULATOR);
		assertFalse(OtherStyleOptimizer.capeImproves(device, hide, true));
		assertTrue(OtherStyleOptimizer.capeImproves(hide, device, true));
	}

	@Test
	public void aCapeToEarnOnlyGetsAHintWhenItReallyHelps()
	{
		int cloak = 13121;
		var magic = OtherStyleOptimizerCalls.search(false, LEVELS, Set.of(1381, cloak), Map.of(556, 5L, 555, 5L, 560, 180L), 0, false, PrayerBonuses.NONE, 1).get(0);
		assertEquals(cloak, cape(magic));
		var better = OtherStyleOptimizerCalls.rewardCapeAlternatives(magic, false, LEVELS, Set.of(1381, cloak), PRICES, 0, false, PrayerBonuses.NONE, 1);
		// The next cloak gives a few more XP, which is listed but doesn't glow.
		var next = better.stream().filter(p -> cape(p) == cloak + 1).findFirst().orElseThrow();
		assertTrue(OtherStyleOptimizer.capeImproves(magic, next, false));
		assertFalse(OtherStyleOptimizer.worthEarning(magic, next, false));
		// In Ranged a cloak does nothing, and an accumulator saves ammunition.
		var ranged = best(0, LEVELS, SHORTBOW, cloak);
		for (var plan : OtherStyleOptimizerCalls.rewardCapeAlternatives(ranged, true, LEVELS, Set.of(SHORTBOW, cloak), PRICES, 0, false, PrayerBonuses.NONE, 1))
		{
			if (cape(plan) > cloak && cape(plan) <= cloak + 3)
			{
				assertFalse(OtherStyleOptimizer.capeImproves(ranged, plan, true));
			}
			if (cape(plan) == ACCUMULATOR)
			{
				assertTrue(OtherStyleOptimizer.worthEarning(ranged, plan, true));
			}
		}
	}

	@Test
	public void lockedItemsCountAsTheNormalOnes()
	{
		var rows = Tables.rows("locked-items.tsv");
		assertEquals(71, rows.size());
		for (var row : rows)
		{
			int locked = Integer.parseInt(row[0]),
				normal = Integer.parseInt(row[1]);
			assertEquals(normal, Containers.unlocked(locked));
			assertEquals(normal, Containers.unlocked(normal));
			assertFalse(row[0], GearCatalog.ITEMS.containsKey(locked) || OtherStyleOptimizer.ITEMS.containsKey(locked));
			assertTrue(row[1], GearCatalog.ITEMS.containsKey(normal) || OtherStyleOptimizer.ITEMS.containsKey(normal));
		}
		var container = (ItemContainer) Proxy.newProxyInstance(
			getClass().getClassLoader(),
			new Class<?>[] { ItemContainer.class },
			(proxy, method, args) -> method.getName().equals("getItems") ? new Item[] { new Item(24222, 1), new Item(24223, 1), new Item(SHORTBOW, 1) } : null
		);
		assertEquals(Set.of(ASSEMBLER, FIRE_CAPE, SHORTBOW), Containers.ids(container));
		// A bank saved by an earlier version still has the locked ones in it.
		var bank = new SavedState.Bank(1, Set.of(24224, SHORTBOW));
		assertEquals(Set.of(21295, SHORTBOW), EquipmentSnapshot.empty().restore(bank).owned());
	}
}
