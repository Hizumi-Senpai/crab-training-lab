package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;

public class CollectionAndManualMagicTest
{

	static GearCatalog.Levels lv(int rank, int magic)
	{
		return new GearCatalog.Levels(99, 99, 99, 99, magic, 99, Map.of("collection_rank", rank, "ancient", 1, "kingdom", 1));
	}

	@Test
	public void rankTracksChangingTotalAndDoesNotInferUnknown()
	{
		int[] counts = { 100, 300, 500, 700, 900, 1000, 1100, 1200, 1550 };
		for (int i = 0; i < counts.length; i++)
		{
			assertEquals(i, CollectionRank.rank(counts[i] - 1, 1730));
			assertEquals(i + 1, CollectionRank.rank(counts[i], 1730));
		}
		assertEquals(8, CollectionRank.rank(1550, 1800));
		assertEquals(9, CollectionRank.rank(1600, 1800));
		assertEquals(0, CollectionRank.rank(1000, 0));
		assertEquals(0, CollectionRank.rank(2000, 1730));
		assertEquals(0, CollectionRank.rank(-1, 1730));
	}

	@Test
	public void allNineStavesRequireCurrentRankEvenInFutureBudget()
	{
		for (int i = 1; i <= 9; i++)
		{
			int id = 30595 + 2 * i;
			var e = GearCatalog.ITEMS.get(id);
			assertNotNull(e);
			assertEquals(4, e.ticks);
			assertEquals(3, e.styles.size());
			assertFalse(lv(i - 1, 99).permits(e));
			assertTrue(lv(i, 99).permits(e));
			var g = new CrabOptimizer.Gear(e, 0, 0, 0, 0);
			var locked = BudgetOptimizer.eligibleChoices(List.of(g), Set.of(id), List.of(), lv(i - 1, 99), Long.MAX_VALUE, true);
			var allowed = BudgetOptimizer.eligibleChoices(List.of(g), Set.of(id), List.of(), lv(i, 99), 0, false);
			assertTrue(
				locked
					.getOrDefault(GearCatalog.Slot.WEAPON, List.of())
					.stream()
					.noneMatch(c -> c.gear.entry.id == id)
			);
			assertTrue(
				allowed
					.get(GearCatalog.Slot.WEAPON)
					.stream()
					.anyMatch(c -> c.gear.entry.id == id)
			);
			assertTrue(GearExplanation.requirements(e).contains("collection rank"));
		}
	}
}
