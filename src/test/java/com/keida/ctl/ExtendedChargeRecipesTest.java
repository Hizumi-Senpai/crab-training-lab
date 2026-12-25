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

public class ExtendedChargeRecipesTest {
    static final GearCatalog.Levels MAX=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("elves",1,"roving",1,"agility",99,"prayer",99));
    static Kit chargeKit(int id,int key,int material,double rate){
        return new Kit("charge "+id,Set.of(id),l->new Rate(830,0,Map.of(material,rate),null,
            List.of(new ChargeUse(id,key,rate*20,Map.of(material,.05),0))));
    }
    @Test public void eyeRecipeAlternativesPayActualStarterAndRetainSurplus(){
        var q=ProgressionAcquisition.charged(31113,Map.of(),Set.of(31115),null);
        assertNotNull(q);assertEquals(2,q.variants().size());
        var rate=new Rate(830,0,Map.of(31111,1.0),new ChargeUse(31113,1,Map.of(31111,1.0),0));
        var kit=new Kit("eye",Set.of(31113),l->rate);
        // No tears or quote: load using runes and consume the paid charge.
        var r=search(0,2,List.of(kit),Set.of(31115),0,Map.of(31113,q),
            Map.of(560,2.0,562,1.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(Set.of(31113),r.owned);assertEquals(.9,r.loaded.get(31113),1e-8);
        assertEquals(0,r.stock.get(560),0);assertEquals(0,r.cash,0);
        assertTrue(r.steps.get(0).acquisitions.get(31113).contains("death and chaos"));
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(kit),Set.of(31115),0,Map.of(31113,q),
            Map.of(560,1.0,562,1.0),Map.of(),false,1000).status);
    }
    @Test public void eyeLoadedPreviewWorksWithoutMarketQuote(){
        int xp=TrainingMath.xpForLevel(84)-1;
        var lv=new GearCatalog.Levels(99,99,99,99,83,99,Map.of());
        var snap=EquipmentSnapshot.empty().containers(Set.of(31113),Set.of());
        var r=ProgressionPreview.style(xp,84,lv,false,snap,Map.of(),Map.of(),0,false,false,false,PrayerBonuses.NONE,1,0,null,99,false,10000,10000,false,PrepaidCharges.parse("31113=1"));
        assertEquals(Status.COMPLETE,r.route.status);assertTrue(r.route.fastest().orElseThrow().loaded.get(31113)>0);
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("31113=50001"));
    }
    @Test public void tomeWholePagesAndInitialCapacityStaySeparate(){
        int id=20714,page=20718;
        var kit=chargeKit(id,id,page,1);
        var owned=Set.of(id);
        var r=search(0,3,List.of(kit),owned,100,Map.of(),Map.of(),Map.of(page,100L),false,1000).fastest().orElseThrow();
        assertEquals(0,r.cash,1e-8);
        assertEquals(20-174.0/83*2,r.loaded.get(id),1e-8);
        assertEquals(0,r.steps.get(1).spend,0);
        var q=ProgressionAcquisition.charged(id,Map.of(),Set.of(20716),Spell.FIRE_STRIKE);
        var fresh=search(0,2,List.of(kit),Set.of(20716),0,Map.of(id,q),Map.of(page,1.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(Set.of(id),fresh.owned);assertEquals(18,fresh.loaded.get(id),1e-8);
        assertEquals(0,fresh.stock.get(page),1e-8);
    }
    @Test public void searingPagePoolCannotCreditOrdinaryPages(){
        int id=20714,searing=28931,plain=20718,key=PrepaidCharges.tomeKey(id,searing);
        var kit=chargeKit(id,key,searing,1);
        var normal=PrepaidCharges.parse("20714=20");
        var special=PrepaidCharges.parse("20714:28931=20");
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("20714=20\n20714:28931=20"));
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(kit),Set.of(id),0,Map.of(),Map.of(),Map.of(plain,1L),false,1000,true,normal).status);
        var r=search(0,2,List.of(kit),Set.of(id),0,Map.of(),Map.of(),Map.of(),false,1000,true,special).fastest().orElseThrow();
        assertEquals(18,r.loaded.get(key),1e-8);
        var switched=search(0,2,List.of(kit),Set.of(id),100,Map.of(),Map.of(),Map.of(searing,100L),false,1000,true,normal).fastest().orElseThrow();
        assertFalse(switched.loaded.containsKey(id));assertEquals(18,switched.loaded.get(key),1e-8);
    }
    @Test public void nonconsumingTomeSpellStillNeedsCharge(){
        var kit=new Kit("rune supply",Set.of(20714),l->new Rate(830,0,Map.of()));
        var r=search(0,3,List.of(kit),Set.of(20714),100,Map.of(),Map.of(),Map.of(20718,100L),false,1000).fastest().orElseThrow();
        assertEquals(20,r.loaded.get(20714),0);assertEquals(0,r.cash,0);
        assertEquals(0,r.steps.get(1).spend,0);
    }
    @Test public void wholeTeleportSeedExchangeRetainsShardsAndDoesNotDoubleSpend(){
        int shard=CraftingLedger.SHARDS,seed=23959;
        var kit=new Kit("crystal",Set.of(23971,23979),l->new Rate(830,0,Map.of(shard,10.0),null,List.of(
            new ChargeUse(23971,500,Map.of(shard,.01),0),new ChargeUse(23979,500,Map.of(shard,.01),0))));
        var owned=kit.gear;
        var r=search(0,2,List.of(kit),owned,100,Map.of(),Map.of(),Map.of(seed,100L),false,1000,true,Map.of(),4096,true).fastest().orElseThrow();
        assertEquals(148,r.stock.get(shard),1e-8);assertEquals(0,r.cash,0);
        assertEquals(50,r.loaded.get(23971),1e-8);assertEquals(50,r.loaded.get(23979),1e-8);
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(kit),owned,99,Map.of(),Map.of(),Map.of(seed,100L),false,1000,true,Map.of(),4096,true).status);
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(kit),owned,100,Map.of(),Map.of(),Map.of(seed,100L),false,1000).status);
        var stock=search(0,2,List.of(kit),owned,0,Map.of(),Map.of(seed,1.0),Map.of(),false,1000,true,Map.of(),4096,true).fastest().orElseThrow();
        assertEquals(0,stock.stock.get(seed),0);assertEquals(148,stock.stock.get(shard),0);
    }
    @Test public void preQuestCrystalBowDoesNotClaimShardRefill(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("roving",1,"agility",99));
        var p=score(Map.of(GearSlot.WEAPON,ITEMS.get(23983)),true,lv,false,PrayerBonuses.NONE,1,null,0,Map.of());
        assertNotNull(p);
        var rate=ProgressionCandidates.styleRate(p,TrainingResources.style(p,true,lv,false,1,Map.of()),lv,true,1,0);
        assertFalse(rate.known());
    }
}
