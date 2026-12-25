package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;

public class TrainingResourcesTest {
    private static double rate(ResourceLedger ledger,String key){
        return ledger.lines().stream().filter(l->l.key.equals(key)).findFirst().orElseThrow().rate;
    }
    private static Plan plan(boolean range,Spell spell,int weapon,int ammo,int cape,int shield,Map<Integer,Long> prices){
        var kit=new EnumMap<GearSlot,Item>(GearSlot.class);
        kit.put(GearSlot.WEAPON,WeaponFixtureInputsTest.weapon(weapon,range));
        if(ammo!=0)kit.put(GearSlot.AMMO,ITEMS.get(ammo));
        if(cape!=0)kit.put(GearSlot.CAPE,ITEMS.get(cape));
        if(shield!=0)kit.put(GearSlot.SHIELD,ITEMS.get(shield));
        var p=score(kit,range,XpBenchmark.MAX,false,PrayerBonuses.NONE,.8,spell,0,prices);
        assertNotNull("weapon "+weapon,p);return p;
    }
    @Test public void rangedRecoveryAndLoadedBlowpipeAreSeparate(){
        var prices=Map.of(882,10L,11230,50L,12934,100L);
        var bow=plan(true,null,861,882,22109,0,prices);
        var ledger=TrainingResources.style(bow,true,XpBenchmark.MAX,false,.8,prices);
        double attacks=TrainingUpkeep.attacks(bow.result.getAttackSpeed(),.8);
        assertEquals(attacks*.2,rate(ledger,"item:882"),1e-8);
        assertEquals(bow.upkeep,ledger.replacementCost(prices),1e-8);
        var pipe=plan(true,null,12926,11230,22109,0,prices);
        var pipeLedger=TrainingResources.style(pipe,true,XpBenchmark.MAX,false,.8,prices);
        double shots=TrainingUpkeep.attacks(pipe.result.getAttackSpeed(),.8);
        assertEquals(shots*.2,rate(pipeLedger,"pool:darts"),1e-8);
        assertEquals(shots*2/3,rate(pipeLedger,"pool:scales"),1e-8);
        assertEquals(shots,pipeLedger.readyLines().stream().filter(l->l.key.equals("pool:scales")).findFirst().orElseThrow().rate,1e-8);
        assertEquals(shots*2/3,rate(pipeLedger,"item:12934"),1e-8);
        assertEquals(pipe.upkeep,pipeLedger.replacementCost(prices),1e-8);
    }
    @Test public void staffAndTomeSuppliesMatchExistingCostModel(){
        var prices=Map.of(558,3L,554,7L,556,5L,20718,200L);
        var p=plan(false,Spell.FIRE_STRIKE,1381,0,0,20714,prices);
        var ledger=TrainingResources.style(p,false,XpBenchmark.MAX,false,.8,prices);
        double casts=TrainingUpkeep.attacks(p.result.getAttackSpeed(),.8);
        assertEquals(casts,rate(ledger,"item:558"),1e-8);
        assertEquals(casts/20,rate(ledger,"item:20718"),1e-8);
        assertEquals(casts,rate(ledger,"pool:tome"),1e-8);
        assertFalse(ledger.lines().stream().anyMatch(l->l.itemId==554||l.itemId==556));
        assertEquals(p.upkeep,ledger.replacementCost(prices),1e-8);
    }
    @Test public void poweredStaffReplacementAndLoadedCharges(){
        var prices=Map.of(560,100L,562,10L,554,4L,12934,30L,565,200L,31111,500L);
        for(int id:new int[]{11905,12899,22323,31113}){
            var p=plan(false,null,id,0,0,0,prices);
            var ledger=TrainingResources.style(p,false,XpBenchmark.MAX,false,.8,prices);
            double casts=TrainingUpkeep.attacks(p.result.getAttackSpeed(),.8);
            assertEquals(casts,rate(ledger,"pool:weapon"),1e-8);
            assertEquals(p.upkeep-(id==11905?10*casts:0),ledger.replacementCost(prices),1e-7);
            assertEquals(p.upkeep,ledger.modeledCost(prices),1e-7);
        }
    }
    @Test public void scytheAndTarQuantities(){
        var lv=XpBenchmark.MAX;
        for(int id:new int[]{22325,10149,22545}){
            var w=GearCatalog.ITEMS.get(id);
            var gear=new CrabOptimizer.Gear(w,80,80,80,80);
            var result=CrabOptimizerCalls.score(List.of(gear),w.styles.get(0),lv,TrainingMath.Skill.STRENGTH,.8);
            var ledger=TrainingResources.melee(result,.8,false,false,0);
            double attacks=TrainingUpkeep.attacks(result.ticks,.8);
            if(id==22325){
                double expected=attacks*CrabOptimizer.scytheChargeProbability(result.accuracy,result.maxHit);
                assertEquals(2*expected,rate(ledger,"item:565"),1e-8);
                assertEquals(expected/100,rate(ledger,"item:22446"),1e-8);
            }else if(id==10149)assertEquals(attacks,rate(ledger,"item:10142"),1e-8);
            else assertEquals(attacks,rate(ledger,"item:21820"),1e-8);
        }
    }
    @Test public void sharedResourceRatesAndObservedSnapshot(){
        var l=new ResourceLedger().item(554,"Fire",60).item(554,"Fire",30).pool("weapon","Loaded",20);
        assertEquals(90,rate(l,"item:554"),0);
        var resource=l.lines().get(0);
        assertEquals(135,l.required(resource,1.5),0);
        assertEquals(2,l.hours(resource,180),0);
        assertTrue(Double.isNaN(l.hours(resource,-1)));
        assertEquals(360,l.replacementCost(Map.of(554,4L)),0);
        assertTrue(Double.isNaN(l.replacementCost(Map.of())));
        l.gp(50);assertEquals(410,l.modeledCost(Map.of(554,4L)),0);
        l.unknown("Unverified degradation");assertTrue(Double.isNaN(l.modeledCost(Map.of(554,4L))));
        assertEquals(360,l.replacementCost(Map.of(554,4L)),0);
        var snap=EquipmentSnapshot.empty().withCarriedSupplies(Map.of(554,180L),true);
        assertEquals(180,snap.carriedCount(554));
        assertEquals(0,snap.carriedCount(565));
        assertEquals(180,snap.bank(Set.of()).carriedCount(554));
        assertEquals(180,snap.forgetBank().carriedCount(554));
        assertEquals(-1,snap.containers(Set.of(),Set.of()).carriedCount(554));
    }
}
