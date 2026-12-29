/* Derived from Best DPS by Noid (2026), BSD-2-Clause. See META-INF/licenses/best-dps.txt. */
package com.bestdps.calc;

/** Combat rolls against a non-negative defence roll. Negative attack rolls never hit. */
public final class RollMath
{
	static final double SECONDS_PER_TICK = 0.6;

	private RollMath() { }

	public static double normalAccuracy(long attackRoll, long defenceRoll)
	{
		double atk = Math.max(0, attackRoll);
		double def = defenceRoll;
		return atk > def ? 1.0 - ((def + 2.0) / (2.0 * (atk + 1.0))) : atk / (2.0 * (def + 1.0));
	}

	public static double fangAccuracy(long attackRoll, long defenceRoll)
	{
		double atk = Math.max(0, attackRoll);
		double def = defenceRoll;
		return atk > def
			? 1.0 - (def + 2.0) * (2.0 * def + 3.0) / (atk + 1.0) / (atk + 1.0) / 6.0
			: atk * (4.0 * atk + 5.0) / 6.0 / (atk + 1.0) / (def + 1.0);
	}

	public static int effectiveLevel(int level, double prayer, int stanceBonus)
	{
		return prayerLevel(level, prayer) + stanceBonus + 8;
	}

	/** Combat prayers use whole percentage points; avoid 100 * 1.15 rounding to 114. */
	public static int prayerLevel(int level, double prayer)
	{
		return (int) Math.floorDiv(level * Math.round(prayer * 100), 100);
	}

	/** Burst of Strength and Sharp Eye grant at least one damage level below level 20. */
	public static int effectiveDamageLevel(int level, double prayer, int stanceBonus)
	{
		int boosted = prayer == 1.05 && level < 20 ? level + 1 : prayerLevel(level, prayer);
		return boosted + stanceBonus + 8;
	}

	public static int maxHitFromEffective(int effectiveLevel, int strengthBonus)
	{
		return Math.max(0, (int) Math.floor((effectiveLevel * (strengthBonus + 64.0) + 320.0) / 640.0));
	}

	public static long attackRoll(int effectiveLevel, int attackBonus)
	{
		return (long) effectiveLevel * (attackBonus + 64L);
	}

	/** Average damage when every successful hit deals at least the minimum. */
	public static double expectedHit(double accuracy, int minHit, int maxHit, int minimumSuccessfulHit)
	{
		if (maxHit <= 0 || accuracy <= 0.0) return 0.0;
		int low = Math.max(0, Math.min(minHit, maxHit));
		double plateau = Math.max(0, Math.min(maxHit, minimumSuccessfulHit - 1) - low + 1);
		int start = Math.max(low, minimumSuccessfulHit);
		double count = Math.max(0, maxHit - start + 1);
		double sum = plateau * minimumSuccessfulHit + count * ((start + (double) maxHit) / 2.0);
		return accuracy * sum / (maxHit - low + 1.0);
	}
}
