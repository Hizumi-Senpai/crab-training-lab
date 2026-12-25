/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.calc;

import com.bestdps.data.GearItem;
import com.bestdps.data.GearSlot;
import com.bestdps.data.StatBlock;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;

public final class Loadout
{
	private final EnumMap<GearSlot, GearItem> gear = new EnumMap<>(GearSlot.class);
	private final String[] names;
	private final StatBlock offensive;
	private final StatBlock bonuses;

	public Loadout(Map<GearSlot, GearItem> gear)
	{
		this.gear.putAll(gear);
		names = new String[this.gear.size()];
		StatBlock attack = StatBlock.ZERO;
		StatBlock other = StatBlock.ZERO;
		int index = 0;
		for (GearItem item : this.gear.values())
		{
			names[index++] = item.getNormalizedName();
			attack = attack.plus(item.getOffensive());
			other = other.plus(item.getBonuses());
		}
		offensive = attack;
		bonuses = other;
	}

	// Preserve substring semantics without allocating map entries per effect.
	boolean containsName(String marker)
	{
		for (String name : names)
		{
			if (name.contains(marker)) return true;
		}
		return false;
	}

	public GearItem get(GearSlot slot) { return gear.get(slot); }
	public GearItem getWeapon() { return gear.get(GearSlot.WEAPON); }
	Collection<GearItem> items() { return gear.values(); }
	public StatBlock getOffensive() { return offensive; }
	public StatBlock getBonuses() { return bonuses; }
}
