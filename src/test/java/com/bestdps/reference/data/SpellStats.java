/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.reference.data;

public final class SpellStats
{
	private final String name;
	private final int maxHit;
	private final int magicLevel;
	private final String spellbook;
	private final String element;
	private final int elementalUnlockBonus;
    private final boolean sunfire;

	public SpellStats(String name, int maxHit, int magicLevel, String spellbook, String element)
	{
        this(name,maxHit,magicLevel,spellbook,element,0);
    }

    public SpellStats(String name,int maxHit,int magicLevel,String spellbook,String element,int elementalUnlockBonus)
    {
        this(name,maxHit,magicLevel,spellbook,element,elementalUnlockBonus,false);
    }

    public SpellStats(String name,int maxHit,int magicLevel,String spellbook,String element,int elementalUnlockBonus,boolean sunfire)
    {
        this.sunfire=sunfire;
        this.elementalUnlockBonus=elementalUnlockBonus;
		this.name = name == null ? "" : name;
		this.maxHit = maxHit;
		this.magicLevel = magicLevel;
		this.spellbook = spellbook == null ? "" : spellbook;
		this.element = element == null ? "" : element;
	}

	public String getName()
	{
		return name;
	}

	public int getMaxHit()
	{
		return maxHit;
	}

	public int getMagicLevel()
	{
		return magicLevel;
	}

	public String getSpellbook()
	{
		return spellbook;
	}

    public int getElementalUnlockBonus(){return elementalUnlockBonus;}
    public boolean isSunfire(){return sunfire;}

	public String getElement()
	{
		return element;
	}

	@Override
	public String toString()
	{
		return name;
	}
}
