package com.keida.ctl;

import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import java.util.*;
import java.util.concurrent.*;
import javax.swing.SwingUtilities;
import org.junit.Test;

public class PreloadTest
{

	private static final class Range implements ResultCache.Entry
	{

		public double[][] steps()
		{
			return new double[0][];
		}

		final int size;

		Range(int size)
		{
			this.size = size;
		}

		@Override
		public long envelope()
		{
			return Long.MAX_VALUE;
		}

		@Override
		public int points()
		{
			return size;
		}
	}

	/** A search that records its start and may wait or fail. */
	private static final class Fake implements ResultCache.Query<Range>
	{

		final String name;
		final List<String> log;
		final CountDownLatch gate;
		final boolean fails;

		Fake(String name, List<String> log, CountDownLatch gate, boolean fails)
		{
			this.name = name;
			this.log = log;
			this.gate = gate;
			this.fails = fails;
		}

		Fake(String name, List<String> log)
		{
			this(name, log, null, false);
		}

		@Override
		public boolean purchases()
		{
			return true;
		}

		@Override
		public Range calculate(long budget)
		{
			assertEquals(Long.MAX_VALUE, budget);
			log.add(name);
			if (gate != null)
			{
				try
				{
					gate.await();
				}
				catch (InterruptedException ex)
				{
					throw new CancellationException();
				}
			}
			if (fails)
			{
				throw new IllegalStateException("too large");
			}
			return new Range(10);
		}

		@Override
		public boolean equals(Object o)
		{
			return o instanceof Fake && ((Fake) o).name.equals(name);
		}

		@Override
		public int hashCode()
		{
			return name.hashCode();
		}
	}

	private static void edt(Runnable r) throws Exception
	{
		SwingUtilities.invokeAndWait(r);
	}

	private static void until(Callable<Boolean> done) throws Exception
	{
		for (int i = 0; i < 500; i++)
		{
			boolean[] ok = { false };
			edt(() ->
			{
				try
				{
					ok[0] = done.call();
				}
				catch (Exception e)
				{
					throw new AssertionError(e);
				}
			});
			if (ok[0])
			{
				return;
			}
			Thread.sleep(10);
		}
		fail("timed out");
	}

	private final List<String> log = new CopyOnWriteArrayList<>();
	private final List<ResultCache.Query<?>> wanted = new ArrayList<>();

	@Test(timeout = 20000)
	public void loadsInOrderSkipsFailuresAndNeverRepeats() throws Exception
	{
		// Room for two of the four results: the other results may push them out.
		var cache = new ResultCache(10, 20);
		int[] ready = { 0 };
		wanted.addAll(List.of(new Fake("a", log), new Fake("b", log, null, true), new Fake("c", log), new Fake("d", log)));
		var preload = new Preload(cache, () -> true, () -> wanted, () -> ready[0]++);
		edt(preload::next);
		until(() -> ready[0] == 4 && !preload.active());
		assertEquals(List.of("a", "b", "c", "d"), log);
		for (int i = 0; i < 3; i++)
		{
			edt(preload::next);
		}
		assertFalse(preload.active());
		assertEquals(4, log.size());
		assertTrue(cache.weight() <= 20);
		edt(preload::stop);
	}

	@Test(timeout = 20000)
	public void newChoiceGoesFirstAndInterruptedSearchIsFinishedLater() throws Exception
	{
		var cache = new ResultCache(10, 100);
		var gate = new CountDownLatch(1);
		wanted.addAll(List.of(new Fake("slow", log, gate, false)));
		var preload = new Preload(cache, () -> true, () -> wanted, () -> {});
		edt(preload::next);
		until(() -> log.size() == 1);
		edt(preload::next);
		assertEquals("unchanged choice keeps running", 1, log.size());
		edt(() ->
		{
			wanted.add(0, new Fake("chosen", log));
			gate.countDown();
			preload.next();
		});
		until(() -> cache.size() == 2 && !preload.active());
		assertEquals(List.of("slow", "chosen", "slow"), log);
		edt(preload::stop);
	}

