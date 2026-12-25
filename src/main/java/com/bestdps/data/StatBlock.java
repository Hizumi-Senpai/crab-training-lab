/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.data;

public final class StatBlock
{
	public static final StatBlock ZERO = new StatBlock(0, 0, 0, 0, 0, 0, 0, 0, 0);
	private final int stab;
	private final int slash;
	private final int crush;
	private final int magic;
	private final int ranged;
	private final int strength;
	private final int rangedStrength;
	private final int magicDamage;
	private final int prayer;

	public StatBlock(int stab, int slash, int crush, int magic, int ranged, int strength, int rangedStrength, int magicDamage, int prayer)
	{
		this.stab = stab;
		this.slash = slash;
		this.crush = crush;
		this.magic = magic;
		this.ranged = ranged;
		this.strength = strength;
		this.rangedStrength = rangedStrength;
		this.magicDamage = magicDamage;
		this.prayer = prayer;
	}

	public StatBlock plus(StatBlock o)
	{
		return new StatBlock(stab + o.stab, slash + o.slash, crush + o.crush, magic + o.magic, ranged + o.ranged,
			strength + o.strength, rangedStrength + o.rangedStrength, magicDamage + o.magicDamage, prayer + o.prayer);
	}

	public int getStab() { return stab; }
	public int getSlash() { return slash; }
	public int getCrush() { return crush; }
	public int getMagic() { return magic; }
	public int getRanged() { return ranged; }
	public int getStrength() { return strength; }
	public int getRangedStrength() { return rangedStrength; }
	public int getMagicDamage() { return magicDamage; }
	public int getPrayer() { return prayer; }
}
