package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;

public class XpSearchGuardTest {
    @Test public void limitsFailClosedAndDoNotPopulateCache(){
        var q=new StyleQuery(true,XpBenchmark.MAX,Set.of(861,10499,1718,2491,2503),
            XpBenchmark.quotes(),false,false,PrayerBonuses.NONE,.9,0,null,false);
        var cache=new ResultCache();
        var guards=List.of(new XpSearchGuard(1,100000,100000,10000,10000),
            new XpSearchGuard(100000,1,100000,10000,10000),
            new XpSearchGuard(100000,100000,1,10000,10000),
            new XpSearchGuard(100000,100000,100000,1,10000),
            new XpSearchGuard(100000,100000,100000,10000,1));
        var reasons=List.of("attack work limit","equipment work limit","scoring work limit","equipment batch limit","retained equipment limit");
        for(int n=0;n<guards.size();n++){
            final var guard=guards.get(n);
            var ex=assertThrows(XpSearchGuard.Limit.class,()->cache.remember(q,q.calculate(0,guard)));
            assertEquals(reasons.get(n),ex.getMessage());assertNull(cache.lookup(q,0));assertEquals(0,cache.size());
        }
        var completed=q.calculate(0);cache.remember(q,completed);
        assertNotNull(cache.lookup(q,0).best(0));
    }
    @Test public void guardedFrontiersPreserveAllWitnessesInBothStyles(){
        for(boolean range:new boolean[]{true,false}){
            var prices=XpBenchmark.quotes();
            var owned=range?Set.of(861,10499,2491):Set.of(1381,4089,4091);
            var lv=XpBenchmark.MAX;
            var a=frontier(range,lv,owned,prices,5_000_000,false,PrayerBonuses.NONE,.9,range?882:0,
                range?null:Spell.FIRE_STRIKE,false,null,true);
            var q=new StyleQuery(range,lv,owned,prices,true,false,PrayerBonuses.NONE,.9,range?882:0,
                range?null:Spell.FIRE_STRIKE,false);
            var b=q.calculate(5_000_000);
            assertEquals(a.points,b.points);
            for(long cap:new long[]{1,1_000_000,5_000_000}){
                assertEquals(a.at(cap).stream().map(XpBenchmark::witness).collect(java.util.stream.Collectors.toList()),
                    b.at(cap).stream().map(XpBenchmark::witness).collect(java.util.stream.Collectors.toList()));
            }
        }
    }
    @Test public void releaseWarningsFollowActualKitAndAttack(){
        var bolt=new Plan(Map.of(GearSlot.WEAPON,ITEMS.get(9174),GearSlot.AMMO,ITEMS.get(881)),null,null,1,0,0);
        assertTrue(ReleaseModelNotes.style(bolt).contains("Barbed"));
        var hopper=new Plan(Map.of(GearSlot.WEAPON,ITEMS.get(9185),GearSlot.SHIELD,ITEMS.get(32879)),null,null,1,0,0);
        assertTrue(ReleaseModelNotes.style(hopper).contains("Hopper"));
        var ordinary=new Plan(Map.of(GearSlot.WEAPON,ITEMS.get(1381),GearSlot.SHIELD,ITEMS.get(25574)),null,Spell.FIRE_STRIKE,1,0,0);
        assertTrue(ReleaseModelNotes.style(ordinary).isEmpty());
        var water=new Plan(ordinary.kit,null,Spell.WATER_BOLT,1,0,0);
        assertTrue(ReleaseModelNotes.style(water).contains("pinned reference"));
    }
}
