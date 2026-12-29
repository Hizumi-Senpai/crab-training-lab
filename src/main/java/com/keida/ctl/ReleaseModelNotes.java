package com.keida.ctl;

import com.bestdps.data.GearSlot;
import java.util.*;

/** Shown next to results that aren't confirmed in game. */
final class ReleaseModelNotes
{

	private ReleaseModelNotes() {}

	static String style(StyleScoring.Plan p)
	{
		var notes = new ArrayList<String>();
		var ammo = p.kit.get(GearSlot.AMMO);
		if (ammo != null && ammo.id == 881)
		{
			notes.add("Barbed bolt compatibility/reference");
		}
		if (OtherStyleOptimizer.hopperApplies(p.kit))
		{
			notes.add("Hopper extra-shot rounding and supply use");
		}
		if (p.spell == Spell.WATER_BOLT && OtherStyleOptimizer.tomeRune(p.kit.get(GearSlot.SHIELD)) == 555)
		{
			notes.add("Water Bolt/Tome PvM accuracy differs from pinned reference");
		}
		return String.join("; ", notes);
	}
}
