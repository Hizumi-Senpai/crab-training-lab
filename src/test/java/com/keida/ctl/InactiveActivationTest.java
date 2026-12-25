package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class InactiveActivationTest {
    @Test public void ownedBaseActivatesWithoutAnyMarketQuote(){
        var lv=new GearCatalog.Levels(99,99,99,99,75,99,Map.of());
        var snap=EquipmentSnapshot.empty().containers(Set.of(11908),Set.of());
        var prices=Map.of(560,10L,562,10L,554,1L);
        int xp=TrainingMath.xpForLevel(76)-1;
        var r=ProgressionPreviewCalls.style(xp,76,lv,false,snap,Map.of(),prices,35,true,false,false,PrayerBonuses.NONE,1,0,null,99,false,10000,10000);
        assertEquals(Status.COMPLETE,r.route.status);
        var route=r.route.fastest().orElseThrow();
        assertEquals(Set.of(11905),route.owned);
        assertEquals(0,route.cash,1e-8);
        assertTrue(route.loaded.get(11905)>0);
        var poor=ProgressionPreviewCalls.style(xp,76,lv,false,snap,Map.of(),prices,34,true,false,false,PrayerBonuses.NONE,1,0,null,99,false,10000,10000);
        assertEquals(Status.NO_FEASIBLE_ROUTE,poor.route.status);
    }
    @Test public void exactEnhancedAndOrnamentedActivationPairs(){
        for(int[] pair:new int[][]{{22288,22290},{22292,22294},{33326,33328},{33314,33316},{33318,33320},{25731,25733},{27788,27785},{27679,27676}}){
            int charged=pair[0],base=pair[1];
            var q=ProgressionAcquisition.charged(charged,Map.of(),Set.of(base),null);
            assertNotNull("charge "+charged,q);
            assertEquals(Set.of(base),q.requiredComponents);
            assertEquals(0,q.buy);assertTrue(q.componentCredits.isEmpty());
            assertNull(ProgressionAcquisition.charged(charged,Map.of(base,100L),Set.of(),null));
            var material=PrepaidCharges.materials(charged);
            var c=new ChargeUse(charged,1,material,PrepaidCharges.gp(charged));
            var kit=new Kit("active",Set.of(charged),l->new Rate(830,PrepaidCharges.gp(charged),material,c));
            var stock=new HashMap<>(q.minimumStock);
            q.reservedStock.forEach((id,amount)->stock.merge(id,amount,Double::sum));
            var r=search(0,2,List.of(kit),Set.of(base),PrepaidCharges.gp(charged),Map.of(charged,q),stock,Map.of(),false,1000);
            assertEquals("charge "+charged,Status.COMPLETE,r.status);
            var best=r.fastest().orElseThrow();
            assertEquals(Set.of(charged),best.owned);assertEquals(.9,best.loaded.get(charged),1e-8);
            assertEquals(0,best.cash,1e-8);
            assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(kit),Set.of(),100000,Map.of(charged,q),stock,Map.of(),false,1000).status);
        }
    }
    @Test public void scytheStatesRemainUsableButNotChargeEquivalent(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99);
        for(int[] pair:new int[][]{{22325,22486},{25736,25738},{25739,25741}}){
            var a=GearCatalog.ITEMS.get(pair[0]);var b=GearCatalog.ITEMS.get(pair[1]);
            assertNotNull(b);assertEquals(80,b.a);assertEquals(90,b.s);
            assertEquals(pair[1],GearCatalog.purchaseId(a));assertFalse(GearCatalog.chargedScythe(b));
            assertNotEquals(GearCatalog.equivalentId(a.id),GearCatalog.equivalentId(b.id));
            var charged=new CrabOptimizer.Gear(a,70,125,30,75);
            var empty=new CrabOptimizer.Gear(b,50,75,10,50);
            var x=CrabOptimizerCalls.score(List.of(charged),a.styles.get(1),lv,TrainingMath.Skill.STRENGTH,1);
            var y=CrabOptimizerCalls.score(List.of(empty),b.styles.get(1),lv,TrainingMath.Skill.STRENGTH,1);
            assertTrue(x.xp>y.xp);assertTrue(y.xp>0);
            assertTrue(TrainingResources.melee(y,1,false,false,0).lines().isEmpty());
            var q=ProgressionAcquisition.melee(new UpgradePlanner.Quote(charged,200,false,0),Set.of(b.id));
            assertEquals(Set.of(b.id),q.requiredComponents);
            assertEquals(Map.of(565,200.0,22446,1.0),q.minimumStock);
            var c=new ChargeUse(a.id,10,PrepaidCharges.materials(a.id),0);
            var kit=new Kit("charged",Set.of(a.id),l->new Rate(830,0,Map.of(565,20.0,22446,.1),c));
            var route=search(0,3,List.of(kit),Set.of(b.id),0,Map.of(a.id,q),q.minimumStock,Map.of(),false,1000).fastest().orElseThrow();
            assertEquals(Set.of(a.id),route.owned);assertEquals(100-174.0/83,route.loaded.get(a.id),1e-8);
            assertEquals(0,route.cash,0);
        }
    }
    @Test public void ownedBlowpipeAndEtherActivationRetainMandatoryMaterials(){
        var q=ProgressionAcquisition.charged(22555,Map.of(),Set.of(22552),null);
        assertEquals(Map.of(21820,1000.0),q.reservedStock);
        assertEquals(Set.of(22552),q.requiredComponents);
        var kit=new Kit("ether",Set.of(22555),l->new Rate(830,0,Map.of(21820,1.0),new ChargeUse(22555,1,Map.of(21820,1.0),0)));
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(kit),Set.of(22552),0,Map.of(22555,q),Map.of(21820,1000.0),Map.of(),false,1000).status);
        assertEquals(Status.COMPLETE,search(0,2,List.of(kit),Set.of(22552),0,Map.of(22555,q),Map.of(21820,1001.0),Map.of(),false,1000).status);
        var lv=new GearCatalog.Levels(99,99,99,75,99,99);
        var snap=EquipmentSnapshot.empty().containers(Set.of(12924),Set.of());
        var r=ProgressionPreviewCalls.style(TrainingMath.xpForLevel(76)-1,76,lv,true,snap,Map.of(),Map.of(12934,10L,11230,20L),30,true,false,false,PrayerBonuses.NONE,1,11230,null,99,false,10000,10000);
        assertEquals(Status.COMPLETE,r.route.status);
        assertEquals(Set.of(12926),r.route.fastest().orElseThrow().owned);
        assertEquals(0,r.route.fastest().orElseThrow().cash,1e-8);
    }
    @Test public void scytheRefillsRequireWholeBatchesAndRetainSurplus(){
        int id=22325;
        var c=new ChargeUse(id,1010,PrepaidCharges.materials(id),0);
        var kit=new Kit("scythe",Set.of(id),l->new Rate(830,0,Map.of(565,2020.0,22446,10.1),c));
        // Level one stage is 0.1h; one hundred and one attacks.
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(kit),Set.of(id),0,Map.of(),Map.of(565,202.0,22446,2.0),Map.of(),false,1000).status);
        var r=search(0,2,List.of(kit),Set.of(id),0,Map.of(),Map.of(565,400.0,22446,2.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(99,r.loaded.get(id),1e-8);assertEquals(0,r.stock.get(565),1e-8);assertEquals(0,r.stock.get(22446),1e-8);
        var charged=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(id),70,125,30,75);
        var q=ProgressionAcquisition.melee(new UpgradePlanner.Quote(charged,200,false,0),Set.of(22486));
        var fresh=search(0,2,List.of(kit),Set.of(22486),0,Map.of(id,q),Map.of(565,400.0,22446,2.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(99,fresh.loaded.get(id),1e-8);assertEquals(0,fresh.stock.get(565),1e-8);
    }
    @Test public void verifiedCapacityLimitsRejectImpossiblePrepaidBalances(){
        for(int id:new int[]{11905,11907,12899,33314,33322,33323}){
            assertEquals(2500,PrepaidCharges.capacity(id));
            assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse(id+"=2501"));
        }
        for(int id:new int[]{22288,22292,33318,33326,22323,25731,27275,28585,22325,25736,25739}){
            assertEquals(Map.of(id,20000.0),PrepaidCharges.parse(id+"=20000"));
            assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse(id+"=20001"));
        }
    }
    @Test public void enhancedTridentPreviewKeepsExactVariant(){
        var lv=new GearCatalog.Levels(99,99,99,99,75,99,Map.of());
        var snap=EquipmentSnapshot.empty().containers(Set.of(22290),Set.of());
        var prices=Map.of(560,10L,562,10L,554,1L);
        var r=ProgressionPreviewCalls.style(TrainingMath.xpForLevel(76)-1,76,lv,false,snap,Map.of(),prices,35,true,false,false,PrayerBonuses.NONE,1,0,null,99,false,10000,10000);
        assertEquals(Status.COMPLETE,r.route.status);
        assertEquals(Set.of(22288),r.route.fastest().orElseThrow().owned);
    }
}
