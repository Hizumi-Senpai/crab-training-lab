package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class CrystalWeaponRecipeTest {
    static final int SHARDS=23962,SEED=25859;
    static GearCatalog.Levels levels(boolean sing){
        return new GearCatalog.Levels(99,98,99,98,99,99,Map.of("elves",1,"roving",1,"agility",99,"western_hard",1,
            "smithing",sing?82:77,"crafting",sing?82:77));
    }
    static Kit free(int id){return new Kit("corrupted "+id,Set.of(id),l->new Rate(830,0,Map.of()));}
    static Kit charged(int id,double rate){return new Kit("charged "+id,Set.of(id),l->new Rate(830,0,Map.of(SHARDS,rate/100),
        new ChargeUse(id,rate,Map.of(SHARDS,.01),0)));}
    @Test public void freshEnhancedWeaponsAndNpcFees(){
        for(int[] pair:new int[][]{{23995,24551,1000},{25865,25867,2000}})for(boolean sing:new boolean[]{true,false}){
            int active=pair[0],corrupt=pair[1],full=pair[2];
            var lv=levels(sing);
            int fresh=sing?100:150,all=full+(sing?0:50+full/2);
            var a=ProgressionAcquisition.enhanced(active,Map.of(),lv,Set.of(SEED));
            assertEquals(Map.of(SEED,1.0,SHARDS,(double)fresh),a.reservedStock);
            var r=search(0,2,List.of(charged(active,1000)),Set.of(),0,Map.of(active,a),Map.of(SEED,1.0,SHARDS,(double)fresh),Map.of(),false,1000).fastest().orElseThrow();
            assertEquals(9900,r.loaded.get(active),0);
            var c=ProgressionAcquisition.enhanced(corrupt,Map.of(),lv,Set.of(SEED));
            var stock=Map.of(SEED,1.0,SHARDS,(double)all);
            var result=search(0,2,List.of(free(corrupt)),Set.of(),0,Map.of(corrupt,c),stock,Map.of(),false,1000);
            assertEquals(Status.COMPLETE,result.status);
            assertEquals(Set.of(corrupt),result.fastest().orElseThrow().owned);
            assertTrue(result.fastest().orElseThrow().loaded.isEmpty());
            assertEquals(0,result.fastest().orElseThrow().stock.get(SHARDS),0);
            assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(free(corrupt)),Set.of(),0,Map.of(corrupt,c),Map.of(SEED,1.0,SHARDS,all-1.0),Map.of(),false,1000).status);
        }
    }
    @Test public void retainedOrPurchasedInactiveStateUsesOneShard(){
        for(int[] pair:new int[][]{{23995,23997},{25865,25862}}){
            int active=pair[0],inactive=pair[1];
            var q=ProgressionAcquisition.enhanced(active,Map.of(inactive,100L),levels(true),Set.of(inactive));
            var stock=Map.of(SHARDS,1.0);
            var r=search(0,2,List.of(charged(active,10)),Set.of(inactive),0,Map.of(active,q),stock,Map.of(),false,1000).fastest().orElseThrow();
            assertEquals(Set.of(active),r.owned);assertEquals(99,r.loaded.get(active),1e-9);
            var market=search(0,2,List.of(charged(active,10)),Set.of(),100,Map.of(active,q),stock,Map.of(),false,1000).fastest().orElseThrow();
            assertEquals(Set.of(active),market.owned);assertEquals(0,market.cash,0);
            assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(charged(active,10)),Set.of(),99,Map.of(active,q),stock,Map.of(),false,1000).status);
        }
    }
    @Test public void corruptionCreditsWholeLoadedChargesNotNpcFeeAndConsumesSource(){
        for(int[] pair:new int[][]{{23995,24551,1000},{25865,25867,2000}}){
            int source=pair[0],output=pair[1],full=pair[2];
            for(boolean sing:new boolean[]{true,false}){
                int remaining=full+(sing?0:full/2)-199;
                var q=ProgressionAcquisition.enhanced(output,Map.of(),levels(sing),Set.of(source));
                var r=search(0,2,List.of(free(output)),Set.of(source),0,Map.of(output,q),Map.of(SHARDS,(double)remaining),Map.of(),false,1000,true,Map.of(source,19999.0)).fastest().orElseThrow();
                assertEquals(Set.of(output),r.owned);assertTrue(r.loaded.isEmpty());assertEquals(0,r.stock.get(SHARDS),0);
                assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(free(output)),Set.of(source),0,Map.of(output,q),Map.of(SHARDS,remaining-1.0),Map.of(),false,1000,true,Map.of(source,19999.0)).status);
            }
        }
    }
    @Test public void freshAndRetainedCorruptionRemainDistinctAlternatives(){
        var lv=levels(true);int source=25865,output=25867;
        var q=ProgressionAcquisition.enhanced(output,Map.of(),lv,Set.of(SEED,source));
        var r=search(0,2,List.of(free(output)),Set.of(source),0,Map.of(output,q),Map.of(SHARDS,2000.0,SEED,1.0),Map.of(),false,1000,true,Map.of(source,10000.0));
        assertEquals(Status.COMPLETE,r.status);
        assertTrue(r.options.stream().anyMatch(x->x.owned.equals(Set.of(output))&&x.stock.get(SEED)==1&&x.stock.get(SHARDS)==100));
        assertTrue(r.options.stream().anyMatch(x->x.owned.equals(Set.of(source,output))&&x.stock.get(SEED)==0&&x.loaded.get(source)==10000));
    }
    @Test public void multiStageNewlyCraftedBowCanBeCorruptedWithoutDuplicateSeed(){
        var lv=levels(true);
        var raw=Map.of(SEED,100L);
        var a=ProgressionAcquisition.enhanced(25865,raw,lv,Set.of());
        var c=ProgressionAcquisition.enhanced(25867,raw,lv,Set.of());
        // First stage consumes exactly 100 of the fresh 10k charges.
        // Second stage credits 99 remaining shard equivalents plus one earned shard.
        var first=new Kit("first bow",Set.of(25865),l->l==1?new Rate(830,0,Map.of(SHARDS,10.0),new ChargeUse(25865,1000,Map.of(SHARDS,.01),0)):null);
        var later=new Kit("later corrupt",Set.of(25867),l->l==2?new Rate(910,0,Map.of()):null);
        var r=search(0,3,List.of(first,later),Set.of(),0,Map.of(25865,a,25867,c),Map.of(SEED,1.0,SHARDS,2000.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(Set.of(25867),r.owned);assertEquals(0,r.stock.get(SEED),0);assertEquals(0,r.stock.get(SHARDS),0);assertTrue(r.loaded.isEmpty());
    }
    @Test public void legacyWeaponsRequireQuestDiaryAndActualSeed(){
        var lv=levels(true);
        for(int id:new int[]{23983,23987}){
            var q=ProgressionAcquisition.legacyCrystal(id,Map.of(),lv,Set.of(4207));
            assertEquals(2500,q.initialCharges,0);assertEquals(Map.of(4207,1.0,SHARDS,40.0),q.reservedStock);
            var npc=ProgressionAcquisition.legacyCrystal(id,Map.of(),levels(false),Set.of(4207));
            assertEquals(Map.of(4207,1.0,SHARDS,60.0),npc.reservedStock);
            var r=search(0,2,List.of(charged(id,1000)),Set.of(),0,Map.of(id,q),q.reservedStock,Map.of(),false,1000).fastest().orElseThrow();
            assertEquals(2400,r.loaded.get(id),0);
            assertNull(ProgressionAcquisition.legacyCrystal(id,Map.of(),lv,Set.of()));
        }
        var noDiary=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("elves",1,"agility",99));
        assertFalse(noDiary.permits(GearCatalog.ITEMS.get(23987)));
        assertTrue(lv.permits(GearCatalog.ITEMS.get(23987)));
        assertNull(ProgressionAcquisition.legacyCrystal(23987,Map.of(),noDiary,Set.of(4207)));
        assertNull(ProgressionAcquisition.enhanced(25867,Map.of(),new GearCatalog.Levels(99,99,99,99,99,99),Set.of(25865)));
    }
    @Test public void livePreviewUsesRecipeOnlyMeleeQuoteAndNoFalseMarketCapital(){
        var lv=levels(true);int xp=TrainingMath.xpForLevel(99)-1;
        var gear=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(24551),55,100,0,93);
        var quote=new UpgradePlanner.Quote(gear,Long.MAX_VALUE,true,0);
        assertFalse(quote.actionable());
        var snap=EquipmentSnapshot.empty().containers(Set.of(23997),Set.of()).withCarriedSupplies(Map.of(SHARDS,1000L),true);
        var r=ProgressionPreview.melee(xp,99,lv,TrainingMath.Skill.STRENGTH,snap,List.of(),List.of(quote),Map.of(),Map.of(),0,true,true,false,false,1,CrabOptimizer.Boost.NONE,false,0,0,10000,10000,Map.of(),Map.of());
        assertEquals(Status.COMPLETE,r.route.status);
        assertEquals(Set.of(24551),r.route.fastest().orElseThrow().owned);
        assertEquals(0,r.route.fastest().orElseThrow().cash,0);
        var bow=EquipmentSnapshot.empty().containers(Set.of(25865),Set.of()).withCarriedSupplies(Map.of(SHARDS,1800L),true);
        var style=ProgressionPreview.style(xp,99,lv,true,bow,Map.of(),Map.of(),0,true,true,false,PrayerBonuses.NONE,1,0,null,99,false,10000,10000,false,Map.of(25865,20000.0));
        assertEquals(Status.COMPLETE,style.route.status);
        assertTrue(style.route.options.stream().anyMatch(x->x.owned.equals(Set.of(25867))&&x.loaded.isEmpty()&&x.stock.get(SHARDS)==0));
    }
}
