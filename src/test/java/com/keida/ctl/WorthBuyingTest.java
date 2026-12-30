package com.keida.ctl;

import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.keida.ctl.CrabOptimizer.Boost;
import com.keida.ctl.CrabOptimizer.Gear;
import com.keida.ctl.TrainingMath.Skill;
import com.keida.ctl.UpgradePlanner.Quote;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.Test;

/** Money is only spent on a real step up, so the player's own gear isn't swapped for next to nothing. */
public class WorthBuyingTest
{
	private static final int NEITIZNOT = 10828,
		BLOOD_MOON = 29028,
		CLOAK = 13121,
		MIXED_HIDE = 29289,
		GLORY = 1704,
		STRENGTH_AMULET = 1725,
		SCIMITAR = 4587;

	private static Gear gear(int id, int stab, int slash, int crush, int strength)
	{
		return new Gear(GearCatalog.ITEMS.get(id), stab, slash, crush, strength);
	}

	/** Someone's own helm and cloak, with the real bonuses and prices of 30 December 2026. */
	private static BudgetOptimizer.SearchResult search(int strengthLevel, long budget)
	{
		var owned = List.of(
			gear(NEITIZNOT, 0, 0, 0, 3),
			gear(CLOAK, 2, 0, 0, 0),
			gear(GLORY, 10, 10, 10, 6),
			gear(SCIMITAR, 8, 67, -2, 66),
			gear(10551, 0, 0, 0, 4),
			gear(11840, 0, 0, 0, 4),
			gear(7462, 12, 12, 12, 12),
			gear(12954, 25, 24, 23, 6)
		);
		var ids = owned.stream().map(g -> g.entry.id).collect(Collectors.toSet());
		var quotes = List.of(
			new Quote(gear(BLOOD_MOON, 0, 0, 0, 4), 802_715),
			new Quote(gear(MIXED_HIDE, 0, 0, 0, 1), 17_859),
			new Quote(gear(STRENGTH_AMULET, 0, 0, 0, 10), 2_000)
		);
		return BudgetOptimizer.detailed(owned, ids, quotes, MeleeFixture.levels(80, strengthLevel, Map.of()), Skill.STRENGTH, true, 1, Boost.NONE, budget, false);
	}

	private static Set<Integer> worn(BudgetOptimizer.Plan plan)
	{
		return plan.result.gear.stream().map(g -> g.entry.id).collect(Collectors.toSet());
	}

	@Test
	public void aHelmAndCapeAreNotReplacedForATenthOfAPercent()
	{
		var found = search(91, 1_000_000);
		var most = found.frontier.get(found.frontier.size() - 1);
		assertTrue("both give the most XP", worn(most).containsAll(Set.of(BLOOD_MOON, MIXED_HIDE)));
		var kit = found.suggested();
		assertTrue(worn(kit).containsAll(Set.of(NEITIZNOT, CLOAK, STRENGTH_AMULET)));
		assertEquals(2_000, kit.cost);
		assertTrue(most.result.xp < kit.result.xp * 1.002);
		assertEquals("each weapon follows the same rule", worn(kit), worn(found.suggestedWeapons().get(0)));
		assertEquals("without a limit it's simply the best", worn(most), worn(search(91, BudgetScale.UNLIMITED).suggested()));
	}

	@Test
	public void noSpendingIsEverForLessThanOnePercent()
	{
		for (int level = 75; level <= 99; level++)
		{
			for (long budget : new long[] { 1, 20_000, 1_000_000, 50_000_000 })
			{
				var found = search(level, budget);
				var kit = found.suggested();
				var most = found.frontier.get(found.frontier.size() - 1);
				var free = found.frontier.get(0);
				assertTrue(level + " at " + budget, most.result.xp < kit.result.xp * BudgetScale.NOTABLE);
				assertTrue(level + " at " + budget, kit.cost == 0 || kit.result.xp >= free.result.xp * BudgetScale.NOTABLE);
			}
		}
	}

	@Test
	public void smallStepsStillAddUp()
	{
		var steps = List.of(new long[] { 0, 1000 }, new long[] { 5, 1006 }, new long[] { 9, 1012 }, new long[] { 20, 1015 });
		assertEquals(1000, BudgetScale.worthBuying(steps, 5, s -> s[0], s -> s[1])[1]);
		assertEquals(1012, BudgetScale.worthBuying(steps, 20, s -> s[0], s -> s[1])[1]);
		assertEquals(1015, BudgetScale.worthBuying(steps, BudgetScale.UNLIMITED, s -> s[0], s -> s[1])[1]);
		assertNull(BudgetScale.worthBuying(List.<long[]>of(), 5, s -> s[0], s -> s[1]));
	}

	@Test
	public void rangedAndMagicFollowTheSameRule()
	{
		var levels = new GearCatalog.Levels(90, 90, 90, 90, 90, 90);
		var prices = Map.of(MIXED_HIDE, 17_859L, 892, 60L, 2503, 7_000L, 853, 500L, 861, 900L, 4089, 9_000L, 4091, 60_000L, 1387, 1_000L);
		for (boolean range : new boolean[] { true, false })
		{
			var found = new StyleQuery(range, levels, Set.of(841, 1381, 892, 556, 558), prices, true, false, PrayerBonuses.NONE, 1, 0, null, true).calculate(1_000_000);
			for (long budget : new long[] { 1_000, 20_000, 1_000_000 })
			{
				var kit = found.suggested(budget).get(0);
				assertTrue(kit.cost <= budget);
				assertTrue(found.best(budget).xp < kit.xp * BudgetScale.NOTABLE);
				assertEquals("one line for each weapon", found.at(budget).size(), found.suggested(budget).size());
			}
		}
	}
}
