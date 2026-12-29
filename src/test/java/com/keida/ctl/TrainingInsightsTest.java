package com.keida.ctl;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class TrainingInsightsTest {
    @Test public void recentXpDecaysDuringIdleAndSessionIncludesBreaks(){
        var s=new RecentXpRate();s.sample(1000,0);assertFalse(s.started());
        s.sample(1020,1_000_000_000L);assertTrue(s.started());assertTrue(Double.isNaN(s.recent(10_000_000_000L)));
        for(int t=2;t<=121;t++)s.sample(1020+(t-1)*20,t*1_000_000_000L);
        double active=s.recent(121_000_000_000L);
        assertTrue(active>70000&&active<74000);
        assertTrue(s.recent(151_000_000_000L)<active);
        assertTrue(s.recent(181_000_000_000L)<active/2);
        assertTrue(s.average(181_000_000_000L)<s.average(121_000_000_000L));
        long before=s.gained();s.sample(3420,182_000_000_000L);assertEquals(before,s.gained());
        s.clear();assertFalse(s.started());
    }
    @Test public void xpResetInvalidatesSample(){
        var s=new RecentXpRate();s.sample(1000,0);s.sample(1020,1_000_000_000L);
        s.sample(500,2_000_000_000L);assertFalse(s.started());assertEquals(0,s.gained());
    }
    @Test public void upkeepRatesAndUnavailablePrices(){
        var p=new TrainingUpkeep.Prices(10000,20000,8000,300,5000,2000000);
        assertEquals(60000,TrainingUpkeep.doses(p.divine,12),0);
        assertEquals(780000,TrainingUpkeepCalls.scythe(p,5,1),0);
        assertEquals(300000,TrainingUpkeepCalls.tentacle(p,4,1),0);
        assertEquals(90000,TrainingUpkeep.moonArmour(3,.9),.001);
        assertTrue(Double.isNaN(TrainingUpkeep.doses(0,12)));
        assertEquals(0,TrainingUpkeep.doses(0,0),0);
    }
    @Test public void projectionIntegratesPartialAndFullLevels(){
        int xp=TrainingMath.xpForLevel(50)+100;
        var lv=new GearCatalog.Levels(80,50,80,80,80,80);
        double expected=(TrainingMath.xpForLevel(51)-xp)/50000.0+
            (TrainingMath.xpForLevel(52)-TrainingMath.xpForLevel(51))/60000.0;
        assertEquals(expected,hours(xp,52,lv,l->l==50?50000:60000),1e-12);
        assertEquals(0,hours(xp,50,lv,l->0),0);
        assertTrue("no rate, no time",Double.isNaN(hours(xp,52,lv,l->0)));
        assertEquals(99,LevelProjection.levelForXp(200000000));
        assertEquals(50,LevelProjection.levelForXp(xp));
    }
    @Test public void projectionsPreserveOtherLevels(){
        var base=new GearCatalog.Levels(80,85,75,90,80,92,Map.of("strength",85,"smithing",70));
        var next=LevelProjection.at(base,TrainingMath.Skill.STRENGTH,86);
        assertEquals(80,next.attack);assertEquals(86,next.strength);assertEquals(75,next.defence);
        assertEquals(Integer.valueOf(86),next.extra.get("strength"));assertEquals(Integer.valueOf(70),next.extra.get("smithing"));
    }
    @Test public void actualEngineProjectionUsesImprovingStrength(){
        var g=UpgradePlannerTest.SCIM;var lv=new GearCatalog.Levels(80,85,75,90,80,92);
        var goal=TrainingMath.Skill.STRENGTH;
        var r=CrabOptimizer.rank(List.of(g),lv,goal,false,1,CrabOptimizer.Boost.NONE).get(0);
        int xp=TrainingMath.xpForLevel(85);
        double projected=LevelProjection.melee(r,xp,99,lv,goal,1,CrabOptimizer.Boost.NONE,new TrainingUpkeep.Prices(0,0,0,0,0,0),0).hours;
        assertTrue(projected<TrainingMath.hours(TrainingMath.remaining(xp,99),r.xp));
    }
    private static double hours(int xp,int target,GearCatalog.Levels lv,java.util.function.IntToDoubleFunction rate){
        return LevelProjection.project(xp,target,lv,TrainingMath.Skill.STRENGTH,l->new LevelProjection.Rate(rate.applyAsDouble(l),0)).hours;
    }
}
