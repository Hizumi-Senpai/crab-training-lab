package com.keida.ctl;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.TrainingMath.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
public class LevelCashflowTest {
    @Test public void integratePartialLevelAndUnknownCosts(){
        var lv=new GearCatalog.Levels(50,50,50,50,50,50);
        int xp=xpForLevel(50)+100;
        var r=LevelProjection.project(xp,52,lv,Skill.RANGED,l->new LevelProjection.Rate(l==50?50000:60000,l==50?100:200));
        double a=(xpForLevel(51)-xp)/50000.0,b=(xpForLevel(52)-xpForLevel(51))/60000.0;
        assertTrue(r.complete);assertEquals(a+b,r.hours,1e-12);assertEquals(a*100+b*200,r.consumption,1e-12);
        var unknown=LevelProjection.project(xp,52,lv,Skill.RANGED,l->new LevelProjection.Rate(50000,Double.NaN));
        assertTrue(unknown.complete);assertTrue(Double.isNaN(unknown.consumption));assertTrue(unknown.hours>0);
        var blocked=LevelProjection.project(xp,52,lv,Skill.RANGED,l->l==50?new LevelProjection.Rate(50000,0):null);
        assertFalse(blocked.complete);assertEquals(51,blocked.blockedLevel);assertTrue(Double.isNaN(blocked.hours));
        assertFalse(LevelProjection.project(xpForLevel(49),52,lv,Skill.RANGED,l->new LevelProjection.Rate(1,1)).complete);
    }
    @Test public void rangedAndMagicPreserveActualStanceAndOnlyTargetLevel(){
        var lv=new GearCatalog.Levels(70,75,60,50,50,70);
        var prices=Map.of(882,10L,558,10L,554,10L,556,10L);
        for(boolean range:new boolean[]{true,false}){
            var kit=new EnumMap<GearSlot,Item>(GearSlot.class);kit.put(GearSlot.WEAPON,ITEMS.get(range?861:1387));
            if(range)kit.put(GearSlot.AMMO,ITEMS.get(882));
            var p=score(kit,range,lv,false,PrayerBonuses.NONE,1,range?null:Spell.FIRE_STRIKE,0,prices,false,range?RangedStance.ACCURATE:RangedStance.AUTO);
            assertNotNull(p);
            var r=LevelProjection.style(p,xpForLevel(50),55,lv,range,false,PrayerBonuses.NONE,1,prices,100);
            assertTrue(r.complete);
            double total=0,cost=0;
            for(int l=50;l<55;l++){
                var next=LevelProjection.at(lv,range?Skill.RANGED:Skill.MAGIC,l);
                assertEquals(75,next.strength);assertEquals(60,next.defence);
                assertEquals(range?50:l,next.magic);assertEquals(range?l:50,next.ranged);
                var q=score(kit,range,next,false,PrayerBonuses.NONE,1,p.spell,0,prices,false,range?RangedStance.ACCURATE:RangedStance.AUTO);
                double hours=(xpForLevel(l+1)-xpForLevel(l))/q.xp;total+=hours;cost+=hours*(q.upkeep+100);
            }
            assertEquals(total,r.hours,1e-12);assertEquals(cost,r.consumption,1e-8);
        }
    }
    @Test public void defenceAndMeleeStayWithinSelectedTrainingSkill(){
        var base=new GearCatalog.Levels(70,75,60,70,70,70);
        var lv=defenceTraining(base,true);
        var kit=Map.of(GearSlot.WEAPON,ITEMS.get(861),GearSlot.AMMO,ITEMS.get(882));
        var prices=Map.of(882,10L);
        var p=score(kit,true,lv,false,PrayerBonuses.NONE,1,null,0,prices,false,RangedStance.AUTO);
        assertNotNull(p);
        var def=LevelProjection.style(p,xpForLevel(60),62,lv,true,false,PrayerBonuses.NONE,1,prices,0);
        assertTrue(def.complete);
        assertEquals((xpForLevel(62)-xpForLevel(60))/p.xp,def.hours,1e-12);
        assertEquals(def.hours*p.upkeep,def.consumption,1e-8);
        var w=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4151),0,82,0,82);
        var stance=w.entry.styles.stream().filter(x->x.stance.share(Skill.ATTACK)>0).findFirst().orElseThrow();
        var melee=CrabOptimizerCalls.score(List.of(w),stance,base,Skill.ATTACK,1);
        var mp=LevelProjection.melee(melee,xpForLevel(70),72,base,Skill.ATTACK,1,CrabOptimizer.Boost.NONE,
            new TrainingUpkeep.Prices(0,0,0,0,0,0),500);
        assertTrue(mp.complete);assertEquals(mp.hours*500,mp.consumption,1e-8);
        assertEquals(LevelProjection.hours(xpForLevel(70),72,l->LevelProjection.rate(melee,base,Skill.ATTACK,l,1,CrabOptimizer.Boost.NONE)),mp.hours,1e-12);
    }
}
