/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.data;

import java.util.Locale;

public final class GearItem
{
	private final int id;
	private final String name;
	private final String normalizedName;
	private final String version;
	private final GearSlot slot;
	private final String category;
	private final int speed;
	private final boolean twoHanded;
	private final StatBlock offensive;
	private final StatBlock defensive;
	private final StatBlock bonuses;

	public GearItem(int id, String name, String version, GearSlot slot, String category, int speed, boolean twoHanded,
		StatBlock offensive, StatBlock defensive, StatBlock bonuses)
	{
		this.id = id;
		this.name = name;
		this.normalizedName = name.toLowerCase(Locale.ROOT);
		this.version = version;
		this.slot = slot;
		this.category = category;
		this.speed = speed;
		this.twoHanded = twoHanded;
		this.offensive = offensive;
		this.defensive = defensive;
		this.bonuses = bonuses;
	}

	public int getId() { return id; }
	public String getName() { return name; }
	public String getNormalizedName() { return normalizedName; }
	public String getVersion() { return version; }
	public GearSlot getSlot() { return slot; }
	public String getCategory() { return category; }
	public int getSpeed() { return speed; }
	public boolean isTwoHanded() { return twoHanded; }
	public StatBlock getOffensive() { return offensive; }
	public StatBlock getDefensive() { return defensive; }
	public StatBlock getBonuses() { return bonuses; }
}
