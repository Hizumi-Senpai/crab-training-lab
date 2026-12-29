/* Derived from Best DPS by Noid (2026), BSD-2-Clause. See META-INF/licenses/best-dps.txt. */
package com.bestdps.calc;

import com.bestdps.data.SpellStats;

/** One player's state against Gemstone Crab. A null spell means the weapon's own attack. */
public final class AttackRequest
{
	final PlayerLevels levels;
	final PrayerBonuses prayers;
	final SpellStats spell;
	final CombatContext context;

	public AttackRequest(PlayerLevels levels, PrayerBonuses prayers, SpellStats spell, CombatContext context)
	{
		this.levels = levels;
		this.prayers = prayers == null ? PrayerBonuses.NONE : prayers;
		this.spell = spell;
		this.context = context;
	}
}
