package com.keida.ctl;

import com.bestdps.data.GearSlot;
import java.util.*;

/** Visible release caveats for known independent-reference gaps.
 * Do not turn reference participation into a certification of game behavior.
 */
final class ReleaseModelNotes {
    private ReleaseModelNotes(){}
    static String style(OtherStyleOptimizer.Plan p){
        var notes=new ArrayList<String>();
        var ammo=p.kit.get(GearSlot.AMMO);
        if(ammo!=null&&ammo.gear.getId()==881)notes.add("Barbed bolt compatibility/reference");
        if(OtherStyleOptimizer.hopperApplies(p.kit))notes.add("Hopper extra-shot rounding and supply use");
        if(p.spell==OtherStyleOptimizer.Spell.WATER_BOLT&&OtherStyleOptimizer.tomeRune(p.kit.get(GearSlot.SHIELD))==555)
            notes.add("Water Bolt/Tome PvM accuracy differs from pinned reference");
        return String.join("; ",notes);
    }
}
