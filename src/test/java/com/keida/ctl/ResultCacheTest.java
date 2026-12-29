package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import java.util.*;
import java.util.concurrent.CancellationException;
import org.junit.Test;

public class ResultCacheTest
{

	private static StyleQuery key(int change)
	{
		var lv = new GearCatalog.Levels(
			change == 1 ? 98 : 99,
			change == 2 ? 98 : 99,
			change == 3 ? 98 : 99,
			change == 4 ? 98 : 99,
			change == 5 ? 98 : 99,
			change == 6 ? 98 : 99,
			Map.of(
				"ancient",
				change == 7 ? 1 : 0,
				CraftingLedger.key(31111),
				change == 8 ? 1 : 0,
				"ctl_god_charge",
				change == 9 ? 1 : 0,
				"ctl_quiver_recovery",
				change == 10 ? 80 : 0
			)
		);
		return new StyleQuery(
			change != 11,
			lv,
			Set.of(change == 12 ? 841 : 861),
			Map.of(892, change == 13 ? 2L : 1L),
			change != 14,
			change == 15,
			new PrayerBonuses(1, 1, change == 16 ? 1.1 : 1, change == 17 ? 1.1 : 1, change == 18 ? 1.1 : 1, change == 19 ? 4 : 0),
			change == 20 ? 1 : .9,
			change == 21 ? 882 : 892,
			change == 22 ? Spell.BOLT : null,
			change == 23
		);
	}

	@Test
	public void invalidateEveryModeledInputAndClearOnReset()
	{
		var cache = new ResultCache();
		var q = key(0);
		var f = q.calculate(100);
		cache.remember(q, f);
		assertSame(f, cache.lookup(key(0), 1));
		assertNull(cache.lookup(q, 0));
		assertNull(cache.lookup(q, 101));
		for (int i = 1; i <= 23; i++)
		{
			assertNotEquals("field " + i, q, key(i));
		}
		cache.clear();
		assertNull(cache.lookup(q, 10));
		assertEquals(0, cache.weight());
	}

	@Test
	public void hashCollisionAndMutableInputs()
	{
		var owned = new HashSet<>(Set.of(861));
		var prices = new HashMap<>(Map.of(892, 1L));
		var q = new StyleQuery(true, XpBenchmark.MAX, owned, prices, true, false, PrayerBonuses.NONE, .9, 892, null, false);
		// Equal Map hash (892 XOR 1 == 893 XOR 0), unequal semantic input.
		var other = new StyleQuery(true, XpBenchmark.MAX, owned, Map.of(893, 0L), true, false, PrayerBonuses.NONE, .9, 892, null, false);
		assertEquals(q.hashCode(), other.hashCode());
		assertNotEquals(q, other);
		var cache = new ResultCache();
		owned.clear();
		prices.clear();
		cache.remember(q, q.calculate(20));
		assertNull(cache.lookup(other, 20));
		assertNotNull(cache.lookup(q, 20).best(20));
	}

	@Test
	public void evictionAndNoPartialEntry()
	{
		var a = key(0);
		var b = key(1);
		var c = key(2);
		var cache = new ResultCache(2, 100);
		cache.remember(a, a.calculate(10));
		cache.remember(b, b.calculate(10));
		cache.lookup(a, 5);
		cache.remember(c, c.calculate(10));
		assertNull(cache.lookup(b, 5));
		assertEquals(2, cache.size());
		var tiny = new ResultCache(1, 0);
		tiny.remember(a, a.calculate(10));
		assertEquals(0, tiny.size());
		Thread.currentThread().interrupt();
		try
		{
			assertThrows(CancellationException.class, () -> cache.remember(b, b.calculate(10)));
		}
		finally
		{
			Thread.interrupted();
		}
		assertNull(cache.lookup(b, 1));
	}
}
