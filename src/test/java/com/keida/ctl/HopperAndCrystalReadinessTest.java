package com.keida.ctl;
import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;

public class HopperAndCrystalReadinessTest {
    static final GearCatalog.Levels MAX=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("elves",1,"roving",1,"agility",99,"prayer",99));
    static Map<GearSlot,Item> kit(int... ids){
        var k=new EnumMap<GearSlot,Item>(GearSlot.class);
        for(int id:ids){var i=ITEMS.get(id);assertNotNull("item "+id,i);k.put(i.gear.getSlot(),i);}return k;
    }
    @Test public void hopperReferencePrimaryAndEstimatedExtraShot(){
        var k=kit(9185,9144,32879);
        var p=score(k,true,MAX,false,PrayerBonuses.NONE,1,null,0,Map.of(9144,10L),false,RangedStance.RAPID);
        assertNotNull(p);assertTrue(hopperApplies(k));
        // Independent enumeration of the chosen scaled-roll assumption.
        int mainMax=30;
        double acc=p.result.getAccuracy(),extra=0,primary=0;
        for(int h=0;h<=mainMax;h++){extra+=Math.max(1,h/3);primary+=Math.max(1,h);}
        assertEquals(acc*(primary+.11*2/3*extra)/(mainMax+1),p.result.getExpectedHit(),1e-9);
        assertEquals(40,p.result.getMaxHit());
        double a=TrainingUpkeep.attacks(p.result.getAttackSpeed(),1);
        var ledger=TrainingResources.style(p,true,MAX,false,1,Map.of(9144,10L));
        assertEquals(a*1.11,ledger.lines().stream().filter(l->l.itemId==9144).findFirst().orElseThrow().rate,1e-8);
        assertEquals(2*a,ledger.readyLines().stream().filter(l->l.itemId==9144).findFirst().orElseThrow().rate,1e-8);
        assertFalse(hopperApplies(kit(806,32879)));
        assertEquals(Double.POSITIVE_INFINITY,ProjectileCeiling.create(ITEMS.get(9185),MAX,false,PrayerBonuses.NONE,1)
            .upper(new State(kit(9185,32879),12,1,0),ITEMS.get(9144)),0);
    }
    @Test public void hopperPreservedInEconomicAndNormalSearch(){
        var owned=Set.of(9185,32879,9144,22249,10499);
        var prices=Map.of(9144,10L,2434,100L);
        var a=EconomicSearch.search(true,MAX,owned,prices,0,false,PrayerBonuses.NONE,1,9144,null,false,99,12,10000,true,true,false);
        var b=EconomicSearch.search(true,MAX,owned,prices,0,false,PrayerBonuses.NONE,1,9144,null,false,99,12,10000,false,true,false);
        assertTrue(a.complete);assertTrue(b.complete);
        for(var y:b.options)assertTrue(a.options.stream().anyMatch(x->x.plan.xp+1e-8>=y.plan.xp&&x.plan.cost<=y.plan.cost&&(Double.isNaN(y.upkeep)?Double.isNaN(x.upkeep):x.upkeep<=y.upkeep+1e-8)&&x.prayerMinutes+1e-8>=y.prayerMinutes));
        var normal=search(true,MAX,Set.of(9185,32879),prices,0,false,PrayerBonuses.NONE,1,9144,null,false);
        assertFalse(normal.isEmpty());assertTrue(hopper(normal.get(0).kit));
    }
    @Test public void crystalArmourRequiresSeparateReadyBalances(){
        var lv=upkeepScenario(MAX,80,60);
        var k=kit(25865,23971,23979);
        var p=score(k,true,lv,false,PrayerBonuses.NONE,1,null,0,Map.of());
        assertNotNull(p);
        var profile=AfkTraining.style(p,lv,true,false,PrayerBonuses.NONE,0,Map.of()).get(0);
        var missing=AfkTraining.evaluate(profile,new AfkTraining.Inputs(10,99,10,true,Map.of("pool:weapon",1000L,"pool:crystal:23971",3L)));
        assertFalse(missing.qualifies(1));
        var r=AfkTraining.evaluate(profile,new AfkTraining.Inputs(10,99,10,true,Map.of("pool:weapon",1000L,"pool:crystal:23971",3L,"pool:crystal:23979",8L)));
        assertEquals(3,r.minutes,1e-9);assertTrue(r.qualifies(3));assertFalse(r.qualifies(5));
        assertEquals(Map.of("pool:crystal:23971",3L),AfkGearDialog.parse("pool:crystal:23971=3"));
    }
    @Test public void crystalBowReactivationDoesNotBypassQuest(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("roving",1,"agility",50));
        assertNull(ProgressionAcquisition.shared(23983,Map.of(),lv,Set.of(23985)));
        assertNotNull(ProgressionAcquisition.shared(23983,Map.of(),MAX,Set.of(23985)));
    }
    @Test public void hopperDiamondProcSuppressionMatchesIndependentConditionalEnumeration(){
        var k=kit(9185,9243,32879);
        var p=score(k,true,MAX,false,PrayerBonuses.NONE,1,null,0,Map.of(9243,100L),false,RangedStance.RAPID);
        assertNotNull(p);
        int strength=k.values().stream().mapToInt(i->i.gear.getBonuses().getRangedStrength()).sum();
        int max=(107*(strength+64)+320)/640,procMax=max*115/100;
        double a=p.result.getAccuracy(),primary=0,proc=0,secondary=0,secondProc=0;
        for(int h=0;h<=max;h++){primary+=Math.max(1,h)/(max+1.0);secondary+=Math.max(1,h/3)/(max+1.0);}
        for(int h=0;h<=procMax;h++){proc+=Math.max(1,h)/(procMax+1.0);secondProc+=Math.max(1,h/3)/(procMax+1.0);}
        double ordinary=a*primary,extra=a*2/3*secondary;
        double expected=0;
        // Joint outcomes: primary procs -> no second proc; otherwise
        // second has one-third the ordinary diamond proc probability.
        for(int first=0;first<=1;first++)for(int second=0;second<=1;second++){
            double fp=first==1?.10:.90,sp=first==1?0:.10/3;
            double weight=fp*(second==1?sp:1-sp);
            expected+=weight*((first==1?proc:ordinary)+.11*(second==1?secondProc:extra));
        }
        assertEquals(expected,p.result.getExpectedHit(),1e-9);
        assertEquals(expected*3.5*6000/p.result.getAttackSpeed(),p.xp,1e-7);
        // This checks the explicitly documented probability/rounding model,
        // not whether that model is the actual live game implementation.
    }
}
