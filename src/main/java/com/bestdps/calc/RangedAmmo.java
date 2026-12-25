/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.calc;

import com.bestdps.data.GearItem;
import com.bestdps.data.Tables;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Which projectiles each weapon can fire, from ranged-ammo.tsv. */
public final class RangedAmmo
{
	private static final Map<Integer, Set<Integer>> PROJECTILES = new HashMap<>();

	static
	{
		for (String[] row : Tables.rows("ranged-ammo.tsv"))
		{
			Set<Integer> ammo = new HashSet<>();
			for (String id : row[1].split(",")) ammo.add(Integer.valueOf(id));
			for (String id : row[0].split(",")) PROJECTILES.put(Integer.valueOf(id), ammo);
		}
	}

	private RangedAmmo() { }

	/** A weapon without ammunition may still have a passive item, or ice arrows, in the ammo slot. */
	public static boolean compatible(GearItem ammo, GearItem weapon)
	{
		if (PROJECTILES.containsKey(weapon.getId())) return strengthApplies(ammo, weapon);
		return ammo == null || ammo.getId() == 78
			|| ammo.getBonuses().getRangedStrength() <= 0 && ammo.getOffensive().getRanged() <= 0;
	}

	public static boolean strengthApplies(GearItem ammo, GearItem weapon)
	{
		return ammo != null && weapon != null && PROJECTILES.getOrDefault(weapon.getId(), Set.of()).contains(ammo.getId());
	}
}
