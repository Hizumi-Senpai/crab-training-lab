package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleAcquisitionCalls.*;

public class PassiveCorruptionAndStaffTest {
    static final int SHARDS=23962;
    static final GearCatalog.Levels LV=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("elves",1,"ancient",1,"ctl_god_3",1,"crafting",82,"smithing",82,"firemaking",50));
    @Test public void confirmedProgressAndLoadedChargesAreDistinctAndCapped(){
        for(int[] pair:new int[][]{{23995,24551,100000},{25865,25867,200000}}){
            int source=pair[0],output=pair[1],cap=pair[2],key=PrepaidCharges.progressKey(source);
            assertEquals(Map.of(source,20000.0,key,(double)cap),PrepaidCharges.parse(source+"=20000\n"+source+":progress="+cap));
            assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse(source+":progress="+(cap+1)));
            var q=ProgressionAcquisition.enhanced(output,Map.of(),LV,Set.of(source));
            var kit=CrystalWeaponRecipeTest.free(output);
            var r=search(0,2,List.of(kit),Set.of(source),0,Map.of(output,q),Map.of(),Map.of(),false,1000,true,Map.of(key,(double)cap));
            assertEquals(Status.COMPLETE,r.status);
            assertEquals(Set.of(output),r.fastest().orElseThrow().owned);
            assertTrue(r.fastest().orElseThrow().loaded.isEmpty());
            assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(kit),Set.of(source),0,Map.of(output,q),Map.of(),Map.of(),false,1000,true,Map.of(key,cap-1.0)).status);
            assertEquals(Status.COMPLETE,search(0,2,List.of(kit),Set.of(source),0,Map.of(output,q),Map.of(),Map.of(),false,1000,true,Map.of(key,cap-1.0,source,1.0)).status);
            assertThrows(IllegalArgumentException.class,()->search(0,2,List.of(kit),Set.of(),0,Map.of(output,q),Map.of(),Map.of(),false,1000,true,Map.of(key,(double)cap)));
        }
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("12926:progress=1"));
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("25865:0=1"));
    }
    @Test public void projectedAttacksEarnProgressWithoutSpendingItAsAmmo(){
        for(int id:new int[]{23995,25865}){
            int key=PrepaidCharges.progressKey(id);
            var kit=CrystalWeaponRecipeTest.charged(id,1000);
            var r=search(0,2,List.of(kit),Set.of(id),0,Map.of(),Map.of(SHARDS,1.0),Map.of(),false,1000,true,Map.of(key,99.0,id,50.0)).fastest().orElseThrow();
            assertEquals(50,r.loaded.get(id),1e-9);
            assertEquals(199,r.loaded.get(key),1e-9);
            assertEquals(0,r.stock.get(SHARDS),0);
            var cap=PrepaidCharges.progressCapacity(id);
            var capped=search(0,2,List.of(kit),Set.of(id),0,Map.of(),Map.of(SHARDS,1.0),Map.of(),false,1000,true,Map.of(key,cap-50.0)).fastest().orElseThrow();
            assertEquals(cap,capped.loaded.get(key),0);
            assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(kit),Set.of(id),0,Map.of(),Map.of(),Map.of(),false,1000,true,Map.of(key,(double)cap)).status);
        }
    }
    @Test public void projectedProgressSurvivesRouteStagesAndNpcFeesRemain(){
        int source=25865,output=25867,key=PrepaidCharges.progressKey(source);
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("elves",1));
        var q=ProgressionAcquisition.enhanced(output,Map.of(),lv,Set.of(source));
        var r=search(0,2,List.of(CrystalWeaponRecipeTest.free(output)),Set.of(source),0,Map.of(output,q),Map.of(SHARDS,1000.0),Map.of(),false,1000,true,Map.of(key,200000.0));
        assertEquals(Status.COMPLETE,r.status);
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(CrystalWeaponRecipeTest.free(output)),Set.of(source),0,Map.of(output,q),Map.of(SHARDS,999.0),Map.of(),false,1000,true,Map.of(key,200000.0)).status);
    }
    @Test public void emptyAutocastSceptresUseRunesNotEther(){
        for(int[] pair:new int[][]{{27785,27788},{27676,27679}}){
            int empty=pair[0],active=pair[1];
            var w=ITEMS.get(empty);assertNotNull(w);assertFalse(w.powered());assertTrue(w.ownedOnly());
            assertFalse(owns(Set.of(empty),active));
            var kit=Map.of(GearSlot.WEAPON,w);
            for(Spell spell:new Spell[]{Spell.FIRE_STRIKE,Spell.ICE_BURST,Spell.FLAMES_OF_ZAMORAK}){
                var p=score(kit,false,LV,false,PrayerBonuses.NONE,1,spell,0,Map.of());
                assertNotNull(p);assertEquals(5,p.result.getAttackSpeed());assertTrue(p.xp>0);
                var ledger=TrainingResources.style(p,false,LV,false,1,Map.of());
                assertTrue(ledger.lines().stream().noneMatch(l->l.itemId==21820||l.key.equals("pool:weapon")));
            }
            assertNull(score(kit,false,LV,false,PrayerBonuses.NONE,1,null,0,Map.of()));
        }
        for(int id:new int[]{11908,12900,22290,22294,22481,25733,27277,28583,31115,33316,33320,33328,22552,27662,34727})
            assertFalse(ITEMS.containsKey(id)); // no false AFK/built-in spell recommendation
    }
    @Test public void reviewedUtilityWeaponsKeepTrueStancesAndRequirements(){
        var torch=GearCatalog.ITEMS.get(20720);var tench=GearCatalog.ITEMS.get(22840);
        assertTrue(LV.permits(torch));assertFalse(new GearCatalog.Levels(99,99,99,99,99,99).permits(torch));
        assertTrue(LV.permits(tench));assertEquals(4,torch.ticks);assertEquals(4,tench.ticks);
        assertTrue(CrabOptimizerCalls.score(List.of(new CrabOptimizer.Gear(tench,-100,-100,-50,-10)),tench.styles.get(1),LV,TrainingMath.Skill.STRENGTH,1).xp>0);
    }
}
