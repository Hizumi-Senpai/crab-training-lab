package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class InventoryRecipeTest {
    private static final int EYE=31113,TEARS=31111,DEATH=560,CHAOS=562,SHARDS=23962;
    static Kit eye(double perHour){
        return new Kit("eye",Set.of(EYE),l->new Rate(830,0,Map.of(TEARS,perHour),new ChargeUse(EYE,perHour,Map.of(TEARS,1.0),0)));
    }
    static Kit shards(double perHour){
        return new Kit("crystal",Set.of(23971),l->new Rate(830,0,Map.of(SHARDS,perHour)));
    }
    static Result exchange(List<Kit> kits,Set<Integer> owned,int target,double cash,Map<Integer,Double> stock,Map<Integer,Long> prices,Map<Integer,Quote> quotes){
        return search(0,target,kits,owned,cash,quotes,stock,prices,false,100000,true,Map.of(),4096,true);
    }
    @Test public void mixedSequentialRefillsUseBothOwnedRecipesWithoutQuotes(){
        var stock=Map.of(TEARS,3.0,DEATH,14.0,CHAOS,7.0);
        var r=search(0,2,List.of(eye(100)),Set.of(EYE),0,Map.of(),stock,Map.of(),false,1000);
        assertEquals(Status.COMPLETE,r.status);
        var x=r.fastest().orElseThrow();
        assertEquals(0,x.cash,0);for(int id:stock.keySet())assertEquals(0,x.stock.get(id),0);
        assertTrue(x.steps.get(0).supplyRecipe.contains("3 tear casts, 7 rune casts"));
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(eye(110)),Set.of(EYE),0,Map.of(),stock,Map.of(),false,1000).status);
    }
    @Test public void wholeCastPurchaseAndPrepaidCapacityCarryAcrossStages(){
        var kit=new Kit("eye",Set.of(EYE),l->new Rate(l==1?830:910,0,Map.of(DEATH,22.0,CHAOS,11.0),new ChargeUse(EYE,11,Map.of(DEATH,2.0,CHAOS,1.0),0)));
        var r=search(0,3,List.of(kit),Set.of(EYE),100,Map.of(),Map.of(TEARS,1.0),Map.of(DEATH,10L,CHAOS,5L,TEARS,100L),false,1000,true,Map.of(EYE,1.0));
        var x=r.fastest().orElseThrow();
        assertEquals(75,x.cash,0);assertEquals(.8,x.loaded.get(EYE),1e-8);
    }
    @Test public void eyePreservesTearsForFutureCraftEvenWhenRunesCostMore(){
        var kit=new Kit("first eye",Set.of(EYE),l->l==1?new Rate(830,0,Map.of(TEARS,100.0),new ChargeUse(EYE,100,Map.of(TEARS,1.0),0)):null);
        var upgrade=new Kit("later boots",Set.of(31091),l->l==2?new Rate(910,0,Map.of()):null);
        var q=new Quote(0,-1,Map.of(),Map.of(TEARS,10.0),"test reserved tears",0,0);
        var r=search(0,3,List.of(kit,upgrade),Set.of(EYE),30,Map.of(31091,q),Map.of(TEARS,10.0),Map.of(DEATH,1L,CHAOS,1L),false,10000);
        assertEquals(Status.COMPLETE,r.status);
        var x=r.fastest().orElseThrow();assertEquals(0,x.cash,0);assertTrue(x.steps.get(0).supplyRecipe.contains("0 tear casts, 10 rune casts"));
    }
    @Test public void marketOnlyEyeCompressionMatchesExhaustiveAndDoesNotRaiseLimits(){
        var prices=Map.of(TEARS,10L,DEATH,2L,CHAOS,1L);
        var a=search(0,2,List.of(eye(1000)),Set.of(EYE),1000,Map.of(),Map.of(),prices,false,20,true);
        var b=search(0,2,List.of(eye(1000)),Set.of(EYE),1000,Map.of(),Map.of(),prices,false,1000,false);
        assertEquals(Status.COMPLETE,a.status);assertEquals(Status.COMPLETE,b.status);
        assertEquals(b.fastest().orElseThrow().cash,a.fastest().orElseThrow().cash,0);
        assertEquals(500,a.fastest().orElseThrow().cash,0);assertTrue(a.visited<b.visited);
        assertEquals(Status.LIMIT,search(0,2,List.of(eye(1000)),Set.of(EYE),1000,Map.of(),Map.of(TEARS,100.0),prices,false,20,true).status);
        System.out.printf("market-only Eye visits %d -> %d%n",b.visited,a.visited);
    }
    @Test public void seedRecipesUseWholeSeedsAndRetainSurplus(){
        var cases=Map.of(23959,150,23956,250,4207,10,25859,1500);
        for(var e:cases.entrySet()){
            var r=exchange(List.of(shards(70)),Set.of(23971),2,0,Map.of(e.getKey(),1.0),Map.of(),Map.of());
            assertEquals("seed "+e.getKey(),Status.COMPLETE,r.status);
            var x=r.fastest().orElseThrow();assertEquals(e.getValue()-7,x.stock.get(SHARDS),0);assertEquals(0,x.stock.get(e.getKey()),0);
            assertTrue(x.steps.get(0).supplyRecipe.contains("seed "+e.getKey()));
        }
        var r=exchange(List.of(shards(1600)),Set.of(23971),2,0,Map.of(23959,1.0,4207,1.0),Map.of(),Map.of());
        assertEquals(Status.COMPLETE,r.status);assertEquals(0,r.fastest().orElseThrow().stock.get(SHARDS),0);
    }
    @Test public void seedExchangeDoesNotConsumeSeedReservedForSameStageOrLater(){
        var a=new Kit("crystal helm later",Set.of(23971),l->l==2?new Rate(910,0,Map.of()):null);
        var b=new Kit("early",Set.of(861),l->l==1?new Rate(830,0,Map.of(SHARDS,100.0)):null);
        var q=new Quote(0,-1,Map.of(),Map.of(23956,1.0,SHARDS,50.0),"helm creation",0,0);
        var r=exchange(List.of(b,a),Set.of(861),3,0,Map.of(23956,1.0,23959,1.0),Map.of(),Map.of(23971,q));
        assertEquals(Status.COMPLETE,r.status);var x=r.fastest().orElseThrow();
        assertTrue(x.steps.get(0).supplyRecipe.contains("seed 23959"));assertEquals(90,x.stock.get(SHARDS),0);
        var same=exchange(List.of(new Kit("helm",Set.of(23971),l->new Rate(830,0,Map.of()))),Set.of(),2,0,Map.of(23956,1.0),Map.of(),Map.of(23971,q));
        assertEquals(Status.NO_FEASIBLE_ROUTE,same.status);
    }
    @Test public void priceAwareExchangeChoosesActualCashNotGpPerShard(){
        var r=exchange(List.of(shards(70)),Set.of(23971),2,100,Map.of(),Map.of(23959,90L,23956,100L,4207,20L,25859,1000L),Map.of());
        assertEquals(Status.COMPLETE,r.status);assertEquals(80,r.fastest().orElseThrow().cash,0);
        assertEquals(3,r.fastest().orElseThrow().stock.get(SHARDS),0);
    }
    @Test public void realEyePreviewCreditsOnlyExplicitCarriedStock(){
        var lv=new GearCatalog.Levels(99,99,99,99,83,99);
        var snap=EquipmentSnapshot.empty().containers(Set.of(EYE),Set.of()).withCarriedSupplies(Map.of(TEARS,1L),true);
        int xp=TrainingMath.xpForLevel(84)-1;
        var a=ProgressionPreviewCalls.style(xp,84,lv,false,snap,Map.of(),Map.of(),0,false,true,false,PrayerBonuses.NONE,1,0,null,99,false,10000,10000);
        var b=ProgressionPreviewCalls.style(xp,84,lv,false,snap,Map.of(),Map.of(),0,false,false,false,PrayerBonuses.NONE,1,0,null,99,false,10000,10000);
        assertEquals(Status.COMPLETE,a.route.status);assertEquals(Status.NO_FEASIBLE_ROUTE,b.route.status);
    }
    @Test public void unquotedOwnedStaffComponentsCanBeConsumedWithoutBuyingThem(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("crafting",99));
        var owned=Set.of(11791,12932);
        var q=ProgressionAcquisition.staff(12902,Map.of(),lv,false,owned);
        assertNotNull(q);assertEquals(0,q.buy);assertEquals(owned,q.requiredComponents);
        var kit=new Kit("toxic staff",Set.of(12902),l->new Rate(830,0,Map.of()));
        var x=search(0,2,List.of(kit),owned,0,Map.of(12902,q),Map.of(),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(Set.of(12902),x.owned);assertEquals(0,x.cash,0);
        assertNull(ProgressionAcquisition.staff(12902,Map.of(),lv,false,Set.of(11791)));
        var partial=ProgressionAcquisition.staff(12902,Map.of(12932,200L),lv,false,Set.of(11791));
        assertEquals(200,partial.buy);assertEquals(Set.of(11791),partial.requiredComponents);
        assertEquals(Map.of(12932,200L),partial.componentCredits);
    }
    @Test public void ownedTreadsAndBootsWithoutQuotesStillRequireTearsAndExactComponents(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("runecraft",99));
        var owned=Set.of(31088,13239,13237,13235);
        var q=ProgressionAcquisition.shared(31097,Map.of(),lv,owned);
        assertNotNull(q);
        var k=new Kit("treads",Set.of(31097),l->new Rate(830,0,Map.of()));
        var x=search(0,2,List.of(k),owned,0,Map.of(31097,q),Map.of(TEARS,12000.0),Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(Set.of(31097),x.owned);assertEquals(0,x.stock.get(TEARS),0);
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(k),owned,0,Map.of(31097,q),Map.of(TEARS,11999.0),Map.of(),false,1000).status);
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(k),Set.of(31088,13239,13237),0,Map.of(31097,q),Map.of(TEARS,12000.0),Map.of(),false,1000).status);
    }
    @Test public void seedExchangeMatchesIndependentSmallIntegerOracle(){
        var rng=new Random(1017);
        int[] ids={23959,23956,4207,25859},yields={150,250,10,1500};
        for(int trial=0;trial<20;trial++){
            int demand=1+rng.nextInt(20);
            var stock=new HashMap<Integer,Double>();var prices=new HashMap<Integer,Long>();
            for(int id:ids){stock.put(id,(double)rng.nextInt(2));prices.put(id,1L+rng.nextInt(100));}
            var result=exchange(List.of(shards(demand*10)),Set.of(23971),2,1000,stock,prices,Map.of());
            assertEquals(Status.COMPLETE,result.status);
            double cheapest=Double.POSITIVE_INFINITY;
            for(int a=0;a<=1;a++)for(int b=0;b<=1;b++)for(int c=0;c<=2;c++)for(int d=0;d<=1;d++){
                int[] q={a,b,c,d};int supplied=0,smallest=Integer.MAX_VALUE;double cost=0;
                var remaining=new HashMap<Integer,Double>();
                for(int i=0;i<4;i++){
                    supplied+=q[i]*yields[i];if(q[i]>0)smallest=Math.min(smallest,yields[i]);
                    cost+=Math.max(0,q[i]-stock.get(ids[i]))*prices.get(ids[i]);
                    remaining.put(ids[i],Math.max(0,stock.get(ids[i])-q[i]));
                }
                if(supplied<demand||supplied-smallest>=demand)continue;
                cheapest=Math.min(cheapest,cost);
                remaining.put(SHARDS,(double)(supplied-demand));
                double cash=1000-cost;
                assertTrue(result.options.stream().anyMatch(x->x.cash>=cash&&remaining.entrySet().stream().allMatch(e->x.stock.getOrDefault(e.getKey(),0.0)>=e.getValue())));
            }
            assertEquals(1000-cheapest,result.fastest().orElseThrow().cash,1e-8);
        }
    }
    @Test public void eyeAndTreadsShareOneTearBalanceWithinStage(){
        var q=new Quote(0,-1,Map.of(),Map.of(TEARS,4000.0),"upgrade",0,0);
        var kit=new Kit("eye and boots",Set.of(EYE,31091),l->new Rate(830,0,Map.of(TEARS,100.0),new ChargeUse(EYE,100,Map.of(TEARS,1.0),0)));
        var r=search(0,2,List.of(kit),Set.of(EYE),0,Map.of(31091,q),Map.of(TEARS,4000.0,DEATH,20.0,CHAOS,10.0),Map.of(),false,1000);
        assertEquals(Status.COMPLETE,r.status);
        assertEquals(0,r.fastest().orElseThrow().stock.get(TEARS),0);
        assertTrue(r.fastest().orElseThrow().steps.get(0).supplyRecipe.contains("0 tear casts, 10 rune casts"));
    }
}
