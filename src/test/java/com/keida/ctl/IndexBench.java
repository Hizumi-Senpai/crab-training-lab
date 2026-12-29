package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;

import com.bestdps.data.GearSlot;
import java.lang.management.ManagementFactory;
import java.util.*;

/** Compare every slot over the same profiles after 100 paired warmups. */
final class IndexBench
{

	static int lookup(boolean indexed)
	{
		int count = 0;
		for (boolean r : new boolean[] { true, false })
		{
			for (var slot : GearSlot.values())
			{
				for (var i : indexed ? StyleIndex.of(r).slot(slot) : ITEMS.values())
				{
					if (i.gear.getSlot() == slot && i.eligible(XpBenchmark.MAX, r))
					{
						count++;
					}
				}
				if (!indexed && r)
				{
					for (var i : THROWN.values())
					{
						if (i.gear.getSlot() == slot && i.eligible(XpBenchmark.MAX, r))
						{
							count++;
						}
					}
				}
			}
		}
		return count;
	}

	public static void main(String[] args)
	{
		var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
		System.out.println(ITEMS.size() + THROWN.size());
		long bytes = bean.getThreadAllocatedBytes(Thread.currentThread().getId()),
			start = System.nanoTime();
		var index = StyleIndex.RANGED;
		System.out.printf(
			"index build %.3f ms allocated %d%n",
			(System.nanoTime() - start) / 1e6,
			bean.getThreadAllocatedBytes(Thread.currentThread().getId()) - bytes
		);
		for (int i = 0; i < 100; i++)
		{
			if (lookup(false) != lookup(true))
			{
				throw new AssertionError();
			}
		}
		for (boolean mode : new boolean[] { false, true })
		{
			long[] runs = new long[300];
			int rows = 0;
			for (int i = 0; i < runs.length; i++)
			{
				start = System.nanoTime();
				rows = lookup(mode);
				runs[i] = System.nanoTime() - start;
			}
			Arrays.sort(runs);
			System.out.printf("index %s rows=%d p50/p95_us %.2f %.2f%n", mode, rows, runs[149] / 1e3, runs[284] / 1e3);
		}
	}
}
