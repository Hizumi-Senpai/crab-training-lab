/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.calc;

/** Player state that changes passive damage; defaults never assume optional buffs. */
public final class CombatContext
{
	private final int currentHp;
	private final int maxHp;
	private final int soulreaperStacks;
	private final boolean kandarinDiary;
	private final int chinchompaDistance;

	public CombatContext(int currentHp, int maxHp, int soulreaperStacks, boolean kandarinDiary, int chinchompaDistance)
	{
		this.maxHp = Math.max(1, Math.min(99, maxHp));
		this.currentHp = Math.max(1, Math.min(126, currentHp));
		this.soulreaperStacks = Math.max(0, Math.min(5, soulreaperStacks));
		this.kandarinDiary = kandarinDiary;
		this.chinchompaDistance = Math.max(1, Math.min(7, chinchompaDistance));
	}

	public int getCurrentHp() { return currentHp; }
	public int getMaxHp() { return maxHp; }
	public int getSoulreaperStacks() { return soulreaperStacks; }
	public boolean isKandarinDiary() { return kandarinDiary; }
	public int getChinchompaDistance() { return chinchompaDistance; }
}
