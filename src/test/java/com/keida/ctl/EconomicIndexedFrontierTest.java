package com.keida.ctl;

import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class EconomicIndexedFrontierTest
{

	static final class P
	{

		double x, u, s;
		long c;

		P(double x, long c, double u, double s)
		{
			this.x = x;
			this.c = c;
			this.u = u;
			this.s = s;
		}

		boolean covers(P b)
		{
			boolean known = Double.isFinite(u) && Double.isFinite(b.u);
			return (known || (Double.isNaN(u) && Double.isNaN(b.u))) && x >= b.x && c <= b.c && (!known || u <= b.u) && s >= b.s;
		}
	}

	@Test
	public void indexMatchesSequentialReferenceIncludingUnknownAndTies()
	{
		var f = new EconomicFrontier<P>(p -> p.x, p -> p.c, p -> p.u, p -> p.s);
		var ref = new ArrayList<P>();
		var rnd = new Random(9816);
		for (int i = 0; i < 5000; i++)
		{
			var p = new P(
				rnd.nextInt(100),
				rnd.nextInt(500),
				i % 7 == 0 ? Double.NaN : i % 29 == 0 ? Double.POSITIVE_INFINITY : rnd.nextInt(100),
				i % 43 == 0 ? Double.NaN : i % 31 == 0 ? Double.POSITIVE_INFINITY : rnd.nextInt(30)
			);
			boolean covered = ref.stream().anyMatch(q -> q.covers(p));
			assertEquals(covered, f.covered(p.x, p.c, p.u, p.s));
			if (!covered)
			{
				ref.removeIf(p::covers);
				ref.add(p);
			}
			f.add(p);
			assertEquals(ref, f.options());
		}
	}

	@Test
	public void bandBoundsMatchExactWitnessesAcrossCapitalScales()
	{
		var f = new EconomicFrontier<P>(p -> p.x, p -> p.c, p -> p.u, p -> p.s);
		var ref = new ArrayList<P>();
		var rnd = new Random(61943);
		for (int i = 0; i < 7000; i++)
		{
			long c = i % 17 == 0 ? Long.MAX_VALUE : i % 19 == 0 ? 0 : i % 23 == 0 ? -1 : (long) rnd.nextInt(512) << rnd.nextInt(54);
			double x = i % 53 == 0 ? Double.NaN : i % 47 == 0 ? Double.POSITIVE_INFINITY : rnd.nextInt(1000);
			double s = i % 31 == 0 ? Double.NaN : i % 29 == 0 ? Double.POSITIVE_INFINITY : rnd.nextInt(100);
			double u = i % 7 == 0 ? Double.NaN : i % 37 == 0 ? Double.NEGATIVE_INFINITY : rnd.nextInt(1000);
			var p = new P(x, c, u, s);
			boolean covered = ref.stream().anyMatch(q -> q.covers(p));
			assertEquals(covered, f.covered(p.x, p.c, p.u, p.s));
			if (!covered)
			{
				ref.removeIf(p::covers);
				ref.add(p);
			}
			f.add(p);
			assertEquals(ref, f.options());
		}
	}
}
