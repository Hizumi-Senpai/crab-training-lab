package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class PrepaidChargesTest {
    @Test public void prepaidChargesOffsetOnlyMatchingWeaponAndCarryAcrossStages(){
        var charge=new ChargeUse(11905,10,Map.of(560,1.0),10);
        var kit=new Kit("trident",Set.of(11905),l->new Rate(830,100,Map.of(560,10.0),charge));
        // First level consumes one cast; next level consumes 91/83 casts.
        var r=search(0,3,List.of(kit),Set.of(11905),0,Map.of(),Map.of(),Map.of(),false,1000,true,Map.of(11905,3.0));
        var best=r.fastest().orElseThrow();
        assertEquals(0,best.cash,1e-8);
        assertEquals(3-174.0/83,best.loaded.get(11905),1e-8);
        assertEquals(0,best.steps.get(0).spend,1e-8);
        var other=search(0,2,List.of(kit),Set.of(11905,12899),0,Map.of(),Map.of(),Map.of(),false,1000,true,Map.of(12899,100.0));
        assertEquals(Status.NO_FEASIBLE_ROUTE,other.status);
    }
    @Test public void exhaustedPrepaidChargesDoNotCreateFreeRunesOrGp(){
        var charge=new ChargeUse(11905,10,Map.of(560,1.0),10);
        var kit=new Kit("trident",Set.of(11905),l->new Rate(830,100,Map.of(560,10.0),charge));
        var r=search(0,3,List.of(kit),Set.of(11905),100,Map.of(),Map.of(560,1.0),Map.of(560,20L),false,1000,true,Map.of(11905,1.0));
        var best=r.fastest().orElseThrow();
        assertEquals(0,best.loaded.get(11905),0);
        assertEquals(0,best.stock.get(560),0);
        assertEquals(100-(91.0/83*10)-(91.0/83-1)*20,best.cash,1e-8);
    }
    @Test public void manualEntryRequiresExactSupportedOwnedId(){
        assertEquals(Map.of(11905,250.0,34715,300.0),PrepaidCharges.parse("11905=250\n34715=300"));
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("11908=250"));
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("11905=1\n11905=2"));
        assertThrows(IllegalArgumentException.class,()->search(0,2,List.of(),Set.of(),100,Map.of(),Map.of(),Map.of(),false,1000,true,Map.of(11905,1.0)));
    }
    @Test public void ownedTridentPreviewCanTrainWithoutBuyingAlreadyLoadedRunes(){
        var lv=new GearCatalog.Levels(99,99,99,99,75,99,Map.of());
        int xp=TrainingMath.xpForLevel(76)-1;
        var snap=EquipmentSnapshot.empty().containers(Set.of(11905),Set.of());
        var r=ProgressionPreview.style(xp,76,lv,false,snap,Map.of(),Map.of(),0,false,false,false,
            PrayerBonuses.NONE,1,0,null,99,false,10000,10000,false,Map.of(11905,1.0));
        assertEquals(Status.COMPLETE,r.route.status);
        var best=r.route.fastest().orElseThrow();assertEquals(0,best.cash,1e-8);
        assertTrue(best.loaded.get(11905)<1);
        assertTrue(ProgressionDialog.describe(r).contains("Remaining prepaid charges"));
    }
    @Test public void purchasedScytheStarterSurplusCarriesBetweenStages(){
        var q=ProgressionAcquisition.melee(new UpgradePlanner.Quote(
            new CrabOptimizer.Gear(GearCatalog.ITEMS.get(22325),0,125,0,75),1000,false,100));
        var charge=new ChargeUse(22325,10,Map.of(565,2.0,22446,.01),0);
        var k=new Kit("scythe",Set.of(22325),l->new Rate(830,0,Map.of(565,20.0,22446,.1),charge));
        var r=search(0,3,List.of(k),Set.of(),100,Map.of(22325,q),Map.of(565,200.0,22446,1.0),Map.of(),false,1000);
        var best=r.fastest().orElseThrow();
        assertEquals(0,best.cash,1e-8);assertEquals(100-174.0/83,best.loaded.get(22325),1e-8);
        assertEquals(0,best.stock.get(565),1e-8);assertEquals(0,best.steps.get(1).spend,1e-8);
    }
    @Test public void tridentStarterDoesNotOverlapUnrelatedRuneConsumption(){
        var q=ProgressionAcquisition.charged(11905,Map.of(11908,100L));
        var charge=new ChargeUse(11905,1,PrepaidCharges.materials(11905),10);
        var k=new Kit("trident",Set.of(11905),l->new Rate(830,10,Map.of(560,11.0,562,1.0,554,5.0),charge));
        var r=search(0,2,List.of(k),Set.of(),100,Map.of(11905,q),Map.of(560,1.0,562,1.0,554,5.0),Map.of(),false,1000);
        assertEquals(Status.NO_FEASIBLE_ROUTE,r.status); // missing extra unrelated rune and GP
        var ok=search(0,2,List.of(k),Set.of(),110,Map.of(11905,q),Map.of(560,2.0,562,1.0,554,5.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(.9,ok.loaded.get(11905),1e-8);assertEquals(0,ok.cash,1e-8);assertEquals(0,ok.stock.get(560),1e-8);
    }
    @Test public void aliasesFollowSameRecipeButRetainExactOwnership(){
        assertEquals(PrepaidCharges.materials(11905),PrepaidCharges.materials(33323));
        assertEquals(10,PrepaidCharges.gp(33323),0);
        assertEquals(PrepaidCharges.materials(22323),PrepaidCharges.materials(25731));
        assertEquals(Map.of(27616,1.0),PrepaidCharges.materials(30434));
        assertEquals(Map.of(33323,10.0),PrepaidCharges.parse("33323=10"));
        assertThrows(IllegalArgumentException.class,()->search(0,2,List.of(),Set.of(11905),100,Map.of(),Map.of(),Map.of(),false,100,true,Map.of(33323,10.0)));
    }
}
