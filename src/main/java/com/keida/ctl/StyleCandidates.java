package com.keida.ctl;

import java.util.*;
import com.bestdps.data.GearSlot;
import com.keida.ctl.OtherStyleOptimizer.Item;
import static com.keida.ctl.OtherStyleOptimizer.OWNED_QUEST_PROJECTILES;
import static com.keida.ctl.StyleAcquisition.*;

/** Builds a fresh ordered candidate pool for a single query.
 * Callers may compress their own mutable slot lists, never the catalog.
 * Supply eligibility, acquisition semantics and traversal order are shared
 * by normal XP and economic searches; route identity is a separate policy.
 */
final class StyleCandidates {
    private StyleCandidates(){}
    /** Shared eligibility, price and ownership policy. Prices must be scenario-adjusted. */
    static final class Candidates {
        final Map<GearSlot,List<Item>> by;
        final Map<Item,Long> costs;
        Candidates(Map<GearSlot,List<Item>> by,Map<Item,Long> costs){this.by=by;this.costs=costs;}
    }
    static Candidates eligibleCandidates(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean allowLevels){
        if(budget<0)throw new IllegalArgumentException("negative budget");
        var by=new EnumMap<GearSlot,List<Item>>(GearSlot.class);
        var index=StyleIndex.of(range);
        var ordered=new ArrayList<>(index.ordered);
        if(allowLevels)ordered.sort(Comparator.comparing((Item i)->!i.eligible(lv,range)));
        var unitCosts=new HashMap<Item,Long>();
        for(var i:ordered)if(i.previewEligible(lv,range,allowLevels)){
            long c=acquisition(i,owned,prices,lv);
            int id=i.id;
            // Ordinary projectiles are supply assumptions, not gear capital.
            // Quest ammo requires ownership. A charged-state quote is not
            // proof that the charged state is already owned.
            if((i.slot==GearSlot.AMMO&&!OWNED_QUEST_PROJECTILES.contains(id))
                ||owns(owned,id)
                ||((!i.ownedOnly()||crystalComponent(id)&&owned.contains(inactiveCrystal(id)))
                   &&budget>0&&c!=Long.MAX_VALUE&&c<=budget
                   &&(!i.thrown()||prices.getOrDefault(id,0L)>0))){
                by.computeIfAbsent(i.slot,k->new ArrayList<>()).add(i);
                unitCosts.put(i,c);
            }
        }
        for(var row:by.values())if(row.stream().anyMatch(i->pinned(i,lv)))row.removeIf(i->!pinned(i,lv));
        if(forced(by,GearSlot.SHIELD,lv)&&by.containsKey(GearSlot.WEAPON))by.get(GearSlot.WEAPON).removeIf(i->i.gear.isTwoHanded());
        return new Candidates(by,unitCosts);
    }
    private static boolean pinned(Item i,GearCatalog.Levels lv){return i.id==Pins.at(lv,i.slot);}
    /** A pinned item must be worn, so its slot may not stay empty. */
    static boolean forced(Map<GearSlot,List<Item>> by,GearSlot slot,GearCatalog.Levels lv){return by.containsKey(slot)&&by.get(slot).stream().anyMatch(i->pinned(i,lv));}
}
