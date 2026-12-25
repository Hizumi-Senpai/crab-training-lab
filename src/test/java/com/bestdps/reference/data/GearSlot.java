/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.reference.data;

import java.util.Locale;

public enum GearSlot
{
	HEAD("head"),
	CAPE("cape"),
	NECK("neck"),
	AMMO("ammo"),
	WEAPON("weapon"),
	BODY("body"),
	SHIELD("shield"),
	LEGS("legs"),
	HANDS("hands"),
	FEET("feet"),
	RING("ring");

	private final String jsonName;

	GearSlot(String jsonName)
	{
		this.jsonName = jsonName;
	}

	public String getJsonName()
	{
		return jsonName;
	}

	public static GearSlot fromJson(String value)
	{
		if (value == null)
		{
			return null;
		}

		String normalized = value.toLowerCase(Locale.ROOT);
		for (GearSlot slot : values())
		{
			if (slot.jsonName.equals(normalized))
			{
				return slot;
			}
		}
		return null;
	}
}
