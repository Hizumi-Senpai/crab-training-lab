package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class ProgressionSearchTest {
    private static Kit kit(String name,int id,int unlock,double xp,double gp){
        return new Kit(name,Set.of(id),l->l<unlock?null:new Rate(xp,gp,Map.of()));
    }
    @Test public void cashAndUnlocksMayFavorSkippingIntermediateUpgrade(){
        var starter=kit("starter",1,1,100,0);
        var middle=kit("middle",2,1,180,0);
        var best=kit("best",3,2,1000,0);
        var quotes=Map.of(2,new Quote(60,30),3,new Quote(100,-1));
        var r=search(0,3,List.of(starter,middle,best),Set.of(1),100,quotes,Map.of(),Map.of(),true,10000);
        assertEquals(Status.COMPLETE,r.status);
        var route=r.fastest().orElseThrow();
        assertEquals("starter",route.steps.get(0).kit);
        assertEquals("best",route.steps.get(1).kit);
        assertEquals(Set.of(3),route.steps.get(1).bought);
        assertEquals(0,route.cash,0);
        assertEquals(83.0/100+91.0/1000,route.hours,1e-9);
    }
    @Test public void resaleIsOptionalAndUsesNetQuoteOnly(){
        var a=kit("old",1,1,100,0);var b=kit("new",2,2,500,0);
        var quotes=Map.of(1,new Quote(80,70),2,new Quote(100,-1));
        var with=search(0,3,List.of(a,b),Set.of(1),30,quotes,Map.of(),Map.of(),true,10000).fastest().orElseThrow();
        var without=search(0,3,List.of(a,b),Set.of(1),30,quotes,Map.of(),Map.of(),false,10000).fastest().orElseThrow();
        assertEquals(Set.of(1),with.steps.get(1).sold);
        assertEquals(Set.of(2),with.owned);
        assertTrue(with.hours<without.hours);
        assertEquals(0,with.cash,0);
    }
    @Test public void prepaidStockConsumedOnceAcrossStages(){
        var a=new Kit("bow",Set.of(1),l->new Rate(100,0,Map.of(10,100.0)));
        var r=search(0,3,List.of(a),Set.of(1),100,Map.of(),Map.of(10,100.0),Map.of(10,1L),false,1000);
        var route=r.fastest().orElseThrow();
        assertEquals(0,route.steps.get(0).spend,1e-9);
        assertEquals(74,route.steps.get(1).spend,1e-9);
        assertEquals(26,route.cash,1e-9);
        assertEquals(0,route.stock.get(10),0);
    }
    @Test public void retainedGearIsNotRepurchasedAndPartialLevelIsIntegrated(){
        var a=kit("a",1,1,100,0);
        var b=new Kit("b",Set.of(1,2),l->l<2?null:new Rate(200,0,Map.of()));
        var r=search(40,3,List.of(a,b),Set.of(1),100,Map.of(2,new Quote(100,50)),Map.of(),Map.of(),true,1000);
        var route=r.fastest().orElseThrow();
        assertEquals(Set.of(2),route.steps.get(1).bought);
        assertEquals(.43+.455,route.hours,1e-9);
    }
    @Test public void unknownPricesAndLimitsNeverProducePartialWinner(){
        var a=new Kit("bow",Set.of(1),l->new Rate(100,0,Map.of(10,100.0)));
        var noPrice=search(0,2,List.of(a),Set.of(1),100,Map.of(),Map.of(),Map.of(),false,100);
        assertEquals(Status.NO_FEASIBLE_ROUTE,noPrice.status);
        assertFalse(noPrice.fastest().isPresent());
        assertTrue(noPrice.excludedUnknown);
        var limit=search(0,3,List.of(a),Set.of(1),1000,Map.of(),Map.of(),Map.of(10,1L),false,2);
        assertEquals(Status.LIMIT,limit.status);
        assertFalse(limit.fastest().isPresent());
    }
    @Test public void retainedSuppliesCanEnableLaterFasterKit(){
        var cheap=kit("cheap",1,1,50,0);
        var fast=new Kit("fast",Set.of(2),l->new Rate(l==1?100:1000,0,Map.of(10,l==1?100.0:1000.0)));
        var r=search(0,3,List.of(cheap,fast),Set.of(1,2),0,Map.of(),Map.of(10,91.0),Map.of(),false,10000);
        var route=r.fastest().orElseThrow();
        assertEquals("cheap",route.steps.get(0).kit);
        assertEquals("fast",route.steps.get(1).kit);
        assertEquals(0,route.stock.get(10),1e-9);
    }
    @Test public void ownedOnlyGearIsNotPurchasedEvenWithQuote(){
        var k=new Kit("reward",Set.of(1),Set.of(1),l->new Rate(100,0,Map.of()));
        var r=search(0,2,List.of(k),Set.of(),1000,Map.of(1,new Quote(1,1)),Map.of(),Map.of(),true,1000);
        assertEquals(Status.NO_FEASIBLE_ROUTE,r.status);
    }
    @Test public void rangedAdapterMatchesExistingScorerAndLevelProjection(){
        var base=new GearCatalog.Levels(99,99,99,50,99,99,Map.of());
        var gear=Map.of(com.bestdps.data.GearSlot.WEAPON,OtherStyleOptimizer.ITEMS.get(861),
            com.bestdps.data.GearSlot.AMMO,OtherStyleOptimizer.ITEMS.get(882));
        var prices=Map.of(882,10L);
        var k=ProgressionCandidatesCalls.style("bow",gear,null,StyleScoring.RangedStance.RAPID,base,true,false,
            com.bestdps.calc.PrayerBonuses.NONE,1,prices,Set.of(861),0);
        var plan=StyleScoring.score(gear,true,base,false,com.bestdps.calc.PrayerBonuses.NONE,1,null,0,prices,false,StyleScoring.RangedStance.RAPID);
        var rate=k.rateAt.apply(50);
        assertEquals(plan.xp,rate.xp,1e-9);
        assertEquals(plan.upkeep,rate.gpOnly+10*rate.physical.get(882),1e-8);
        assertEquals(Set.of(861),k.gear);
        int xp=TrainingMath.xpForLevel(50)+123;
        var route=search(xp,52,List.of(k),Set.of(861),1_000_000,Map.of(),Map.of(),prices,false,1000).fastest().orElseThrow();
        var projection=LevelProjection.style(plan,xp,52,base,true,false,com.bestdps.calc.PrayerBonuses.NONE,1,prices,0);
        assertTrue(projection.complete);
        assertEquals(projection.hours,route.hours,1e-9);
        assertEquals(projection.consumption,1_000_000-route.cash,1e-7);
    }
    @Test public void meleeAdapterUsesActualLevelRequirementAndScorer(){
        var base=new GearCatalog.Levels(69,99,99,99,99,99,Map.of());
        var weapon=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4151),0,82,0,82);
        var style=weapon.entry.styles.stream().filter(x->x.stance==TrainingMath.Stance.ACCURATE).findFirst().orElseThrow();
        var k=ProgressionCandidatesCalls.melee("whip",List.of(weapon),style,base,TrainingMath.Skill.ATTACK,1,
            CrabOptimizer.Boost.NONE,Set.of(4151),false,0,0);
        assertNull(k.rateAt.apply(69));
        var lv=LevelProjection.at(base,TrainingMath.Skill.ATTACK,70);
        var scored=CrabOptimizer.score(List.of(weapon),style,lv,TrainingMath.Skill.ATTACK,1,CrabOptimizer.Boost.NONE);
        assertEquals(scored.xp,k.rateAt.apply(70).xp,1e-9);
    }
    @Test public void ownedOnlyCrossKitCompressionPreservesRouteAndReducesWork(){
        var kits=new ArrayList<ProgressionSearch.Kit>();var owned=new HashSet<Integer>();
        for(int i=1;i<=60;i++){
            final int rate=i;owned.add(i);
            kits.add(new ProgressionSearch.Kit("kit"+i,Set.of(i),l->new ProgressionSearch.Rate(1000+rate,0,Map.of())));
        }
        var a=ProgressionSearchCalls.search(0,10,kits,owned,0,Map.of(),Map.of(),Map.of(),false,100000,true);
        var b=ProgressionSearchCalls.search(0,10,kits,owned,0,Map.of(),Map.of(),Map.of(),false,100000,false);
        assertEquals(ProgressionSearch.Status.COMPLETE,a.status);assertEquals(b.status,a.status);
        assertEquals(b.fastest().orElseThrow().hours,a.fastest().orElseThrow().hours,0);
        assertTrue(a.visited<b.visited);assertEquals(owned,a.fastest().orElseThrow().owned);
        System.out.println("owned route visits "+b.visited+" -> "+a.visited);
    }
    @Test public void stateLimitReturnsNoPartialRoute(){
        var kits=List.of(new ProgressionSearch.Kit("a",Set.of(1),l->new ProgressionSearch.Rate(1000,0,Map.of())),
            new ProgressionSearch.Kit("b",Set.of(2),l->new ProgressionSearch.Rate(2000,0,Map.of())));
        var r=ProgressionSearchCalls.search(0,2,kits,Set.of(),100,Map.of(1,new ProgressionSearch.Quote(10,-1),2,new ProgressionSearch.Quote(20,-1)),
            Map.of(),Map.of(),false,10000,true,Map.of(),1);
        assertEquals(ProgressionSearch.Status.LIMIT,r.status);assertEquals("resident route-state limit",r.limitReason);
        assertTrue(r.options.isEmpty());
    }
}
