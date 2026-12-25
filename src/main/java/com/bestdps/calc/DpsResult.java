/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.calc;

public final class DpsResult
{
	private final double dps;
	private final double accuracy;
	private final double expectedHit;
	private final int maxHit;
	private final int attackSpeed;
	private final String attackType;
	private final long attackRoll;
	private final String spellName;

	DpsResult(double dps, double accuracy, double expectedHit, int maxHit, int attackSpeed, String attackType, long attackRoll, String spellName)
	{
		this.dps = dps;
		this.accuracy = accuracy;
		this.expectedHit = expectedHit;
		this.maxHit = maxHit;
		this.attackSpeed = attackSpeed;
		this.attackType = attackType;
		this.attackRoll = attackRoll;
		this.spellName = spellName;
	}

	public double getDps() { return dps; }
	public double getAccuracy() { return accuracy; }
	public double getExpectedHit() { return expectedHit; }
	public int getMaxHit() { return maxHit; }
	public int getAttackSpeed() { return attackSpeed; }
	public String getAttackType() { return attackType; }
	public long getAttackRoll() { return attackRoll; }
	public String getSpellName() { return spellName; }
}
