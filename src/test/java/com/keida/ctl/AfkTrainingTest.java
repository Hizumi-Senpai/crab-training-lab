package com.keida.ctl;

import java.util.*;
import com.bestdps.data.GearSlot;
import com.bestdps.calc.PrayerBonuses;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.AfkTraining.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;

public class AfkTrainingTest {
    private static Inputs inputs(Map<String,Long> ready){return new Inputs(10,60,10,true,ready);}
    @Test public void prayerRefillIsInterventionEvenWithManyPotions(){
        var ledger=new ResourceLedger();ledger.item(2434,"Prayer potion",50);
        var p=new Profile("Piety",60000,2400,5,ledger,false,false);
        var r=evaluate(p,inputs(Map.of("item:2434",1000L)));
        assertEquals(1.5,r.minutes,1e-9);
        assertEquals(List.of("Prayer depletion / restore"),r.limiting);
        assertFalse(r.qualifies(5));
        assertEquals(1500,r.xpPerWindow(),1e-8);
    }
    @Test public void fastestMeetingAndLongestAreSeparateObjectives(){
        var ledger=new ResourceLedger();
        var boost=evaluate(new Profile("boost",70000,0,5,ledger,false,false),inputs(Map.of()));
        var plain=evaluate(new Profile("plain",50000,0,Double.POSITIVE_INFINITY,ledger,false,false),inputs(Map.of()));
        assertSame(boost,fastestMeeting(List.of(boost,plain),5).orElseThrow());
        assertSame(plain,fastestMeeting(List.of(boost,plain),8).orElseThrow());
        assertSame(plain,longest(List.of(boost,plain)).orElseThrow());
        assertTrue(AfkDialog.describe(List.of(boost,plain),8).contains("Fastest meeting entered window: plain"));
    }
    @Test public void unknownReadyStockCannotQualifyEvenWithKnownUpperLimit(){
        var ledger=new ResourceLedger();ledger.ready(882,"Arrows",200);
        var p=new Profile("bow",60000,0,Double.POSITIVE_INFINITY,ledger,false,false);
        var unknown=evaluate(p,inputs(Map.of()));
        assertEquals(10,unknown.minutes,0);assertFalse(unknown.qualifies(5));
        assertEquals(List.of("Arrows"),unknown.unknown);
        var known=evaluate(p,inputs(Map.of("item:882",10L)));
        assertEquals(3,known.minutes,0);assertTrue(known.qualifies(3));
        assertEquals(0,evaluate(p,inputs(Map.of("item:882",0L))).minutes,0);
    }
    @Test public void readyChargesSeparateFromReplacementRunes(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of());
        var kit=Map.of(GearSlot.WEAPON,ITEMS.get(11905));
        var p=score(kit,false,lv,false,PrayerBonuses.NONE,1,null,0,Map.of());
        assertNotNull(p);
        var profile=AfkTraining.style(p,lv,false,false,PrayerBonuses.NONE,0,Map.of()).get(0);
        assertEquals(1,profile.ledger.readyLines().size());
        assertEquals("pool:weapon",profile.ledger.readyLines().get(0).key);
        assertTrue(profile.ledger.lines().stream().anyMatch(x->x.itemId==560));
        assertTrue(evaluate(profile,inputs(Map.of("item:560",100000L))).unknown.contains("Remaining loaded casts"));
        assertEquals(2.4,evaluate(profile,inputs(Map.of("pool:weapon",60L))).minutes,1e-9);
    }
    @Test public void rangedRecoveryNotCreditedToUninterruptedWindow(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of());
        var kit=Map.of(GearSlot.WEAPON,ITEMS.get(861),GearSlot.AMMO,ITEMS.get(882),GearSlot.CAPE,ITEMS.get(10499));
        var p=score(kit,true,lv,false,PrayerBonuses.NONE,1,null,0,Map.of());
        assertNotNull(p);
        var ledger=TrainingResources.style(p,true,lv,false,1,Map.of());
        var ready=ledger.readyLines().stream().filter(x->x.itemId==882).findFirst().orElseThrow();
        var replacement=ledger.lines().stream().filter(x->x.itemId==882).findFirst().orElseThrow();
        assertEquals(TrainingUpkeep.attacks(p.result.getAttackSpeed(),1),ready.rate,0);
        assertTrue(ready.rate>replacement.rate);
    }
    @Test public void manualCastAndUnconfirmedHealthCannotQualify(){
        var p=new Profile("manual",60000,0,Double.POSITIVE_INFINITY,new ResourceLedger(),true,false);
        assertEquals(0,evaluate(p,inputs(Map.of())).minutes,0);
        var unconfirmed=evaluate(new Profile("ordinary",60000,0,Double.POSITIVE_INFINITY,new ResourceLedger(),false,false),new Inputs(8,60,10,false,Map.of()));
        assertFalse(unconfirmed.qualifies(1));
    }
    @Test public void meleeRecalculatesXpWhenBoostsRemoved(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of());
        var w=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4151),0,82,0,82);
        var style=w.entry.styles.get(0);
        var p=CrabOptimizer.score(List.of(w),style,lv,TrainingMath.Skill.ATTACK,1,CrabOptimizer.Boost.SUPER_PIETY);
        var profiles=AfkTraining.melee(p,lv,TrainingMath.Skill.ATTACK,CrabOptimizer.Boost.SUPER_PIETY,true,12,0);
        assertEquals(4,profiles.size());
        assertEquals(p.xp,profiles.get(0).xp,1e-9);
        assertTrue(profiles.get(0).xp>profiles.get(3).xp);
        assertEquals(5,profiles.get(0).refreshMinutes,0);
        assertTrue(Double.isNaN(AfkTraining.melee(p,lv,TrainingMath.Skill.ATTACK,CrabOptimizer.Boost.SUPER,false,12,0).get(0).refreshMinutes));
    }
    @Test public void zeroMinuteManualCastNeverWinsLongestEvenWithPositiveXp(){
        var p=new Profile("manual",90000,0,Double.POSITIVE_INFINITY,new ResourceLedger(),true,false);
        var r=evaluate(p,new Inputs(10,99,10,true,Map.of()));
        assertFalse(r.qualifies(0));assertTrue(longest(List.of(r)).isEmpty());
    }
    @Test public void blowpipeWindowUsesWorstCaseScaleConsumptionButEconomicsUsesExpectation(){
        var lv=XpBenchmark.MAX;
        var kit=Map.of(GearSlot.WEAPON,ITEMS.get(12926),GearSlot.AMMO,ITEMS.get(11230));
        var plan=score(kit,true,lv,false,PrayerBonuses.NONE,1,null,0,Map.of(12934,100L,11230,50L));
        var profile=AfkTraining.style(plan,lv,true,false,PrayerBonuses.NONE,0,Map.of(12934,100L,11230,50L)).get(0);
        var r=evaluate(profile,new Inputs(10,99,10,true,Map.of("pool:darts",1000L,"pool:scales",200L)));
        assertEquals(4,r.minutes,1e-8);assertFalse(r.qualifies(5));
        assertTrue(r.limiting.get(0).contains("scales"));
    }
    @Test public void disputedMechanicsStayVisibleInResourceAndAfkPreviews(){
        var lv=XpBenchmark.MAX;
        var kit=Map.of(GearSlot.WEAPON,ITEMS.get(9185),GearSlot.AMMO,ITEMS.get(881),GearSlot.SHIELD,ITEMS.get(32879));
        var p=score(kit,true,lv,false,PrayerBonuses.NONE,1,null,0,Map.of(881,100L));
        assertNotNull(p);
        var ledger=TrainingResources.style(p,true,lv,false,1,Map.of(881,100L));
        assertTrue(ledger.caveats().stream().anyMatch(n->n.startsWith("Unverified:")&&n.contains("Barbed")&&n.contains("Hopper")));
        var profile=AfkTraining.style(p,lv,true,false,PrayerBonuses.NONE,0,Map.of(881,100L)).get(0);
        var result=evaluate(profile,inputs(Map.of("item:881",2000L)));
        assertTrue(AfkDialog.describe(List.of(result),1).contains("Unverified: Barbed"));
        var search=new AfkGearSearch.Result(true,1,1,0,result,result);
        assertTrue(AfkGearDialog.describe(search).contains("Unverified: Barbed"));
        assertEquals(p.upkeep,ledger.modeledCost(Map.of(881,100L)),1e-7);
    }
}
