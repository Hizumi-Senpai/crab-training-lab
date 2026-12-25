package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

/** Settlement and inventory transitions checked directly, without a route search. */
public class ProgressionComponentsTest {
    private static Route route(Set<Integer> owned,Map<Integer,Double> stock,double cash,Map<Integer,Double> loaded){
        return new Route(owned,stock,cash,0,List.of(),loaded);
    }
    private static ProgressionStage stage(Route from,Rate rate,Set<Integer> gear,Map<Integer,Quote> selected,double hours){
        return new ProgressionStage(from,new Kit("k",gear,l->rate),rate,1,hours,selected.keySet(),selected);
    }
    private static List<ProgressionStage.Settled> settle(ProgressionWork work,ProgressionStage stage,Map<Integer,Long> prices,boolean seeds){
        var out=new ArrayList<ProgressionStage.Settled>();
        new ProgressionSettlement(work,stage.selected,prices,true,seeds,(s,r)->{assertSame(stage,s);out.add(r);}).settle(stage);
        return out;
    }
    @Test public void retainedStockIsSpentBeforeBuyingAndInputIsUntouched(){
        var from=route(Set.of(1),Map.of(10,30.0,11,5.0),0,Map.of());
        var work=new ProgressionWork(100);
        var r=settle(work,stage(from,new Rate(100,2,Map.of(10,50.0)),Set.of(1),Map.of(),1),Map.of(10,3L),false);
        assertEquals(1,r.size());
        assertEquals(2+20*3,r.get(0).spend,0);
        assertEquals(Map.of(10,0.0,11,5.0),r.get(0).stock);
        assertEquals(Map.of(10,30.0,11,5.0),from.stock);
        assertEquals(0,work.visited());
    }
    @Test public void missingSupplyPriceIsExcludedNotFree(){
        var work=new ProgressionWork(100);
        var r=settle(work,stage(route(Set.of(1),Map.of(10,49.0),1e9,Map.of()),new Rate(100,0,Map.of(10,50.0)),Set.of(1),Map.of(),1),Map.of(),false);
        assertTrue(r.isEmpty());assertTrue(work.excludedUnknown());assertFalse(work.exhausted());
    }
    @Test public void loadedChargesOffsetOnlyTheirOwnRecipe(){
        var use=new ChargeUse(22323,100,Map.of(565,2.0),0);
        var from=route(Set.of(22323),Map.of(),0,Map.of(22323,40.0));
        var r=settle(new ProgressionWork(100),stage(from,new Rate(100,0,Map.of(565,200.0,556,7.0),use),Set.of(22323),Map.of(),1),Map.of(565,1L,556,1L),false);
        assertEquals(60*2+7,r.get(0).spend,1e-9);
        assertEquals(0,r.get(0).loaded.get(22323),0);
        assertEquals(40,from.loaded.get(22323),0);
    }
    @Test public void seedExchangeEmitsOnlyMinimalWholeCovers(){
        int shards=CraftingLedger.SHARDS;
        var from=route(Set.of(1),Map.of(23959,2.0,4207,3.0),0,Map.of());
        var s=stage(from,new Rate(100,0,Map.of(shards,160.0)),Set.of(1),Map.of(),1);
        var work=new ProgressionWork(1000);
        var r=settle(work,s,Map.of(),true);
        // 150+10 covers exactly; 150+150 covers; 150+150+10 has a removable seed.
        assertEquals(2,r.size());
        assertEquals(Set.of(0.0,140.0),new HashSet<>(List.of(r.get(0).stock.get(shards),r.get(1).stock.get(shards))));
        for(var x:r)assertEquals(0,x.spend,0);
        assertTrue(work.visited()>0);
        assertTrue(settle(new ProgressionWork(1000),s,Map.of(),false).isEmpty());
    }
    private static final class Outcome {
        final Set<Integer> owned,sold;final double cash,acquisition;
        Outcome(Set<Integer> o,Set<Integer> s,double c,double a){owned=o;sold=s;cash=c;acquisition=a;}
    }
    private static List<Outcome> expand(ProgressionWork work,Route from,Set<Integer> gear,Map<Integer,Quote> quotes,Map<Integer,Quote> selected,double acquisition,boolean sales,int terminal){
        var out=new ArrayList<Outcome>();
        var s=stage(from,new Rate(100,0,Map.of()),gear,selected,1);
        new ProgressionInventory(work,quotes,Set.of(),sales,true,terminal,4096,
            (t,owned,sold,proceeds,cash)->out.add(new Outcome(owned,sold,cash,t.acquisition)))
            .expand(s,new ProgressionStage.Settled(acquisition,0,Map.of(),Map.of(),""));
        return out;
    }
    @Test public void componentIsConsumedOrRetainedNeverBoth(){
        var q=Map.of(9,new Quote(100,-1,Map.of(),Map.of(),"part credit",0,0,Map.of(5,30L)),5,new Quote(40,25));
        var r=expand(new ProgressionWork(100),route(Set.of(5),Map.of(),100,Map.of()),Set.of(9),q,Map.of(9,q.get(9)),100,true,-1);
        assertEquals(3,r.size());
        for(var o:r){
            boolean credited=o.acquisition==70;
            assertEquals(credited||o.sold.contains(5),!o.owned.contains(5));
            assertFalse(credited&&o.sold.contains(5));
            assertEquals(100-o.acquisition+(o.sold.contains(5)?25:0),o.cash,0);
        }
    }
    @Test public void everyAffordableSaleSubsetIsOfferedOnceAndEquippedGearIsKept(){
        var q=new HashMap<Integer,Quote>();for(int id=1;id<=6;id++)q.put(id,new Quote(10*id,10*id));
        q.put(9,new Quote(75,-1));
        var from=route(Set.of(1,2,3,4,5,6),Map.of(),0,Map.of());
        var got=new HashSet<Set<Integer>>();
        for(var o:expand(new ProgressionWork(1000),from,Set.of(6,9),q,Map.of(9,q.get(9)),75,true,-1)){
            assertTrue(got.add(o.sold));assertTrue(o.cash>=0);assertTrue(o.owned.containsAll(Set.of(6,9)));
        }
        var expected=new HashSet<Set<Integer>>();
        for(int m=0;m<32;m++){int sum=0;var s=new HashSet<Integer>();for(int i=0;i<5;i++)if((m>>i&1)!=0){s.add(i+1);sum+=10*(i+1);}if(sum>=75)expected.add(s);}
        assertEquals(expected,got);
        assertTrue(expand(new ProgressionWork(1000),from,Set.of(6,9),q,Map.of(9,q.get(9)),75,false,-1).isEmpty());
    }
    @Test public void finalStageOffersOneMaximumCashInventory(){
        var q=Map.of(1,new Quote(5,5),2,new Quote(9,0),3,new Quote(8,7));
        var r=expand(new ProgressionWork(10),route(Set.of(1,2,3,4),Map.of(),0,Map.of()),Set.of(4),q,Map.of(),0,true,1);
        assertEquals(1,r.size());assertEquals(Set.of(1,3),r.get(0).sold);assertEquals(12,r.get(0).cash,0);
    }
    @Test public void componentsShareOneWorkLimit(){
        var q=new HashMap<Integer,Quote>();for(int id=1;id<=5;id++)q.put(id,new Quote(1,1));
        var work=new ProgressionWork(3);
        var r=expand(work,route(Set.of(1,2,3,4,5,6),Map.of(),0,Map.of()),Set.of(6),q,Map.of(),0,true,-1);
        assertEquals(3,r.size());assertTrue(work.exhausted());assertEquals(3,work.visited());assertEquals("work limit",work.limitReason());
    }
}
