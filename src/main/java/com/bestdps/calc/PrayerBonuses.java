/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.calc;

/** Prayer multipliers; Magic damage is a percentage. */
public final class PrayerBonuses
{
	public static final PrayerBonuses NONE = new PrayerBonuses(1.0, 1.0, 1.0, 1.0, 1.0, 0.0);
	private final double meleeAccuracy;
	private final double meleeStrength;
	private final double rangedAccuracy;
	private final double rangedStrength;
	private final double magicAccuracy;
	private final double magicDamagePercent;

	public PrayerBonuses(double meleeAccuracy, double meleeStrength, double rangedAccuracy, double rangedStrength, double magicAccuracy, double magicDamagePercent)
	{
		this.meleeAccuracy = meleeAccuracy;
		this.meleeStrength = meleeStrength;
		this.rangedAccuracy = rangedAccuracy;
		this.rangedStrength = rangedStrength;
		this.magicAccuracy = magicAccuracy;
		this.magicDamagePercent = magicDamagePercent;
	}

	public double getMeleeAccuracy() { return meleeAccuracy; }
	public double getMeleeStrength() { return meleeStrength; }
	public double getRangedAccuracy() { return rangedAccuracy; }
	public double getRangedStrength() { return rangedStrength; }
	public double getMagicAccuracy() { return magicAccuracy; }
	public double getMagicDamagePercent() { return magicDamagePercent; }
}
