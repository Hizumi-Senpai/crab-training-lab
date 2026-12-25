package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class ProgressionCatalogTest {
    private static GearCatalog.Levels levels(int range,int magic){
        return new GearCatalog.Levels(99,99,99,range,magic,99,Map.of("prayer",99));
    }
    @Test public void rangedGeneratesFutureUnlocksAndPreservesActualGearIdentities(){
        var base=levels(49,99);
        var owned=Set.of(839,861,10499);
        var quotes=Map.of(1718,new Quote(100,80),1731,new Quote(100,80));
        var prices=Map.of(882,1L);
        var g=ProgressionCatalogCalls.style(base,true,51,owned,quotes,quotes.keySet(),100,10000,
            false,PrayerBonuses.NONE,1,prices,882,null,0);
        assertTrue(g.complete);
        assertTrue(g.kits.stream().anyMatch(k->k.gear.contains(1718)));
        assertTrue(g.kits.stream().anyMatch(k->k.gear.contains(1731)));
        assertTrue(g.kits.stream().anyMatch(k->k.gear.contains(861)&&k.rateAt.apply(49)==null&&k.rateAt.apply(50)!=null));
        assertTrue(g.kits.stream().noneMatch(k->k.gear.containsAll(Set.of(1718,1731))));
        int xp=TrainingMath.xpForLevel(49);
        var route=search(xp,51,g.kits,owned,100000,quotes,Map.of(),prices,false,100000);
        assertEquals(Status.COMPLETE,route.status);
        assertEquals(2,route.fastest().orElseThrow().steps.size());
        System.out.println("Ranged route catalog "+g.kits.size()+" candidates, "+g.visited+" generation nodes, "+route.visited+" route nodes");
    }
    @Test public void magicEnumeratesSpellsThatUnlockBeforeGoalButNotAtGoal(){
        var base=levels(99,12);
        var g=ProgressionCatalogCalls.style(base,false,15,Set.of(1387),Map.of(),Set.of(),0,10000,
            false,PrayerBonuses.NONE,1,Map.of(558,1L,556,1L,554,1L),0,null,0);
        assertTrue(g.complete);
        assertTrue(g.kits.stream().anyMatch(k->k.id.contains("FIRE_STRIKE")&&k.rateAt.apply(12)==null&&k.rateAt.apply(13)!=null));
        assertTrue(g.kits.stream().noneMatch(k->k.id.contains("BOLT")));
        var limit=ProgressionCatalogCalls.style(base,false,15,Set.of(1387),Map.of(),Set.of(),0,1,
            false,PrayerBonuses.NONE,1,Map.of(),0,null,0);
        assertFalse(limit.complete);assertTrue(limit.kits.isEmpty());
    }
    @Test public void meleeKeepsFutureWeaponsAndRespectsTwoHandedSlots(){
        var base=new GearCatalog.Levels(69,99,99,99,99,99,Map.of());
        var whip=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4151),0,82,0,82);
        var starter=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4587),8,67,0,66);
        var shield=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(12954),0,0,0,0);
        var pool=List.of(whip,starter,shield);
        var owned=Set.of(4587,12954);
        var q=Map.of(4151,new Quote(100,80));
        var g=ProgressionCatalogCalls.melee(base,TrainingMath.Skill.ATTACK,71,pool,owned,q,q.keySet(),100,1000,
            false,1,CrabOptimizer.Boost.NONE,false,0,0);
        assertTrue(g.complete);
        assertTrue(g.kits.stream().anyMatch(k->k.gear.contains(4151)&&k.rateAt.apply(69)==null&&k.rateAt.apply(70)!=null));
        var route=search(TrainingMath.xpForLevel(69),71,g.kits,owned,100,q,Map.of(),Map.of(),false,10000);
        assertEquals(Status.COMPLETE,route.status);
        assertTrue(route.fastest().orElseThrow().steps.get(1).kit.contains("4151"));
    }
    @Test public void impossibleSaleBranchSkipsExponentialEnumeration(){
        var owned=new HashSet<Integer>();var quotes=new HashMap<Integer,Quote>();
        for(int i=1;i<=30;i++){owned.add(i);quotes.put(i,new Quote(2,1));}
        quotes.put(100,new Quote(100,90));
        var k=new Kit("unaffordable",Set.of(100),l->new Rate(100,0,Map.of()));
        var r=search(0,2,List.of(k),owned,0,quotes,Map.of(),Map.of(),true,100);
        assertEquals(Status.NO_FEASIBLE_ROUTE,r.status);assertTrue(r.visited<10);
        assertEquals(30,ProgressionCatalog.capital(0,owned,quotes,true));
        assertEquals(0,ProgressionCatalog.capital(0,owned,quotes,false));
    }
}
