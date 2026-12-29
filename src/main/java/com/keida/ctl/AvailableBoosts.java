package com.keida.ctl;

import static com.keida.ctl.CrabOptimizer.Boost;

/** Standard spellbook melee prayer eligibility, separate from equipment gates. */
final class AvailableBoosts
{

	static Boost prayer(int prayer, int defence, int attack, int strength, boolean waves, boolean zeal, boolean members)
	{
		if (members && waves)
		{
			if (zeal && prayer >= 84 && defence >= 70 && attack >= 75 && strength >= 75)
			{
				return Boost.ZEAL;
			}
			if (prayer >= 70 && defence >= 70)
			{
				return Boost.PIETY;
			}
			if (prayer >= 60 && defence >= 65)
			{
				return Boost.CHIVALRY;
			}
		}
		if (prayer >= 34)
		{
			return Boost.PRAYERS;
		}
		if (prayer >= 31)
		{
			return Boost.MIXED_HIGH;
		}
		if (prayer >= 16)
		{
			return Boost.MID;
		}
		if (prayer >= 13)
		{
			return Boost.MIXED_LOW;
		}
		if (prayer >= 7)
		{
			return Boost.BASIC;
		}
		if (prayer >= 4)
		{
			return Boost.BURST;
		}
		return Boost.NONE;
	}
}
