package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleAcquisitionCalls.*;
import static org.junit.Assert.*;

public class ShieldCoverageTest {
    @Test public void allBroodooStatesKeepRealIdsAndBothGates(){
        int count=0;
        for(var i:ITEMS.values())if(i.gear.getName().startsWith("Broodoo shield (")){
            count++;
            assertTrue(i.eligible(new GearCatalog.Levels(1,1,25,1,25,10),false));
            assertFalse(i.eligible(new GearCatalog.Levels(1,1,24,1,25,10),false));
            assertFalse(i.eligible(new GearCatalog.Levels(1,1,25,1,24,10),false));
            assertFalse(i.matches(true));
            assertEquals(3,i.gear.getOffensive().getMagic());assertEquals(5,i.gear.getBonuses().getPrayer());
            assertTrue(i.ownedOnly());
        }
        assertEquals(33,count);
        assertFalse(owns(Set.of(6215),6235));
    }
    @Test public void wardDoesNotInferAccessFromLevelsOrOwnership(){
        for(int id:new int[]{22002,22003}){
            var i=ITEMS.get(id);
            assertTrue(i.ownedOnly());assertFalse(i.matches(false));
            assertFalse(i.previewEligible(XpBenchmark.MAX,true,true));
            assertTrue(i.eligible(new GearCatalog.Levels(1,1,75,70,1,10,Map.of("ward_access",1)),true));
            assertFalse(i.eligible(new GearCatalog.Levels(1,1,74,70,1,10,Map.of("ward_access",1)),true));
            assertEquals(8,i.gear.getBonuses().getRangedStrength());
        }
        assertFalse(owns(Set.of(22002),22003));
    }
    @Test public void prayerMetadataDoesNotBecomeDamage(){
        for(int id:new int[]{25344,25346}){
            var i=ITEMS.get(id);
            assertTrue(i.rewardCape());assertEquals(8,i.gear.getBonuses().getPrayer());
            assertFalse(i.eligible(new GearCatalog.Levels(99,99,99,99,99,99,Map.of("prayer",69)),true));
            assertEquals(0,i.gear.getBonuses().getMagicDamage());
            assertEquals(0,i.gear.getBonuses().getRangedStrength());
        }
    }
}
