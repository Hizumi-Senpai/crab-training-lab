package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class ProgressionStageCompressionTest {
    @Test public void compressesSameGearButNotDifferentResourcesOrIdentity(){
        var kits=new ArrayList<Kit>();
        for(int i=0;i<40;i++){
            final int n=i;
            kits.add(new Kit("slow"+i,Set.of(1),l->new Rate(100+n,0,Map.of(10,100.0))));
        }
        kits.add(new Kit("alternate",Set.of(1),l->new Rate(110,0,Map.of(11,20.0))));
        kits.add(new Kit("different gear",Set.of(2),l->new Rate(150,0,Map.of())));
        var owned=Set.of(1,2);var stock=Map.of(10,1000.0,11,1000.0);
        var a=search(0,10,kits,owned,1000,Map.of(),stock,Map.of(),false,100000,true);
        var b=search(0,10,kits,owned,1000,Map.of(),stock,Map.of(),false,100000,false);
        assertEquals(Status.COMPLETE,a.status);assertEquals(Status.COMPLETE,b.status);
        assertEquals(b.fastest().orElseThrow().hours,a.fastest().orElseThrow().hours,0);
        for(var r:b.options)assertTrue(a.options.stream().anyMatch(q->q.owned.equals(r.owned)&&q.hours<=r.hours&&q.cash>=r.cash&&r.stock.entrySet().stream().allMatch(e->q.stock.getOrDefault(e.getKey(),0.0)>=e.getValue())));
        assertTrue(a.visited<b.visited);
        System.out.println("Route stage visits "+b.visited+" -> "+a.visited);
    }
    @Test public void differentResourceTypesRemainAvailableForPrepaidStock(){
        var kits=List.of(new Kit("runes A",Set.of(1),l->new Rate(100,0,Map.of(10,100.0))),
            new Kit("runes B",Set.of(1),l->new Rate(90,0,Map.of(11,90.0))));
        var r=search(0,2,kits,Set.of(1),0,Map.of(),Map.of(11,83.0),Map.of(),false,1000);
        assertEquals("runes B",r.fastest().orElseThrow().steps.get(0).kit);
    }
    @Test public void starterObligationsAreNotCompressed(){
        var q=new Quote(10,-1,Map.of(10,1.0),"starter",10,10);
        var kits=List.of(new Kit("a",Set.of(1),l->new Rate(100,0,Map.of(10,10.0))),
            new Kit("b",Set.of(1),l->new Rate(200,0,Map.of(10,10.0))));
        var a=search(0,2,kits,Set.of(),100,Map.of(1,q),Map.of(),Map.of(10,1L),false,1000,true);
        var b=search(0,2,kits,Set.of(),100,Map.of(1,q),Map.of(),Map.of(10,1L),false,1000,false);
        assertEquals(b.visited,a.visited);
        assertEquals(b.fastest().orElseThrow().cash,a.fastest().orElseThrow().cash,0);
    }
    private static boolean covers(Route a,Route b){
        return a.owned.equals(b.owned)&&a.hours<=b.hours&&a.cash>=b.cash&&
            b.stock.entrySet().stream().allMatch(e->a.stock.getOrDefault(e.getKey(),0.0)>=e.getValue())&&
            b.loaded.entrySet().stream().allMatch(e->a.loaded.getOrDefault(e.getKey(),0.0)>=e.getValue());
    }
    private static void parity(Result a,Result b){
        assertEquals(Status.COMPLETE,a.status);assertEquals(b.status,a.status);
        for(var y:b.options)assertTrue(a.options.stream().anyMatch(x->covers(x,y)));
        for(var x:a.options)assertTrue(b.options.stream().anyMatch(y->covers(y,x)));
    }
    @Test public void mixedRetainedAndResaleStagesCompressOnlyPermanentGear(){
        var random=new Random(72109);
        for(int run=0;run<12;run++){
            var owned=new HashSet<Integer>();var kits=new ArrayList<Kit>();
            for(int i=1;i<=24;i++){
                final int n=i;owned.add(i);
                kits.add(new Kit("owned"+i,Set.of(i,90),l->new Rate(100+n,0,Map.of(101,40.0))));
                kits.add(new Kit("upgrade"+i,Set.of(i,91),l->new Rate(200+n,0,Map.of(102,40.0))));
            }
            owned.add(90);owned.add(92);
            var quotes=Map.of(90,new Quote(30,20),91,new Quote(40,25),92,new Quote(20,10));
            var stock=Map.of(101,15.0+random.nextInt(30),102,15.0+random.nextInt(30));
            var prices=Map.of(101,1L,102,2L);double cash=40+random.nextInt(70);
            var a=search(0,4,kits,owned,cash,quotes,stock,prices,true,1000000,true);
            var b=search(0,4,kits,owned,cash,quotes,stock,prices,true,1000000,false);
            parity(a,b);assertTrue(a.visited<b.visited);
            if(run==0)System.out.printf("mixed route visits %d -> %d, frontier %d%n",b.visited,a.visited,a.options.size());
        }
    }
    @Test public void componentsAndSellableGearAreNeverProjectedAway(){
        var kits=List.of(new Kit("component",Set.of(1),l->new Rate(200,0,Map.of())),
            new Kit("permanent",Set.of(2),l->new Rate(100,0,Map.of())),
            new Kit("sale",Set.of(3),l->new Rate(300,0,Map.of())),
            new Kit("assembled",Set.of(4),l->l<2?null:new Rate(1000,0,Map.of())));
        var quotes=Map.of(3,new Quote(20,10),4,Quote.assembly(50,Map.of(1,40L),Set.of(),Map.of(),"assembly"));
        var a=search(0,4,kits,Set.of(1,2,3),10,quotes,Map.of(),Map.of(),true,100000,true);
        var b=search(0,4,kits,Set.of(1,2,3),10,quotes,Map.of(),Map.of(),true,100000,false);
        parity(a,b);
    }
    @Test public void implicitTomeReadinessAndLoadedStateRemainDistinct(){
        var kits=List.of(new Kit("tome",Set.of(20714),l->new Rate(200,0,Map.of())),
            new Kit("ordinary",Set.of(1),l->new Rate(100,0,Map.of())));
        var owned=Set.of(1,20714);
        var a=search(0,3,kits,owned,0,Map.of(),Map.of(),Map.of(),false,10000,true);
        var b=search(0,3,kits,owned,0,Map.of(),Map.of(),Map.of(),false,10000,false);
        parity(a,b);assertEquals("ordinary",a.fastest().orElseThrow().steps.get(0).kit);
        var c=search(0,3,kits,owned,0,Map.of(),Map.of(20718,1.0),Map.of(),false,10000,true);
        var d=search(0,3,kits,owned,0,Map.of(),Map.of(20718,1.0),Map.of(),false,10000,false);
        parity(c,d);assertTrue(c.options.stream().anyMatch(r->r.loaded.getOrDefault(20714,0.0)>0));
    }
}
