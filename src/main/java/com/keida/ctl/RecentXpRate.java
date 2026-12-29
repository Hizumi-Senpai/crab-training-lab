package com.keida.ctl;

/** Selected-skill XP only. Read-only, monotonic wall-clock, no inferred NPC attribution. */
final class RecentXpRate
{

	static final double HALF_LIFE_SECONDS = 60.0;
	static final double WARMUP_SECONDS = 30.0;
	private static final double K = Math.log(2) / HALF_LIFE_SECONDS;
	private int lastXp = -1;
	private long start, lastGain;
	private long total;
	private double weighted;

	void clear()
	{
		lastXp = -1;
		start = lastGain = total = 0;
		weighted = 0;
	}

	void sample(int xp, long now)
	{
		if (xp < 0)
		{
			throw new IllegalArgumentException("negative XP");
		}
		if (lastXp < 0 || xp < lastXp)
		{
			clear();
			lastXp = xp;
			return;
		}
		int delta = xp - lastXp;
		lastXp = xp;
		if (delta == 0)
		{
			return;
		}
		if (total == 0)
		{
			start = lastGain = now;
		}
		weighted = weighted * decay(now, lastGain) + delta;
		lastGain = now;
		total += delta;
	}

	boolean started()
	{
		return total > 0;
	}

	long gained()
	{
		return total;
	}

	double seconds(long now)
	{
		return started() ? Math.max(0, (now - start) / 1e9) : 0;
	}

	private static double decay(long now, long then)
	{
		return Math.exp(-K * Math.max(0, (now - then) / 1e9));
	}

	double recent(long now)
	{
		double elapsed = seconds(now);
		if (elapsed < WARMUP_SECONDS)
		{
			return Double.NaN;
		}
		return (weighted * decay(now, lastGain) * K * 3600) / -Math.expm1(-K * elapsed);
	}

	double average(long now)
	{
		double elapsed = seconds(now);
		return elapsed < WARMUP_SECONDS ? Double.NaN : (total * 3600.0) / elapsed;
	}
}
