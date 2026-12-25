package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class ProgressionAcquisitionTest {
    @Test public void starterMinimumOverlapsRecurringConsumptionAndIsPaidOnlyOnce(){
        var q=new Quote(100,-1,Map.of(560,1.0),"starter",10,560);
        var k=new Kit("staff",Set.of(1),l->new Rate(830,100,Map.of(560,10.0)));
        var r=search(0,3,List.of(k),Set.of(),1000,Map.of(1,q),Map.of(560,1.0),Map.of(560,100L),false,1000);
        var route=r.fastest().orElseThrow();
        assertEquals(10,route.steps.get(0).spend,1e-8);
        assertEquals(100,route.steps.get(0).acquisition,0);
        assertEquals("starter",route.steps.get(0).acquisitions.get(1));
        assertTrue(route.steps.get(1).acquisitions.isEmpty());
        assertEquals(91.0/830*1100,route.steps.get(1).spend,1e-8);
    }
    @Test public void partialStageStillRequiresWholeStarterBatch(){
        var q=new Quote(100,-1,Map.of(560,1.0),"starter",10,560);
        var k=new Kit("staff",Set.of(1),l->new Rate(830,100,Map.of(560,10.0)));
        var r=search(82,2,List.of(k),Set.of(),209,Map.of(1,q),Map.of(),Map.of(560,100L),false,100);
        assertEquals(Status.NO_FEASIBLE_ROUTE,r.status);
        var good=search(82,2,List.of(k),Set.of(),210,Map.of(1,q),Map.of(),Map.of(560,100L),false,100).fastest().orElseThrow();
        assertEquals(110,good.steps.get(0).spend,1e-8);
    }
    @Test public void freshStaffRecipeHonorsCraftingRequirementAndActualRawQuote(){
        var raw=Map.of(11791,100L,12932,200L,12902,500L);
        var low=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("crafting",58));
        var high=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("crafting",59));
        assertEquals(500,ProgressionAcquisitionCalls.staff(12902,raw,low,true).buy);
        var crafted=ProgressionAcquisitionCalls.staff(12902,raw,high,true);
        assertEquals(300,crafted.buy);assertEquals(-1,crafted.netSale);
        assertFalse(crafted.acquisitionLabel.isEmpty());
        assertNull(ProgressionAcquisition.charged(11905,Map.of(11905,100L)));
        assertEquals(100,ProgressionAcquisition.charged(11905,Map.of(11908,100L)).buy);
    }
    @Test public void poweredStaffCanBeAcquiredThroughSnapshotPreview(){
        var lv=new GearCatalog.Levels(99,99,99,99,75,99,Map.of());
        int xp=TrainingMath.xpForLevel(76)-1;
        var snap=EquipmentSnapshot.empty();
        var prices=Map.of(11908,100L,560,10L,562,10L,554,1L);
        var r=ProgressionPreviewCalls.style(xp,76,lv,false,snap,prices,prices,125,true,false,false,PrayerBonuses.NONE,1,0,null,99,false,10000,10000);
        assertEquals(Status.NO_FEASIBLE_ROUTE,r.route.status); // 100 + 25 runes + 10 GP.
        r=ProgressionPreviewCalls.style(xp,76,lv,false,snap,prices,prices,135,true,false,false,PrayerBonuses.NONE,1,0,null,99,false,10000,10000);
        var best=r.route.fastest().orElseThrow();
        assertEquals(Set.of(11905),best.owned);assertEquals(0,best.cash,1e-8);
        assertTrue(ProgressionDialog.describe(r).contains("load minimum cast materials"));
    }
    @Test public void meleePreviewFundsUpgradeWithExplicitNetResaleAndModelsPrayer(){
        var lv=new GearCatalog.Levels(70,99,99,99,99,99,Map.of("prayer",99));
        var starter=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4587),8,67,0,66);
        var whip=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4151),0,82,0,82);
        var snap=EquipmentSnapshot.empty().containers(Set.of(4587),Set.of());
        var quotes=List.of(new UpgradePlanner.Quote(starter,100),new UpgradePlanner.Quote(whip,200));
        int xp=TrainingMath.xpForLevel(71)-1;
        var result=ProgressionPreviewCalls.melee(xp,71,lv,TrainingMath.Skill.ATTACK,snap,List.of(starter),quotes,Map.of(),Map.of(),102,true,false,true,false,1,CrabOptimizer.Boost.NONE,false,0,0,1000,10000);
        var best=result.route.fastest().orElseThrow();
        assertEquals(Set.of(4151),best.steps.get(0).bought);
        assertEquals(Set.of(4587),best.steps.get(0).sold);
        assertEquals(98,best.steps.get(0).proceeds,0);
        assertTrue(ProgressionDialog.describe(result).contains("Sell (assumed)"));
        var noSale=ProgressionPreviewCalls.melee(xp,71,lv,TrainingMath.Skill.ATTACK,snap,List.of(starter),quotes,Map.of(),Map.of(),102,true,false,false,false,1,CrabOptimizer.Boost.NONE,false,0,0,1000,10000);
        assertTrue(noSale.route.fastest().orElseThrow().steps.get(0).bought.isEmpty());
        var prayer=ProgressionPreviewCalls.melee(xp,71,lv,TrainingMath.Skill.ATTACK,snap,List.of(starter),quotes,Map.of(),Map.of(2434,100L),1000,false,false,false,false,1,CrabOptimizer.Boost.PIETY,false,0,0,1000,10000);
        assertTrue(prayer.catalog.kits.get(0).rateAt.apply(70).physical.get(2434)>0);
    }
    @Test public void activationEtherIsReservedNotOverlappedWithConsumedEther(){
        var q=ProgressionAcquisition.charged(22555,Map.of(22552,100L));
        assertEquals(Map.of(21820,1000.0),q.reservedStock);
        assertEquals(Map.of(21820,1.0),q.minimumStock);
        var k=new Kit("sceptre",Set.of(22555),l->new Rate(830,0,Map.of(21820,100.0)));
        var r=search(0,3,List.of(k),Set.of(),100,Map.of(22555,q),Map.of(21820,1021.0),Map.of(),false,1000);
        var best=r.fastest().orElseThrow();
        assertEquals(11,best.stock.get(21820)+91.0/830*100,1e-8);
        assertEquals(0,best.steps.get(1).acquisition,0);
        var shortStock=search(0,2,List.of(k),Set.of(),100,Map.of(22555,q),Map.of(21820,1009.0),Map.of(),false,1000);
        assertEquals(Status.NO_FEASIBLE_ROUTE,shortStock.status);
    }
    @Test public void ownedBaseIsConsumedAndNotPurchasedTwice(){
        var q=ProgressionAcquisition.charged(11905,Map.of(11908,100L));
        var k=new Kit("staff",Set.of(11905),l->new Rate(830,100,Map.of(560,10.0,562,10.0,554,50.0)));
        var r=search(0,2,List.of(k),Set.of(11908),10,Map.of(11905,q),
            Map.of(560,1.0,562,1.0,554,5.0),Map.of(),false,1000);
        var best=r.fastest().orElseThrow();
        assertEquals(Set.of(11905),best.owned);
        assertEquals(0,best.steps.get(0).acquisition,0);
        assertTrue(best.steps.get(0).acquisitions.get(11905).contains("base consumed"));
    }
    @Test public void freshPurchaseRemainsAnAlternativeToPreserveOwnedBase(){
        var q=ProgressionAcquisition.charged(11905,Map.of(11908,100L));
        var k=new Kit("charged",Set.of(11905),l->l==1?new Rate(830,100,Map.of(560,10.0,562,10.0,554,50.0)):null);
        var base=new Kit("base",Set.of(11908),Set.of(11908),l->l==2?new Rate(1000,0,Map.of()):null);
        var r=search(0,3,List.of(k,base),Set.of(11908),110,Map.of(11905,q),Map.of(560,1.0,562,1.0,554,5.0),Map.of(),false,1000);
        var best=r.fastest().orElseThrow();
        assertEquals(Set.of(11905,11908),best.owned);
        assertEquals(100,best.steps.get(0).acquisition,0);
    }
    @Test public void ownedUnchargedBaseCanBeUsedByPreviewWithinStarterOnlyBudget(){
        var lv=new GearCatalog.Levels(99,99,99,99,75,99,Map.of());
        int xp=TrainingMath.xpForLevel(76)-1;
        var snap=EquipmentSnapshot.empty().containers(Set.of(11908),Set.of());
        var prices=Map.of(11908,100L,560,10L,562,10L,554,1L);
        var r=ProgressionPreviewCalls.style(xp,76,lv,false,snap,prices,prices,35,true,false,false,PrayerBonuses.NONE,1,0,null,99,false,10000,10000);
        var best=r.route.fastest().orElseThrow();
        assertEquals(Set.of(11905),best.owned);assertEquals(0,best.cash,1e-8);
    }
    @Test public void freshBlowpipeRequiresScaleAndSelectedDartEvenForPartialStage(){
        var lv=new GearCatalog.Levels(99,99,99,75,99,99,Map.of());
        int xp=TrainingMath.xpForLevel(76)-1;
        var raw=Map.of(12924,100L,12934,10L,11230,20L);
        var snap=EquipmentSnapshot.empty();
        var insufficient=ProgressionPreviewCalls.style(xp,76,lv,true,snap,raw,raw,129,true,false,false,PrayerBonuses.NONE,1,11230,null,99,false,10000,10000);
        assertEquals(Status.NO_FEASIBLE_ROUTE,insufficient.route.status);
        var r=ProgressionPreviewCalls.style(xp,76,lv,true,snap,raw,raw,130,true,false,false,PrayerBonuses.NONE,1,11230,null,99,false,10000,10000);
        assertEquals(0,r.route.fastest().orElseThrow().cash,1e-8);
        assertEquals(Set.of(12926),r.route.fastest().orElseThrow().owned);
    }
    @Test public void crystalRecipesShareActualSeedsAndShardsAcrossKitAndStages(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("elves",1,"smithing",99,"crafting",99));
        var helm=ProgressionAcquisition.shared(23971,Map.of(),lv);
        var legs=ProgressionAcquisition.shared(23979,Map.of(),lv);
        assertEquals(0,helm.buy);assertEquals(Map.of(23956,1.0,23962,50.0),helm.reservedStock);
        assertEquals(Map.of(23956,2.0,23962,100.0),legs.reservedStock);
        var kits=List.of(new Kit("helm",Set.of(23971),l->l==1?new Rate(830,0,Map.of()):null),
            new Kit("helm and legs",Set.of(23971,23979),l->l==2?new Rate(830,0,Map.of()):null));
        var quotes=Map.of(23971,helm,23979,legs);
        var insufficient=search(0,3,kits,Set.of(),0,quotes,Map.of(23956,3.0,23962,149.0),Map.of(),false,1000);
        assertEquals(Status.NO_FEASIBLE_ROUTE,insufficient.status);
        var good=search(0,3,kits,Set.of(),0,quotes,Map.of(23956,3.0,23962,150.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(0,good.stock.get(23962),0);assertEquals(0,good.stock.get(23956),0);
        assertEquals(Set.of(23979),good.steps.get(1).bought);
        var low=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("elves",1));
        assertEquals(110.0,ProgressionAcquisition.shared(23971,Map.of(),low).reservedStock.get(23962),0);
    }
    @Test public void treadsUsesFreshComponentsAndReservedTearsNotIndependentDiscounts(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("runecraft",60));
        var raw=Map.of(31088,100L,13239,200L,13237,300L,13235,400L);
        var quote=ProgressionAcquisition.shared(31097,raw,lv);
        assertEquals(1000,quote.buy);assertEquals(12000.0,quote.reservedStock.get(31111),0);
        var k=new Kit("treads and other recipe",Set.of(31097,1),l->new Rate(830,0,Map.of()));
        var other=new Quote(1,-1,Map.of(),Map.of(31111,1.0),"other recipe",0,0);
        var q=Map.of(31097,quote,1,other);
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(k),Set.of(),1001,q,Map.of(31111,12000.0),Map.of(),false,1000).status);
        assertEquals(0,search(0,2,List.of(k),Set.of(),1001,q,Map.of(31111,12001.0),Map.of(),false,1000).fastest().orElseThrow().cash,0);
        assertNull(ProgressionAcquisition.shared(31097,raw,new GearCatalog.Levels(99,99,99,99,99,99,Map.of())));
    }
    @Test public void meleeCanonicalChargeBatchUsesRawBaseQuote(){
        var scythe=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(22325),0,125,0,75);
        var scytheQuote=ProgressionAcquisition.melee(new UpgradePlanner.Quote(scythe,999999,false,100));
        assertEquals(100,scytheQuote.buy);assertEquals(22486,scytheQuote.baseId);
        assertEquals(Map.of(565,200.0,22446,1.0),scytheQuote.minimumStock);
        var obl=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(34715),0,0,150,100);
        var q=ProgressionAcquisition.melee(new UpgradePlanner.Quote(obl,1000,false,200));
        assertEquals(200,q.buy);assertEquals(34717,q.baseId);
        assertEquals(Map.of(34669,1.0,561,60.0,560,60.0),q.minimumStock);
        assertNull(ProgressionAcquisition.melee(new UpgradePlanner.Quote(scythe,1000)));
        var k=new Kit("scythe",Set.of(22325),l->new Rate(830,0,Map.of(565,20.0,22446,.1)));
        var r=search(0,2,List.of(k),Set.of(22486),0,Map.of(22325,scytheQuote),Map.of(565,200.0,22446,1.0),Map.of(),false,1000);
        assertEquals(Set.of(22325),r.fastest().orElseThrow().owned);
        assertEquals(0,r.fastest().orElseThrow().stock.get(565),0);
    }
    @Test public void ownedTreadsComponentsAreConsumedOnceAndCanBeRetainedInstead(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("runecraft",60));
        var raw=Map.of(31088,100L,13239,200L,13237,300L,13235,400L);
        var q=ProgressionAcquisition.shared(31097,raw,lv);
        var k=new Kit("treads",Set.of(31097),l->new Rate(830,0,Map.of()));
        var r=search(0,2,List.of(k),Set.of(31088,13239,13237),400,Map.of(31097,q),
            Map.of(31111,12000.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(Set.of(31097),r.owned);assertEquals(400,r.steps.get(0).acquisition,0);assertEquals(0,r.cash,0);
        assertTrue(r.steps.get(0).acquisitions.get(31097).contains("Consume owned components"));
        assertEquals(400,q.minimumCapital(Set.of(31088,13239,13237)));
        var keepBoots=new Kit("treads and component",Set.of(31097,13239),l->new Rate(830,0,Map.of()));
        var impossible=search(0,2,List.of(keepBoots),Set.of(31088,13239,13237),400,Map.of(31097,q),
            Map.of(31111,12000.0),Map.of(),false,1000);
        assertEquals(Status.NO_FEASIBLE_ROUTE,impossible.status);
    }
    @Test public void sharedStaffCannotBeConsumedForTwoOutputsOrAlsoSold(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("crafting",59));
        var raw=Map.of(11791,100L,12932,200L,12902,500L,13256,300L,22296,500L);
        var toxic=ProgressionAcquisitionCalls.staff(12902,raw,lv,true);
        var light=ProgressionAcquisitionCalls.staff(22296,raw,lv,true);
        var q=Map.of(12902,toxic,22296,light,11791,new Quote(100,98));
        var both=new Kit("both",Set.of(12902,22296),l->new Rate(830,0,Map.of()));
        var notEnough=search(0,2,List.of(both),Set.of(11791,12932,13256),0,q,Map.of(),Map.of(),true,1000);
        assertEquals(Status.NO_FEASIBLE_ROUTE,notEnough.status);
        var enough=search(0,2,List.of(both),Set.of(11791,12932,13256),100,q,Map.of(),Map.of(),true,1000).fastest().orElseThrow();
        assertEquals(Set.of(12902,22296),enough.owned);assertEquals(100,enough.steps.get(0).acquisition,0);
        assertTrue(enough.steps.get(0).sold.isEmpty());
    }
}
