package com.keida.ctl;

import java.util.*;
import java.util.function.*;

/** Shared completed-kit Pareto frontier. Flat primitive capital bands; same
 * dominance, unknown-cost separation and insertion-order ties as before.
 * Not thread-safe: covered() reorders entries. Unknown upkeep never dominates known. */
final class EconomicFrontier<T>
{

	private static final class Band
	{

		final long key;
		long[] cap = new long[16];
		double[] xp = new double[16],
			up = new double[16],
			su = new double[16];
		Object[] val = new Object[16];
		int n;
		double maxXp = Double.NEGATIVE_INFINITY,
			maxSustain = Double.NEGATIVE_INFINITY,
			minUpkeep = Double.POSITIVE_INFINITY;
		double minXp = Double.POSITIVE_INFINITY,
			minSustain = Double.POSITIVE_INFINITY,
			maxUpkeep = Double.NEGATIVE_INFINITY;

		Band(long key)
		{
			this.key = key;
		}

		void add(Object v, double x, long c, double u, double s)
		{
			if (n == cap.length)
			{
				int m = n * 2;
				cap = Arrays.copyOf(cap, m);
				xp = Arrays.copyOf(xp, m);
				up = Arrays.copyOf(up, m);
				su = Arrays.copyOf(su, m);
				val = Arrays.copyOf(val, m);
			}
			cap[n] = c;
			xp[n] = x;
			up[n] = u;
			su[n] = s;
			val[n++] = v;
			if (!Double.isNaN(x) && !Double.isNaN(s))
			{
				maxXp = Math.max(maxXp, x);
				minXp = Math.min(minXp, x);
				maxSustain = Math.max(maxSustain, s);
				minSustain = Math.min(minSustain, s);
				if (Double.isFinite(u))
				{
					minUpkeep = Math.min(minUpkeep, u);
					maxUpkeep = Math.max(maxUpkeep, u);
				}
			}
		}

		void remove(int i)
		{
			n--;
			cap[i] = cap[n];
			xp[i] = xp[n];
			up[i] = up[n];
			su[i] = su[n];
			val[i] = val[n];
			val[n] = null;
		}

		void promote(int i)
		{
			if (i == 0)
			{
				return;
			}
			int j = i / 2;
			long c = cap[i];
			cap[i] = cap[j];
			cap[j] = c;
			double d = xp[i];
			xp[i] = xp[j];
			xp[j] = d;
			d = up[i];
			up[i] = up[j];
			up[j] = d;
			d = su[i];
			su[i] = su[j];
			su[j] = d;
			Object o = val[i];
			val[i] = val[j];
			val[j] = o;
		}
	}

	private static final class Index
	{

		Band[] bands = new Band[16];
		int n;

		int floor(long key)
		{
			int lo = 0,
				hi = n - 1;
			while (lo <= hi)
			{
				int m = (lo + hi) >>> 1;
				if (bands[m].key <= key)
				{
					lo = m + 1;
				}
				else
				{
					hi = m - 1;
				}
			}
			return hi;
		}

		Band get(long key)
		{
			int i = floor(key);
			if (i >= 0 && bands[i].key == key)
			{
				return bands[i];
			}
			if (n == bands.length)
			{
				bands = Arrays.copyOf(bands, n * 2);
			}
			System.arraycopy(bands, i + 1, bands, i + 2, n - i - 1);
			n++;
			return (bands[i + 1] = new Band(key));
		}

		void drop(int i)
		{
			System.arraycopy(bands, i + 1, bands, i, n - i - 1);
			bands[--n] = null;
		}
	}

	private static long band(long c)
	{
		if (c <= 0)
		{
			return c;
		}
		long step = Math.max(1, Long.highestOneBit(c) >>> 4);
		return c & -step;
	}

	// Insertion order is the published tie order.
	private static final class Entry<T>
	{

		final T value;
		final long seq;

		Entry(T v, long s)
		{
			value = v;
			seq = s;
		}
	}

