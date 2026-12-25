package com.keida.ctl;
import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class PurchasedCandidateFrontTest {
    @Test public void paidOrdinaryAlternativesPreserveFastestAndCashFrontier(){
        var lv=new GearCatalog.Levels(99,99,99,80,99,99,Map.of("prayer",99));
        var owned=Set.of(861,1099,1065,1718);
        var q=new HashMap<Integer,Quote>();
        for(int id:new int[]{1095,2493,2495,2497,2487,2489,2491,1731,6585})
            q.put(id,new Quote(id==2497||id==2491?100:200,-1));
        var prices=Map.of(882,1L);
        var a=ProgressionCatalog.style(lv,true,82,owned,q,q.keySet(),10000,100000,false,PrayerBonuses.NONE,1,prices,882,null,0,
            ProgressionCandidates.PrayerScenario.NONE,true);
        var b=ProgressionCatalog.style(lv,true,82,owned,q,q.keySet(),10000,100000,false,PrayerBonuses.NONE,1,prices,882,null,0,
            ProgressionCandidates.PrayerScenario.NONE,false);
        assertTrue(a.complete);assertTrue(b.complete);assertTrue(a.kits.size()<b.kits.size());
        var x=search(TrainingMath.xpForLevel(80),82,a.kits,owned,1000000,q,Map.of(),prices,false,1000000);
        var y=search(TrainingMath.xpForLevel(80),82,b.kits,owned,1000000,q,Map.of(),prices,false,1000000);
        assertEquals(Status.COMPLETE,x.status);assertEquals(y.status,x.status);
        assertEquals(y.fastest().orElseThrow().hours,x.fastest().orElseThrow().hours,1e-9);
        assertEquals(y.fastest().orElseThrow().cash,x.fastest().orElseThrow().cash,1e-8);
        for(var r:y.options)assertTrue(x.options.stream().anyMatch(t->t.hours<=r.hours+1e-9&&t.cash+1e-8>=r.cash));
        System.out.printf("paid range generation %d -> %d kits %d -> %d route %d -> %d%n",b.visited,a.visited,b.kits.size(),a.kits.size(),y.visited,x.visited);
    }
    @Test public void recipeInputsRemainAvailableAndFutureComponentsLowerBound(){
        var lv=new GearCatalog.Levels(99,99,99,80,99,99,Map.of("prayer",99));
        var owned=Set.of(861,2497);
        var q=new HashMap<Integer,Quote>();
        q.put(1095,new Quote(100,-1));
        var recipe=new Quote(1100,-1,Map.of(),Map.of(),"future component",0,0,Map.of(1095,1000L));
        q.put(2495,recipe);
        assertEquals(1100,recipe.minimumCapital(Set.of()));
        assertEquals(100,recipe.minimumCapital(Set.of(),Set.of(1095)));
        var a=ProgressionCatalog.style(lv,true,82,owned,q,q.keySet(),1000,10000,false,PrayerBonuses.NONE,1,Map.of(882,1L),882,null,0,
            ProgressionCandidates.PrayerScenario.NONE,true);
        assertTrue(a.complete);assertTrue(a.kits.stream().anyMatch(k->k.gear.contains(1095)));
        assertTrue(a.kits.stream().anyMatch(k->k.gear.contains(2495)));
    }
    @Test public void earlierPurchasedUnlockIsNotPrunedByLaterCheaperGear(){
        var lv=new GearCatalog.Levels(99,99,99,39,99,99,Map.of());
        var owned=Set.of(839);
        var q=Map.of(1095,new Quote(100,-1),1099,new Quote(90,-1));
        var a=ProgressionCatalog.style(lv,true,42,owned,q,q.keySet(),1000,10000,false,PrayerBonuses.NONE,1,Map.of(882,1L),882,null,0,
            ProgressionCandidates.PrayerScenario.NONE,true);
        assertTrue(a.complete);assertTrue(a.kits.stream().anyMatch(k->k.gear.contains(1095)&&k.rateAt.apply(39)!=null));
        assertTrue(a.kits.stream().anyMatch(k->k.gear.contains(1099)&&k.rateAt.apply(39)==null&&k.rateAt.apply(40)!=null));
    }
}
