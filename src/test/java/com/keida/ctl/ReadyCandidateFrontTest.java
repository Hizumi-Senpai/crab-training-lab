package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;

public class ReadyCandidateFrontTest {
    @Test public void afkOrdinaryFrontPreservesBothObjectivesAndSpecialPools(){
        for(boolean range:new boolean[]{true,false}){
            var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("prayer",99));
            var owned=range?Set.of(861,882,10499,1099,2493,2495,2497,1065,2487,2489,2491,1718,1731,6585):
                Set.of(1387,11905,12899,20714,4089,4099,4109,4091,4101,4111,1718,1731,6585);
            var ready=new AfkTraining.Inputs(10,99,10,true,Map.of("item:882",1000L,"item:558",1000L,"item:556",1000L,"pool:weapon:11905",1000L,"pool:tome:20714",1000L));
            var prices=new HashMap<Integer,Long>();for(int id:SUPPLIES)prices.put(id,100L);prices.put(882,100L);
            var a=AfkGearSearch.style(owned,lv,range,false,PrayerBonuses.NONE,prices,range?882:0,null,ready,5,200000,Map.of(),0,true);
            var b=AfkGearSearch.style(owned,lv,range,false,PrayerBonuses.NONE,prices,range?882:0,null,ready,5,200000,Map.of(),0,false);
            assertTrue(a.complete);assertTrue(b.complete);assertTrue(a.visited<b.visited);
            assertNotNull(a.fastest);assertNotNull(b.fastest);
            assertEquals(b.fastest.profile.xp,a.fastest.profile.xp,1e-8);
            assertEquals(b.fastest.minutes,a.fastest.minutes,1e-8);
            assertEquals(b.longest.minutes,a.longest.minutes,1e-8);
            assertEquals(b.longest.profile.xp,a.longest.profile.xp,1e-8);
            assertTrue(a.unknown>0||range);
        }
    }
    @Test public void earlierOwnedArmourUnlockRemainsAvailableAcrossLevels(){
        var base=new GearCatalog.Levels(99,99,99,39,99,99,Map.of("prayer",99));
        var owned=Set.of(839,1095,1099,1063,1065,1718,1731);
        var prices=Map.of(882,1L);
        var a=ProgressionCatalog.style(base,true,42,owned,Map.of(),Set.of(),0,100000,false,PrayerBonuses.NONE,1,prices,882,null,0,
            ProgressionCandidates.PrayerScenario.NONE,true);
        var b=ProgressionCatalog.style(base,true,42,owned,Map.of(),Set.of(),0,100000,false,PrayerBonuses.NONE,1,prices,882,null,0,
            ProgressionCandidates.PrayerScenario.NONE,false);
        assertTrue(a.complete);assertTrue(b.complete);assertTrue(a.kits.size()<b.kits.size());
        assertTrue(a.kits.stream().anyMatch(k->k.gear.contains(1095)&&k.rateAt.apply(39)!=null));
        assertTrue(a.kits.stream().anyMatch(k->k.gear.contains(1099)&&k.rateAt.apply(39)==null&&k.rateAt.apply(40)!=null));
        var r=ProgressionSearchCalls.search(TrainingMath.xpForLevel(39),42,a.kits,owned,100000,Map.of(),Map.of(),prices,false,100000,true);
        var ref=ProgressionSearchCalls.search(TrainingMath.xpForLevel(39),42,b.kits,owned,100000,Map.of(),Map.of(),prices,false,100000,false);
        assertEquals(ProgressionSearch.Status.COMPLETE,r.status);assertEquals(ref.status,r.status);
        assertEquals(ref.fastest().orElseThrow().hours,r.fastest().orElseThrow().hours,1e-10);
        assertEquals(ref.fastest().orElseThrow().cash,r.fastest().orElseThrow().cash,1e-8);
    }
    @Test public void meleeOrdinaryFrontPreservesBudgetAndRouteObjectives(){
        var lv=new GearCatalog.Levels(80,99,99,99,99,99,Map.of("prayer",99));
        var pool=new ArrayList<CrabOptimizer.Gear>();var owned=new HashSet<Integer>();
        for(int id:new int[]{4151,4587,1718,1731,6585,7462,7461,7460,1127,1119,1125,1079,1073,1075,6737,6735}){
            var e=GearCatalog.ITEMS.get(id);if(e==null||!lv.permits(e))continue;
            pool.add(new CrabOptimizer.Gear(e,id%15,id%15,id%15,id%9,20,20,20,20,id%5));owned.add(id);
        }
        var input=new AfkTraining.Inputs(10,99,10,true,Map.of());
        var a=AfkGearSearch.melee(pool,owned,lv,TrainingMath.Skill.ATTACK,false,CrabOptimizer.Boost.PIETY,false,0,input,5,100000,List.of(),0,true);
        var b=AfkGearSearch.melee(pool,owned,lv,TrainingMath.Skill.ATTACK,false,CrabOptimizer.Boost.PIETY,false,0,input,5,100000,List.of(),0,false);
        assertTrue(a.complete);assertTrue(b.complete);assertTrue(a.visited<b.visited);
        assertEquals(b.fastest.profile.xp,a.fastest.profile.xp,1e-8);
        assertEquals(b.longest.minutes,a.longest.minutes,1e-8);
        assertEquals(b.longest.profile.xp,a.longest.profile.xp,1e-8);
        var g=ProgressionCatalog.melee(lv,TrainingMath.Skill.ATTACK,82,pool,owned,Map.of(),Set.of(),0,100000,false,1,
            CrabOptimizer.Boost.NONE,false,0,0,ProgressionCandidates.PrayerScenario.NONE,true);
        var h=ProgressionCatalog.melee(lv,TrainingMath.Skill.ATTACK,82,pool,owned,Map.of(),Set.of(),0,100000,false,1,
            CrabOptimizer.Boost.NONE,false,0,0,ProgressionCandidates.PrayerScenario.NONE,false);
        assertTrue(g.complete);assertTrue(h.complete);assertTrue(g.kits.size()<h.kits.size());
        var x=ProgressionSearchCalls.search(TrainingMath.xpForLevel(80),82,g.kits,owned,100000,Map.of(),Map.of(),Map.of(),false,100000,true);
        var y=ProgressionSearchCalls.search(TrainingMath.xpForLevel(80),82,h.kits,owned,100000,Map.of(),Map.of(),Map.of(),false,100000,false);
        assertEquals(ProgressionSearch.Status.COMPLETE,x.status);assertEquals(y.status,x.status);
        assertEquals(y.fastest().orElseThrow().hours,x.fastest().orElseThrow().hours,1e-10);
    }
    @Test public void pricedProgressionRetainsOrdinaryGearIdentityForFutureSales(){
        var base=new GearCatalog.Levels(99,99,99,80,99,99,Map.of("prayer",99));
        var owned=Set.of(861,882,1095,2497);
        var q=Map.of(1095,new ProgressionSearch.Quote(100,98),2497,new ProgressionSearch.Quote(200,196));
        var a=ProgressionCatalog.style(base,true,82,owned,q,q.keySet(),0,10000,false,PrayerBonuses.NONE,1,Map.of(882,1L),882,null,0,
            ProgressionCandidates.PrayerScenario.NONE,true);
        var b=ProgressionCatalog.style(base,true,82,owned,q,q.keySet(),0,10000,false,PrayerBonuses.NONE,1,Map.of(882,1L),882,null,0,
            ProgressionCandidates.PrayerScenario.NONE,false);
        assertTrue(a.complete);assertTrue(b.complete);assertEquals(b.visited,a.visited);
        assertEquals(b.kits.size(),a.kits.size());
        assertTrue(a.kits.stream().anyMatch(k->k.gear.contains(1095)));
    }
}
