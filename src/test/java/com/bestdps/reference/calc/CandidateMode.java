/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.reference.calc;

public enum CandidateMode
{
	BUDGET("Budget gear"),
	OWNED_OR_BUDGET("Owned + budget gear"),
	OWNED_ONLY("Owned only"),
	ALL_STANDARD("All standard gear");

	private final String label;

	CandidateMode(String label)
	{
		this.label = label;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
