package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.calc.RollMath;
import com.bestdps.data.GearSlot;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;

/** Perfect-accuracy ceiling for compatible ordinary projectile attacks only.
 * Omit nonlinear weapons and bolt procs. Never use rounded XP for pruning. */
final class ProjectileCeiling {
    private final int rapid,accurate,speed,pipe;
    private final double uptime;
    private final boolean defensive;

    static ProjectileCeiling create(Item w,GearCatalog.Levels lv,boolean potion,PrayerBonuses prayer,double uptime){
        String name=w.gear.getNormalizedName();
        if(w.selfAmmo()||w.atlatl()||w.salamander()||w.ralos()||name.contains("dark bow")||
            name.contains("twisted bow")||name.contains("ogre bow")||name.contains("karil's")||
            name.contains("crystal bow")||name.contains("bow of faerdhinen"))return null;
        return new ProjectileCeiling(w,lv,potion,prayer,uptime);
    }
    private ProjectileCeiling(Item w,GearCatalog.Levels lv,boolean potion,PrayerBonuses prayer,double uptime){
        int level=lv.ranged+(potion?4+lv.ranged/10:0);
        rapid=RollMath.effectiveDamageLevel(level,prayer.getRangedStrength(),0);
        accurate=RollMath.effectiveDamageLevel(level,prayer.getRangedStrength(),3);
        speed=w.gear.getSpeed();
        pipe=w.blowpipe()&&!w.woodenPipe()?Math.max(0,20-w.gear.getBonuses().getRangedStrength()):0;
        this.uptime=uptime;
        this.defensive=defenceTraining(lv);
    }
    double upper(State state,Item ammo){
        String name=ammo.gear.getNormalizedName();
        if(hopperApplies(state.kit)||name.endsWith("(e)"))return Double.POSITIVE_INFINITY;
        int strength=state.damage+ammo.gear.getBonuses().getRangedStrength()+pipe;
        if(quiver(state.kit.get(GearSlot.CAPE)))strength++;
        var hands=state.kit.get(GearSlot.HANDS);
        boolean gloves=hands!=null&&(hands.gear.getId()==8842||hands.gear.getId()==26467);
        int minimum=name.startsWith("seeking ")?3:1;
        if(defensive)return ceiling(rapid,strength,gloves,minimum,speed);
        int ticks=Math.max(1,speed-1);
        return Math.max(ceiling(rapid,strength,gloves,minimum,ticks),ceiling(accurate,strength,gloves,minimum,speed));
    }
    private double ceiling(int level,int strength,boolean gloves,int minimum,int ticks){
        // Allow the stronger Elite Void modifier even when the gloves are the only piece.
        int hit=RollMath.maxHitFromEffective(gloves?level*9/8:level,strength);
        double dps=RollMath.expectedHitAfterArmour(1,0,hit,0,minimum)/(ticks*.6);
        return defensive?defenceRate(true,dps,uptime):rate(true,dps,ticks,0,uptime);
    }
}
