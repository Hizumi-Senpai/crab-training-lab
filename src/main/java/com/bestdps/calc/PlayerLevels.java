/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.calc;

/** Combat levels, already boosted, that change damage or accuracy. */
public final class PlayerLevels
{
	private final int attack;
	private final int strength;
	private final int ranged;
	private final int magic;

	public PlayerLevels(int attack, int strength, int ranged, int magic)
	{
		this.attack = clamp(attack);
		this.strength = clamp(strength);
		this.ranged = clamp(ranged);
		this.magic = clamp(magic);
	}

	private static int clamp(int value)
	{
		return Math.max(1, Math.min(126, value));
	}

	public int getAttack() { return attack; }
	public int getStrength() { return strength; }
	public int getRanged() { return ranged; }
	public int getMagic() { return magic; }
}
