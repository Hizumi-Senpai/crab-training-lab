package com.keida.ctl;

import java.util.*;
import com.bestdps.data.GearSlot;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;

public class StyleCandidatesTest {
    @Test public void selectionPreservesSupplyOwnershipAndQuoteRules(){
        var lv=XpBenchmark.MAX;
        var owned=Set.of(861,10499,22547);
        var prices=Map.of(841,100L,78,1L,34772,1L,22550,0L,9185,101L,11230,0L);
        var free=StyleCandidates.eligibleCandidates(true,lv,owned,prices,0,false);
        assertTrue(free.by.get(GearSlot.WEAPON).contains(ITEMS.get(861)));
        assertFalse(free.by.get(GearSlot.WEAPON).contains(ITEMS.get(22550)));
        assertFalse(free.by.get(GearSlot.AMMO).contains(ITEMS.get(78)));
        assertTrue(free.by.get(GearSlot.AMMO).contains(ITEMS.get(882)));
        var paid=StyleCandidates.eligibleCandidates(true,lv,owned,prices,100,false);
        var weapons=paid.by.get(GearSlot.WEAPON);
        assertTrue(weapons.contains(ITEMS.get(841)));
        assertTrue(weapons.contains(ITEMS.get(22550)));
        assertFalse(weapons.contains(ITEMS.get(9185)));
        assertFalse(weapons.contains(ITEMS.get(34772)));
        assertFalse(weapons.contains(THROWN.get(11230)));
        assertEquals(Long.valueOf(0),paid.costs.get(ITEMS.get(22550)));
        assertEquals(Long.valueOf(100),paid.costs.get(ITEMS.get(841)));
        assertFalse(paid.by.get(GearSlot.AMMO).contains(ITEMS.get(78)));
        assertTrue(StyleCandidates.eligibleCandidates(true,lv,Set.of(78),Map.of(),0,false).by.get(GearSlot.AMMO).contains(ITEMS.get(78)));
    }
    @Test public void queryPoolsDoNotMutateCatalogOrEachOther(){
        for(boolean range:new boolean[]{true,false}){
            var owned=Set.copyOf(ITEMS.keySet());
            var lv=new GearCatalog.Levels(20,20,20,20,20,20);
            var a=StyleCandidates.eligibleCandidates(range,lv,owned,Map.of(),0,true);
            var b=StyleCandidates.eligibleCandidates(range,lv,owned,Map.of(),0,true);
            assertEquals(a.by,b.by);assertEquals(a.costs,b.costs);
            for(var slot:a.by.keySet()){
                var list=a.by.get(slot);
                boolean locked=false;
                for(var item:list){
                    if(!item.eligible(lv,range))locked=true;
                    else assertFalse("Usable items precede hypothetical level previews",locked);
                }
            }
            var originals=List.copyOf(b.by.get(GearSlot.WEAPON));
            a.by.get(GearSlot.WEAPON).clear();a.costs.clear();
            assertEquals(originals,b.by.get(GearSlot.WEAPON));
            assertFalse(b.costs.isEmpty());
            assertFalse(StyleIndex.of(range).slot(GearSlot.WEAPON).isEmpty());
        }
    }
}
