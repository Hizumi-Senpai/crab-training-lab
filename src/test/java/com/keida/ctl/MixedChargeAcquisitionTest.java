package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class MixedChargeAcquisitionTest {
    private static final int PIPE=12926,DART=11230,SCALES=12934,SHARDS=CraftingLedger.SHARDS;
    private static final GearCatalog.Levels MAX=new GearCatalog.Levels(99,99,99,99,99,99,
        Map.of("runecraft",60,"elves",1,"crafting",99,"smithing",99,"ctl_crystal_hits",50,"agility",99));
    @Test public void independentPipePoolsOnlyCreditMatchingDartAndExpectedLoss(){
        int darts=PrepaidCharges.key(PIPE,DART),scales=PrepaidCharges.key(PIPE,SCALES);
        var rate=new Rate(830,0,Map.of(DART,10.0,SCALES,20.0),null,List.of(
            new ChargeUse(PIPE,darts,10,Map.of(DART,1.0),0),new ChargeUse(PIPE,scales,20,Map.of(SCALES,1.0),0)));
        var kit=new Kit("pipe",Set.of(PIPE),l->rate);
        var loaded=PrepaidCharges.parse("12926:11230=3\n12926:12934=2");
        var r=search(0,3,List.of(kit),Set.of(PIPE),100,Map.of(),Map.of(),Map.of(DART,20L,SCALES,10L),false,1000,true,loaded).fastest().orElseThrow();
        assertEquals(3-174.0/83,r.loaded.get(darts),1e-8);
        assertEquals(0,r.loaded.get(scales),0);
        assertEquals(100-(174.0/83*2-2)*10,r.cash,1e-8);
    }
    @Test public void parsedPoolsRequireActualCompatibleWeaponAndOneDartType(){
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("12926:892=10"));
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("12926:11230=1\n12926:811=2"));
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("12926:12934=16384"));
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("31575:12934=1"));
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("23971=20001"));
        var loaded=PrepaidCharges.parse("12926:11230=10");
        assertThrows(IllegalArgumentException.class,()->search(0,2,List.of(),Set.of(28688),0,Map.of(),Map.of(),Map.of(),false,100,true,loaded));
    }
    @Test public void pipePreviewUsesIndependentBalancesAndRetainsStarterSurplus(){
        var lv=new GearCatalog.Levels(99,99,99,75,99,99,Map.of());
        int xp=TrainingMath.xpForLevel(76)-1;
        var raw=Map.of(12924,100L,SCALES,10L,DART,20L);
        var fresh=ProgressionPreviewCalls.style(xp,76,lv,true,EquipmentSnapshot.empty(),raw,raw,130,true,false,false,PrayerBonuses.NONE,1,DART,null,99,false,10000,10000);
        var route=fresh.route.fastest().orElseThrow();
        assertEquals(0,route.cash,1e-8);
        assertTrue(route.loaded.get(PrepaidCharges.key(PIPE,DART))>0);
        assertTrue(route.loaded.get(PrepaidCharges.key(PIPE,SCALES))>0);
        var snap=EquipmentSnapshot.empty().containers(Set.of(PIPE),Set.of());
        var r=ProgressionPreview.style(xp,76,lv,true,snap,Map.of(),Map.of(),0,false,false,false,PrayerBonuses.NONE,1,DART,null,99,false,10000,10000,false,PrepaidCharges.parse("12926:11230=1\n12926:12934=1"));
        assertEquals(Status.COMPLETE,r.route.status);
        assertEquals(0,r.route.fastest().orElseThrow().cash,1e-8);
        var wrong=ProgressionPreview.style(xp,76,lv,true,snap,Map.of(),Map.of(),0,false,false,false,PrayerBonuses.NONE,1,DART,null,99,false,10000,10000,false,PrepaidCharges.parse("12926:811=1\n12926:12934=1"));
        assertEquals(Status.NO_FEASIBLE_ROUTE,wrong.route.status);
    }
    @Test public void treadsUpgradeConsumesPartialAndOnlyMissingTearsAndBoots(){
        var raw=Map.of(13235,400L);
        var q=ProgressionAcquisition.shared(31097,raw,MAX);
        assertNotNull(q);
        var k=new Kit("max treads",Set.of(31097),l->new Rate(830,0,Map.of()));
        var owned=Set.of(31094,13235);
        var good=search(0,2,List.of(k),owned,0,Map.of(31097,q),Map.of(31111,4000.0),Map.of(),true,1000).fastest().orElseThrow();
        assertEquals(Set.of(31097),good.owned);assertEquals(0,good.stock.get(31111),0);
        assertEquals(0,good.steps.get(0).acquisition,0);assertTrue(good.steps.get(0).sold.isEmpty());
        assertTrue(good.steps.get(0).acquisitions.get(31097).contains("Upgrade retained partial treads"));
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(k),owned,0,Map.of(31097,q),Map.of(31111,3999.0),Map.of(),true,1000).status);
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(k),Set.of(13235),0,Map.of(31097,q),Map.of(31111,4000.0),Map.of(),true,1000).status);
    }
    @Test public void partialTreadsAcquiredEarlierCanBeConsumedLater(){
        var raw=Map.of(31088,100L,13239,200L,13237,300L);
        var q=Map.of(31091,ProgressionAcquisition.shared(31091,raw,MAX),
            31094,ProgressionAcquisition.shared(31094,raw,MAX));
        var kits=List.of(new Kit("first",Set.of(31091),l->l==1?new Rate(830,0,Map.of()):null),
            new Kit("second",Set.of(31094),l->l==2?new Rate(830,0,Map.of()):null));
        var r=search(0,3,kits,Set.of(),600,q,Map.of(31111,8000.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(Set.of(31094),r.owned);assertEquals(0,r.cash,1e-8);assertEquals(0,r.stock.get(31111),0);
        assertEquals(300,r.steps.get(0).acquisition,0);assertEquals(300,r.steps.get(1).acquisition,0);
    }
    @Test public void ownedStaffCraftCanBeatCheaperFreshDirectQuote(){
        var q=ProgressionAcquisitionCalls.staff(12902,Map.of(12902,250L,11791,200L,12932,100L),MAX,true);
        assertEquals(250,q.buy);
        var k=new Kit("toxic",Set.of(12902),l->new Rate(830,0,Map.of()));
        var r=search(0,2,List.of(k),Set.of(11791),100,Map.of(12902,q),Map.of(),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(Set.of(12902),r.owned);assertEquals(100,r.steps.get(0).acquisition,0);assertEquals(0,r.cash,0);
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(k),Set.of(),100,Map.of(12902,q),Map.of(),Map.of(),false,1000).status);
    }
    @Test public void crystalWholeShardRefillsRemainSeparateForEachPiece(){
        var k=new Kit("two armour",Set.of(23971,23979),l->new Rate(830,0,Map.of(SHARDS,10.0),null,List.of(
            new ChargeUse(23971,500,Map.of(SHARDS,.01),0),new ChargeUse(23979,500,Map.of(SHARDS,.01),0))));
        var one=search(0,2,List.of(k),k.gear,0,Map.of(),Map.of(SHARDS,1.0),Map.of(SHARDS,1L),false,1000);
        assertEquals(Status.NO_FEASIBLE_ROUTE,one.status); // no fictitious shard purchase or splitting
        var good=search(0,2,List.of(k),k.gear,0,Map.of(),Map.of(SHARDS,2.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(50,good.loaded.get(23971),1e-8);assertEquals(50,good.loaded.get(23979),1e-8);
        assertEquals(0,good.stock.get(SHARDS),1e-8);
    }
    @Test public void crystalReactivationAndFreshCreationPrepayDifferentCapacity(){
        var q=ProgressionAcquisition.shared(25865,Map.of(),MAX,Set.of(25862));
        var k=new Kit("bow",Set.of(25865),l->new Rate(830,0,Map.of(SHARDS,10.0),null,
            List.of(new ChargeUse(25865,1000,Map.of(SHARDS,.01),0))));
        var r=search(0,2,List.of(k),Set.of(25862),0,Map.of(25865,q),Map.of(SHARDS,1.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(Set.of(25865),r.owned);assertEquals(0,r.loaded.get(25865),0);assertEquals(0,r.stock.get(SHARDS),0);
        var fresh=search(0,2,List.of(k),Set.of(),0,Map.of(25865,q),Map.of(SHARDS,100.0,25859,1.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(9900,fresh.loaded.get(25865),0);assertEquals(0,fresh.stock.get(SHARDS),0);
        assertNull(ProgressionAcquisition.shared(27697,Map.of(),MAX,Set.of()));
        assertNotNull(ProgressionAcquisition.shared(27697,Map.of(),MAX,Set.of(27699)));
    }
    @Test public void crystalPreviewUsesPhysicalShardsRatherThanSeedValuation(){
        var lv=new GearCatalog.Levels(99,99,99,80,99,99,MAX.extra);
        int xp=TrainingMath.xpForLevel(81)-1;
        var snap=EquipmentSnapshot.empty().containers(Set.of(25865),Set.of());
        var r=ProgressionPreview.style(xp,81,lv,true,snap,Map.of(),Map.of(),0,false,false,false,PrayerBonuses.NONE,1,0,null,99,false,10000,10000,false,Map.of(25865,1.0));
        assertEquals(Status.COMPLETE,r.route.status);
        var rate=r.catalog.kits.get(0).rateAt.apply(80);
        assertTrue(rate.physical.containsKey(SHARDS));assertFalse(rate.physical.containsKey(23959));
        assertEquals(0,r.route.fastest().orElseThrow().cash,0);
    }
}
