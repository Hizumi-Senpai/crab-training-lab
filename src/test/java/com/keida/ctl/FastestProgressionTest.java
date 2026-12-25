package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class FastestProgressionTest {
    private static Result fast(int target,List<Kit> kits,Set<Integer> owned,double cash,Map<Integer,Quote> q,
                               Map<Integer,Double> stock,Map<Integer,Long> prices,Map<Integer,Double> loaded,long limit,int states){
        return searchFastest(0,target,kits,owned,cash,q,stock,prices,true,limit,loaded,states,false);
    }
    private static void compare(Result full,Result fast){
        assertEquals(full.status,fast.status);
        if(full.status==Status.COMPLETE){
            var a=full.fastest().orElseThrow();var b=fast.fastest().orElseThrow();
            assertEquals(a.hours,b.hours,0);assertEquals(a.cash,b.cash,0);
            assertEquals(1,fast.options.size());
            assertTrue(full.options.stream().anyMatch(r->r.owned.equals(b.owned)&&r.stock.equals(b.stock)&&r.loaded.equals(b.loaded)&&r.cash==b.cash&&r.hours==b.hours));
        }else assertTrue(fast.options.isEmpty());
    }
    @Test public void terminalObjectiveAvoidsEnumeratingDistinctUnusedInventories(){
        var owned=new TreeSet<Integer>();var q=new HashMap<Integer,Quote>();
        for(int id=1;id<=25;id++){owned.add(id);q.put(id,new Quote(100+id,id));}
        q.put(100,new Quote(100,-1));
        var kits=List.of(new Kit("new",Set.of(100),l->new Rate(830,0,Map.of())));
        var full=search(0,2,kits,owned,0,q,Map.of(),Map.of(),true,10000,true);
        var a=fast(2,kits,owned,0,q,Map.of(),Map.of(),Map.of(),100,4096);
        assertEquals(Status.LIMIT,full.status);assertEquals(Status.COMPLETE,a.status);
        assertFalse(full.fastestOnly);assertTrue(a.fastestOnly);
        assertEquals(225,a.fastest().orElseThrow().cash,0);
        assertEquals(owned,a.fastest().orElseThrow().steps.get(0).sold);
        assertTrue(a.visited<10);
    }
    @Test public void equalValueUnusedBankCompletesMultipleStagesWithoutSellingFutureGear(){
        var owned=new TreeSet<Integer>();var q=new HashMap<Integer,Quote>();
        for(int id=1;id<=24;id++){owned.add(id);q.put(id,new Quote(10,10));}
        owned.add(101);owned.add(102);q.put(102,new Quote(1000,50));
        q.put(103,new Quote(200,-1));
        var kits=List.of(new Kit("early",Set.of(101),l->new Rate(100,0,Map.of())),
            new Kit("late",Set.of(102,103),l->l>=3?new Rate(1000,0,Map.of()):null));
        var full=search(0,5,kits,owned,0,q,Map.of(),Map.of(),true,10000,true);
        var a=fast(5,kits,owned,0,q,Map.of(),Map.of(),Map.of(),10000,4096);
        assertEquals(Status.LIMIT,full.status);assertEquals(Status.COMPLETE,a.status);
        var best=a.fastest().orElseThrow();
        assertEquals("late",best.steps.get(2).kit);assertEquals("late",best.steps.get(3).kit);
        assertTrue(best.owned.contains(102));assertEquals(40,best.cash,0);
        assertEquals(83.0/100+91.0/100+102.0/1000+112.0/1000,best.hours,1e-12);
        assertTrue(a.visited<4000);
        System.out.println("equal-value large bank route visits "+a.visited);
    }
    @Test public void randomizedFastestMatchesFullInventoryOracle(){
        var random=new Random(626811);
        for(int trial=0;trial<24;trial++){
            var owned=new TreeSet<Integer>();var q=new HashMap<Integer,Quote>();
            for(int id=1;id<=5;id++){owned.add(id);int price=1+random.nextInt(3);q.put(id,new Quote(price,price));}
            owned.add(10);owned.add(11);q.put(11,new Quote(7,4));q.put(12,new Quote(9,-1));
            // Item 5 is a possible future recipe component: never group
            // it with unused items even if the resale quote matches.
            q.put(13,new Quote(6,-1,Map.of(),Map.of(),"component credit",0,0,Map.of(5,3L)));
            var kits=List.of(new Kit("early",Set.of(10),l->new Rate(80+trialValue(l),0,Map.of(50,3.0))),
                new Kit("middle",Set.of(12),l->l>=2?new Rate(155,1.25,Map.of(50,2.0)):null),
                new Kit("late",Set.of(11,13),l->l>=3?new Rate(250,0,Map.of(50,1.0)):null));
            double cash=random.nextInt(12);var stock=Map.of(50,(double)random.nextInt(8));var prices=Map.of(50,1L);
            var oracle=search(0,4,kits,owned,cash,q,stock,prices,true,1000000,false,Map.of(),20000,false);
            var a=fast(4,kits,owned,cash,q,stock,prices,Map.of(),1000000,20000);
            compare(oracle,a);
        }
    }
    private static int trialValue(int level){return level*5;}
    @Test public void loadedAndLargeQuotedValuesDoNotBecomeFungible(){
        var owned=Set.of(1,2,3,10);var q=Map.of(1,new Quote(100,100),2,new Quote(100,100),3,new Quote(1L<<53,1L<<53));
        var kits=List.of(new Kit("old",Set.of(10),l->new Rate(100,0,Map.of())));
        var loaded=Map.of(1,3.0);
        var oracle=search(0,3,kits,owned,0,q,Map.of(),Map.of(),true,10000,false,loaded,4096,false);
        var a=fast(3,kits,owned,0,q,Map.of(),Map.of(),loaded,10000,4096);
        compare(oracle,a);
    }
    @Test public void exhaustedFastestSearchNeverReturnsIncumbent(){
        var q=Map.of(1,new Quote(1,1),2,new Quote(2,2));
        var kits=List.of(new Kit("a",Set.of(1),l->new Rate(100,0,Map.of())),new Kit("b",Set.of(2),l->new Rate(200,0,Map.of())));
        var a=fast(2,kits,Set.of(1,2),0,q,Map.of(),Map.of(),Map.of(),4,1);
        assertEquals(Status.LIMIT,a.status);assertTrue(a.options.isEmpty());assertFalse(a.fastest().isPresent());
    }
    @Test public void irrelevantZeroValueGearNeverNeedsLiquidation(){
        var owned=new TreeSet<Integer>();var q=new HashMap<Integer,Quote>();
        for(int id=1;id<=40;id++){owned.add(id);q.put(id,new Quote(1,0));}
        owned.add(100);
        var kits=List.of(new Kit("old",Set.of(100),l->new Rate(100,0,Map.of())));
        var a=fast(6,kits,owned,0,q,Map.of(),Map.of(),Map.of(),100,4096);
        assertEquals(Status.COMPLETE,a.status);assertEquals(owned,a.fastest().orElseThrow().owned);
        assertTrue(a.fastest().orElseThrow().steps.stream().allMatch(s->s.sold.isEmpty()));
    }
    @Test public void equalQuoteLoadedGearRemainsDistinctBeforeFinalStage(){
        var owned=Set.of(1,2,3,10);
        var q=Map.of(1,new Quote(100,100),2,new Quote(100,100),3,new Quote(100,100));
        var kits=List.of(new Kit("old",Set.of(10),l->new Rate(100,0,Map.of())),
            new Kit("charged",Set.of(1),l->l>=2?new Rate(200,0,Map.of(50,2.0),new ChargeUse(1,2,Map.of(50,1.0),0)):null));
        var loaded=Map.of(1,3.0);
        var oracle=search(0,3,kits,owned,0,q,Map.of(),Map.of(),true,10000,false,loaded,4096,false);
        var a=fast(3,kits,owned,0,q,Map.of(),Map.of(),loaded,10000,4096);
        compare(oracle,a);
        assertTrue(a.fastest().orElseThrow().owned.contains(1));
    }
}