	private long seq;
	private int size;
	private final Index known = new Index(),
		unknown = new Index(),
		other = new Index();
	private final ToDoubleFunction<T> xp, upkeep, sustain;
	private final ToLongFunction<T> capital;

	EconomicFrontier(ToDoubleFunction<T> xp, ToLongFunction<T> capital, ToDoubleFunction<T> upkeep, ToDoubleFunction<T> sustain)
	{
		this.xp = xp;
		this.capital = capital;
		this.upkeep = upkeep;
		this.sustain = sustain;
	}

	private Index index(double u)
	{
		return Double.isFinite(u) ? known : Double.isNaN(u) ? unknown : other;
	}

	boolean covered(double x, long c, double u, double s)
	{
		if (Double.isNaN(x) || Double.isNaN(s) || (!Double.isFinite(u) && !Double.isNaN(u)))
		{
			return false;
		}
		boolean nan = Double.isNaN(u);
		var idx = index(u);
		for (int b = idx.floor(band(c)); b >= 0; b--)
		{
			var k = idx.bands[b];
			if (!(k.maxXp >= x && k.maxSustain >= s && (nan || k.minUpkeep <= u)))
			{
				continue;
			}
			var kx = k.xp;
			var ks = k.su;
			var ku = k.up;
			var kc = k.cap;
			for (int i = 0, n = k.n; i < n; i++)
			{
				if (kx[i] >= x && kc[i] <= c && ks[i] >= s && (nan || ku[i] <= u))
				{
					k.promote(i);
					return true;
				}
			}
		}
		return false;
	}

	void add(T candidate)
	{
		double x = xp.applyAsDouble(candidate),
			u = upkeep.applyAsDouble(candidate),
			s = sustain.applyAsDouble(candidate);
		long c = capital.applyAsLong(candidate);
		if (covered(x, c, u, s))
		{
			return;
		}
		var idx = index(u);
		boolean nan = Double.isNaN(u);
		if (!Double.isNaN(x) && !Double.isNaN(s) && (Double.isFinite(u) || nan))
		{
			int first = idx.floor(band(c));
			if (first < 0 || idx.bands[first].key < band(c))
			{
				first++;
			}
			for (int b = idx.n - 1; b >= first; b--)
			{
				var k = idx.bands[b];
				if (!(k.minXp <= x && k.minSustain <= s && (nan || k.maxUpkeep >= u)))
				{
					continue;
				}
				for (int i = k.n - 1; i >= 0; i--)
				{
					if (x >= k.xp[i] && c <= k.cap[i] && s >= k.su[i] && (nan || u <= k.up[i]))
					{
						k.remove(i);
						size--;
					}
				}
				if (k.n == 0)
				{
					idx.drop(b);
				}
			}
		}
		idx.get(band(c)).add(new Entry<>(candidate, seq++), x, c, u, s);
		size++;
	}

	int size()
	{
		return size;
	}

	@SuppressWarnings("unchecked")
	List<T> options()
	{
		var all = new ArrayList<Entry<T>>(size);
		for (var idx : List.of(known, unknown, other))
		{
			for (int b = 0; b < idx.n; b++)
			{
				for (int i = 0; i < idx.bands[b].n; i++)
				{
					all.add((Entry<T>) idx.bands[b].val[i]);
				}
			}
		}
		all.sort(Comparator.comparingLong(e -> e.seq));
		var out = new ArrayList<T>(size);
		for (var e : all)
		{
			out.add(e.value);
		}
		return List.copyOf(out);
	}

	static <T> Optional<T> best(List<T> options, TrainingEconomics.Order order, ToDoubleFunction<T> xp, ToLongFunction<T> capital, ToDoubleFunction<T> upkeep)
	{
		var known = new ArrayList<>(options);
		if (order != TrainingEconomics.Order.XP)
		{
			known.removeIf(o -> !Double.isFinite(upkeep.applyAsDouble(o)));
		}
		return TrainingEconomics.order(known, order, xp, capital, upkeep).stream().findFirst();
	}
}
