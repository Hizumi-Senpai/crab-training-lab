/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.reference.calc;

public enum CombatStyle
{
	ANY("Any"),
	MELEE("Melee"),
	RANGED("Ranged"),
	MAGIC("Magic");

	private final String label;

	CombatStyle(String label)
	{
		this.label = label;
	}

	public String getLabel()
	{
		return label;
	}

	public boolean isConcrete()
	{
		return this != ANY;
	}

	public static CombatStyle[] concreteValues()
	{
		return new CombatStyle[]{MELEE, RANGED, MAGIC};
	}

	@Override
	public String toString()
	{
		return label;
	}
}
