package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class ResaleSubsetTest {
    @Test public void tightFundingSkipsEntireInfeasibleSaleBlocks(){
        var owned=new TreeSet<Integer>();var quotes=new HashMap<Integer,Quote>();
        for(int id=1;id<=18;id++){owned.add(id);quotes.put(id,new Quote(100,100));}
        quotes.put(100,new Quote(1800,-1));
        var k=new Kit("upgrade",Set.of(100),l->new Rate(830,0,Map.of()));
        var fast=search(0,2,List.of(k),owned,0,quotes,Map.of(),Map.of(),true,100,true);
        assertEquals(Status.COMPLETE,fast.status);
        var route=fast.fastest().orElseThrow();
        assertEquals(owned,route.steps.get(0).sold);assertEquals(Set.of(100),route.owned);assertEquals(0,route.cash,0);
        var slow=search(0,2,List.of(k),owned,0,quotes,Map.of(),Map.of(),true,300000,false);
        assertEquals(Status.COMPLETE,slow.status);assertEquals(slow.options.size(),fast.options.size());
        assertEquals(slow.fastest().orElseThrow().hours,route.hours,0);
        assertTrue(fast.visited<100);
        System.out.printf("tight sale visits %d -> %d%n",slow.visited,fast.visited);
    }
    @Test public void saleSubsetsPreserveEveryFeasibleInventoryAcrossLevels(){
        var rng=new Random(319);
        for(int n=0;n<12;n++){
            var owned=new TreeSet<Integer>();var quotes=new HashMap<Integer,Quote>();
            for(int i=1;i<=6;i++){owned.add(i);int v=1+rng.nextInt(20);quotes.put(i,new Quote(v+1,v));}
            quotes.put(10,new Quote(20,-1));quotes.put(11,new Quote(25,-1));
            var kits=List.of(new Kit("old",Set.of(1),l->new Rate(100,0,Map.of())),
                new Kit("new",Set.of(10),l->new Rate(200,0,Map.of())),
                new Kit("later",Set.of(11),l->l==2?new Rate(300,0,Map.of()):null));
            var a=search(0,3,kits,owned,5,quotes,Map.of(),Map.of(),true,1000000,true);
            var b=search(0,3,kits,owned,5,quotes,Map.of(),Map.of(),true,1000000,false);
            assertEquals(b.status,a.status);
            for(var y:b.options)assertTrue(a.options.stream().anyMatch(x->x.owned.equals(y.owned)&&x.hours<=y.hours&&x.cash>=y.cash));
            for(var x:a.options)assertTrue(b.options.stream().anyMatch(y->x.owned.equals(y.owned)&&y.hours<=x.hours&&y.cash>=x.cash));
        }
    }
    @Test public void upperCashBoundUsesSettlementOrderAtLargeBalances(){
        long cash=1L<<53;
        var quotes=Map.of(1,new Quote(1,1),2,new Quote(1,1),3,new Quote(cash+2,-1));
        var k=new Kit("upgrade",Set.of(3),l->new Rate(830,0,Map.of()));
        for(boolean compress:new boolean[]{false,true}){
            var r=search(0,2,List.of(k),Set.of(1,2),cash,quotes,Map.of(),Map.of(),true,1000,compress);
            assertEquals(Status.COMPLETE,r.status);
            assertEquals(Set.of(1,2),r.fastest().orElseThrow().steps.get(0).sold);
            assertEquals(0,r.fastest().orElseThrow().cash,0);
        }
    }
    @Test public void abundantFundingProvesResidentLimitWithoutConstructingEveryHistory(){
        var owned=new TreeSet<Integer>();var quotes=new HashMap<Integer,Quote>();
        for(int id=1;id<=18;id++){owned.add(id);quotes.put(id,new Quote(100,80));}
        quotes.put(100,new Quote(500,-1));
        var kits=List.of(new Kit("upgrade",Set.of(100),l->new Rate(830,0,Map.of())));
        var fast=search(0,2,kits,owned,500,quotes,Map.of(),Map.of(),true,10000,true,Map.of(),4096);
        var slow=search(0,2,kits,owned,500,quotes,Map.of(),Map.of(),true,10000,false,Map.of(),4096);
        assertEquals(Status.LIMIT,fast.status);assertEquals(slow.status,fast.status);
        assertEquals("resident route-state limit",fast.limitReason);assertEquals(slow.limitReason,fast.limitReason);
        assertTrue(fast.options.isEmpty());assertTrue(slow.options.isEmpty());assertTrue(fast.visited<10);
        var tiny=search(0,2,kits,owned,500,quotes,Map.of(),Map.of(),true,20,true,Map.of(),4096);
        assertEquals(Status.LIMIT,tiny.status);assertEquals("work limit",tiny.limitReason);assertEquals(20,tiny.visited);
        System.out.printf("abundant sale limit visits %d -> %d%n",slow.visited,fast.visited);
    }
    @Test public void partiallyFundedSubcubeProvesResidentLimitButNotTightFunding(){
        var owned=new TreeSet<Integer>();var quotes=new HashMap<Integer,Quote>();
        for(int id=1;id<=18;id++){owned.add(id);quotes.put(id,new Quote(100,id<=5?100:1));}
        quotes.put(100,new Quote(500,-1));
        var kits=List.of(new Kit("upgrade",Set.of(100),l->new Rate(830,0,Map.of())));
        var fast=search(0,2,kits,owned,0,quotes,Map.of(),Map.of(),true,300000,true,Map.of(),4096);
        var slow=search(0,2,kits,owned,0,quotes,Map.of(),Map.of(),true,300000,false,Map.of(),4096);
        assertEquals(Status.LIMIT,fast.status);assertEquals(slow.status,fast.status);assertEquals(slow.limitReason,fast.limitReason);
        assertTrue(fast.options.isEmpty());assertTrue(fast.visited<10);
        // All 18 sales now required; the very same inventory must complete.
        quotes.put(100,new Quote(513,-1));
        var tight=search(0,2,kits,owned,0,quotes,Map.of(),Map.of(),true,300000,true,Map.of(),4096);
        assertEquals(Status.COMPLETE,tight.status);assertEquals(1,tight.options.size());assertEquals(owned,tight.fastest().orElseThrow().steps.get(0).sold);
        System.out.printf("partly funded sale limit visits %d -> %d%n",slow.visited,fast.visited);
    }
}
