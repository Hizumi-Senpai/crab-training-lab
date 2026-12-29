package com.keida.ctl;

import java.util.Set;

/** Assumes full prayer at the start and no wasted restore. */
final class PrayerSupply
{

	private static final Set<Integer> BOOSTERS = Set.of(9759, 9760, 13342, 13202, 25252, 26764);

	private PrayerSupply() {}

	static boolean equippedBoost(int id)
	{
		return BOOSTERS.contains(id);
	}

	static boolean inventoryBoost(Set<Integer> ids)
	{
		return ids.contains(6714) || ids.contains(9759) || ids.contains(9760) || ids.contains(13342) || ids.contains(13280);
	}

	static int pointsPerDose(int level, boolean boost)
	{
		if (level < 1 || level > 99)
		{
			throw new IllegalArgumentException("base Prayer level");
		}
		return 7 + (level * (boost ? 27 : 25)) / 100;
	}

	static double dosesPerHour(int level, int drain, int bonus, boolean boost)
	{
		if (drain == 0)
		{
			return 0;
		}
		if (level < 1 || level > 99)
		{
			return Double.NaN;
		}
		return PrayerSustain.pointsPerHour(drain, bonus) / Math.min(level, pointsPerDose(level, boost));
	}

	static double gpPerHour(long price, int level, int drain, int bonus, boolean boost)
	{
		return TrainingUpkeep.doses(price, dosesPerHour(level, drain, bonus, boost));
	}

	static int styleDrain(boolean range, com.bestdps.calc.PrayerBonuses prayers)
	{
		double mult = range ? prayers.getRangedAccuracy() : prayers.getMagicAccuracy();
		return mult >= 1.20 ? 24 : PrayerSustain.effect(mult);
	}
}
