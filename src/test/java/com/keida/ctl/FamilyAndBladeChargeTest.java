package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import com.keida.ctl.ProgressionSearch.Status;

public class FamilyAndBladeChargeTest {
    private static final GearCatalog.Levels LV=new GearCatalog.Levels(99,98,99,99,99,99,Map.of("elves",1));
    private static CrabOptimizer.Gear blade(int id){
        return new CrabOptimizer.Gear(GearCatalog.ITEMS.get(id),55,100,0,93);
    }
    @Test public void questWeaponsAndEventRewardsKeepActualCombatProfiles(){
        var low=new GearCatalog.Levels(1,1,1,1,1,10);
        for(int id:new int[]{278,746,747,11709}){
            var e=GearCatalog.ITEMS.get(id);assertNotNull(e);assertTrue(low.permits(e));assertEquals(4,e.ticks);
        }
        var bow=ITEMS.get(11708);assertTrue(bow.ownedOnly());
        assertTrue(compatibleAmmo(ITEMS.get(882),bow));assertTrue(compatibleAmmo(ITEMS.get(884),bow));
        assertFalse(compatibleAmmo(ITEMS.get(886),bow));
        var p=score(Map.of(GearSlot.WEAPON,bow,GearSlot.AMMO,ITEMS.get(884)),true,LV,false,PrayerBonuses.NONE,1,null,0,Map.of());
        assertNotNull(p);assertEquals(5,p.result.getAttackSpeed());assertTrue(p.xp>0);
        var staff=ITEMS.get(11709);assertTrue(staff.ownedOnly());
        var magic=score(Map.of(GearSlot.WEAPON,staff),false,LV,false,PrayerBonuses.NONE,1,Spell.FIRE_STRIKE,0,Map.of());
        assertNotNull(magic);assertEquals(5,magic.result.getAttackSpeed());assertTrue(magic.xp>0);
        for(int id:new int[]{7806,7807,7808,7809,24617,24619,22516,23907,22547,27652,11707}){
            assertFalse(GearCatalog.ITEMS.containsKey(id));assertFalse(ITEMS.containsKey(id));
        }
    }
    @Test public void saeldorChargeCostAndReadinessDistinguishCorruption(){
        var prices=new TrainingUpkeep.Prices(0,0,0,0,0,0,0,0,0,0,Map.of(23959,1500000L));
        for(int id:new int[]{23995,24551,25870,25872,25874,25876,25878,25880,25882}){
            var gear=blade(id);var r=CrabOptimizerCalls.score(List.of(gear),gear.entry.styles.get(1),LV,TrainingMath.Skill.STRENGTH,.8);
            var ledger=TrainingResources.melee(r,.8,false,false,0);
            if(id==23995){
                assertEquals(120000,TrainingUpkeep.melee(r,prices,.8).weapon,1e-7);
                assertEquals(120000,ledger.replacementCost(prices.weaponPrices()),1e-7);
                assertEquals(1200,ledger.readyLines().get(0).rate,1e-7);
                assertTrue(Double.isNaN(TrainingUpkeep.melee(r,new TrainingUpkeep.Prices(0,0,0,0,0,0),.8).weapon));
            }else{assertEquals(0,TrainingUpkeep.melee(r,prices,.8).weapon,0);assertTrue(ledger.readyLines().isEmpty());}
        }
        assertEquals(Map.of(23995,20000.0),PrepaidCharges.parse("23995=20000"));
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("23995=20001"));
        assertThrows(IllegalArgumentException.class,()->PrepaidCharges.parse("24551=1"));
    }
    @Test public void saeldorRealProgressionUsesWholeShardsAndExplicitSeedExchange(){
        int id=23995,xp=TrainingMath.xpForLevel(99)-1;
        var gear=blade(id);
        var snap=EquipmentSnapshot.empty().containers(Set.of(id),Set.of()).withCarriedSupplies(Map.of(23962,1L),true);
        var a=preview(xp,snap,Map.of(),false,true,Map.of());
        assertEquals(Status.COMPLETE,a.route.status);
        var x=a.route.fastest().orElseThrow();
        assertEquals(0,x.cash,0);assertEquals(0,x.stock.get(23962),0);assertTrue(x.loaded.get(id)>99);
        assertEquals(Status.NO_FEASIBLE_ROUTE,preview(xp,snap,Map.of(),false,false,Map.of()).route.status);
        var prepaid=preview(xp,snap,Map.of(),false,false,Map.of(id,1.0));
        assertEquals(Status.COMPLETE,prepaid.route.status);
        assertTrue(prepaid.route.fastest().orElseThrow().loaded.get(id)<1);
        var seed=EquipmentSnapshot.empty().containers(Set.of(id),Set.of()).withCarriedSupplies(Map.of(4207,1L),true);
        var b=preview(xp,seed,Map.of(),true,true,Map.of());
        assertEquals(Status.COMPLETE,b.route.status);
        assertEquals(9,b.route.fastest().orElseThrow().stock.get(23962),0);
        assertTrue(b.route.fastest().orElseThrow().steps.get(0).supplyRecipe.contains("seed 4207"));
        assertEquals(Status.NO_FEASIBLE_ROUTE,preview(xp,seed,Map.of(),false,true,Map.of()).route.status);
    }
    private static ProgressionPreview.Result preview(int xp,EquipmentSnapshot snap,Map<Integer,Long> prices,boolean buy,boolean credit,Map<Integer,Double> loaded){
        return ProgressionPreview.melee(xp,99,LV,TrainingMath.Skill.STRENGTH,snap,List.of(blade(23995)),List.of(),Map.of(),prices,0,buy,credit,false,false,1,CrabOptimizer.Boost.NONE,false,0,0,10000,10000,Map.of(),loaded);
    }
}