	@Test(timeout = 20000)
	public void doesNothingWhileHidden() throws Exception
	{
		var cache = new ResultCache(10, 100);
		boolean[] visible = { false };
		wanted.add(new Fake("a", log));
		var preload = new Preload(cache, () -> visible[0], () -> wanted, () -> {});
		edt(preload::next);
		assertTrue(log.isEmpty());
		edt(() ->
		{
			visible[0] = true;
			preload.refresh();
		});
		until(() -> cache.size() == 1);
		edt(preload::stop);
	}

	/** Only items the search looks at may be left out of the comparison of two inventories. */
	@Test(timeout = 60000)
	public void countedItemsIncludeEveryOwnedItemTheSearchReads()
	{
		var read = new HashSet<Integer>();
		var g = new Random(4);
		var prices = new HashMap<Integer, Long>();
		for (int id : OtherStyleOptimizer.ITEMS.keySet())
		{
			prices.put(id, (long) Math.exp(6 + g.nextDouble() * 14));
		}
		for (int id : OtherStyleOptimizer.SUPPLIES)
		{
			prices.put(id, 100L);
		}
		for (int id : List.of(31088, 31111, 13239, 13237, 13235, 31106, 19544, 23956, 25859, 23959, 31115, 20716))
		{
			prices.put(id, 1000L);
		}
		var extra = new HashMap<String, Integer>(Map.of(CraftingLedger.ACTIVE, 1, "crafting", 99, "smithing", 99, "runecraft", 99, "ancient", 1));
		for (var i : OtherStyleOptimizer.ITEMS.values())
		{
			for (String k : i.extra.keySet())
			{
				extra.put(k, 99);
			}
		}
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, extra);
		var owned = new HashSet<Integer>(Set.of(31109, 20716, 31088));
		for (int id : OtherStyleOptimizer.ITEMS.keySet())
		{
			if (g.nextInt(12) == 0)
			{
				owned.add(id);
			}
		}
		var watched = new AbstractSet<Integer>()
		{
			@Override
			public boolean contains(Object id)
			{
				read.add((Integer) id);
				return owned.contains(id);
			}

			@Override
			public Iterator<Integer> iterator()
			{
				return owned.iterator();
			}

			@Override
			public int size()
			{
				return owned.size();
			}
		};
		for (boolean range : new boolean[] { true, false })
		{
			for (long budget : new long[] { 0, Long.MAX_VALUE })
			{
				OtherStyleOptimizer.frontier(range, lv, watched, prices, budget, false, PrayerBonuses.NONE, .9, 0, null, budget > 0, new XpSearchGuard());
			}
		}
		assertTrue(read.size() > 100);
		assertEquals(read, StyleQuery.counted(read));
		int prayerPotion = 2434;
		assertTrue(StyleQuery.counted(Set.of(prayerPotion)).isEmpty());
	}

	@Test
	public void spareMaterialsAreNotAChange()
	{
		var many = Map.of(565, 40_000, 560, 900, CraftingLedger.TEARS, 60_000, CraftingLedger.SHARDS, 5_000, 21820, 9_000);
		var fewer = new HashMap<>(many);
		fewer.replaceAll((id, qty) -> qty - 1);
		assertEquals(CraftingLedger.useful(many), CraftingLedger.useful(fewer));
		assertNotEquals(CraftingLedger.useful(Map.of(565, 199)), CraftingLedger.useful(Map.of(565, 198)));
		// Largest amounts any supported recipe asks for in one kit.
		assertTrue(CraftingLedger.useful(many).get(565) >= 200);
		assertTrue(CraftingLedger.useful(many).get(CraftingLedger.TEARS) >= CraftingFacts.tears(7) + CraftingFacts.GLOVE_TEARS + 1);
		assertTrue(CraftingLedger.useful(many).get(21820) >= 1001);
		int shards = 1;
		for (var recipe : CraftingFacts.Crystal.values())
		{
			shards += recipe.baseShards + recipe.fee;
		}
		assertTrue(CraftingLedger.useful(many).get(CraftingLedger.SHARDS) >= shards);
	}
}
