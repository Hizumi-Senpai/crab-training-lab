/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.reference.calc;

import com.bestdps.reference.data.GearItem;
import com.bestdps.reference.data.GearSlot;
import com.bestdps.reference.data.StatBlock;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

public final class Loadout
{
	private final EnumMap<GearSlot, GearItem> gear;
	private final String[] names;
	private final StatBlock offensive;
	private final StatBlock bonuses;
	private final int cost;

	public Loadout(Map<GearSlot, GearItem> gear)
	{
		this.gear = new EnumMap<>(GearSlot.class);
		this.gear.putAll(gear);

		int[] offensiveTotal = new int[9];
		int[] bonusTotal = new int[9];
		long totalCost = 0;
		names = new String[this.gear.size()];
		int index = 0;
		for (GearItem item : this.gear.values())
		{
			if (item == null)
			{
				continue;
			}
			names[index++] = item.getNormalizedName();
			add(offensiveTotal, item.getOffensive());
			add(bonusTotal, item.getBonuses());
			totalCost += item.getPriceOrZero();
		}
		this.offensive = stats(offensiveTotal);
		this.bonuses = stats(bonusTotal);
		this.cost = (int) Math.min(Integer.MAX_VALUE, totalCost);
	}

	private static void add(int[] total, StatBlock item)
	{
		total[0] += item.getStab();
		total[1] += item.getSlash();
		total[2] += item.getCrush();
		total[3] += item.getMagic();
		total[4] += item.getRanged();
		total[5] += item.getStrength();
		total[6] += item.getRangedStrength();
		total[7] += item.getMagicDamage();
		total[8] += item.getPrayer();
	}

	private static StatBlock stats(int[] total)
	{
		return new StatBlock(total[0], total[1], total[2], total[3], total[4], total[5], total[6], total[7], total[8]);
	}

	// Preserve substring semantics without allocating map entries per effect.
	boolean containsName(String marker)
	{
		for (String name : names)
		{
			if (name != null && name.contains(marker)) return true;
		}
		return false;
	}

	public GearItem get(GearSlot slot)
	{
		return gear.get(slot);
	}

	public GearItem getWeapon()
	{
		return gear.get(GearSlot.WEAPON);
	}

	public Map<GearSlot, GearItem> getGear()
	{
		return Collections.unmodifiableMap(gear);
	}

	public StatBlock getOffensive()
	{
		return offensive;
	}

	public StatBlock getBonuses()
	{
		return bonuses;
	}

	public int getCost()
	{
		return cost;
	}
}
