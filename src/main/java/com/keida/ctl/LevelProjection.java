package com.keida.ctl;

import java.util.*;
import java.util.function.IntToDoubleFunction;
import static com.keida.ctl.TrainingMath.*;

/** Fixed-kit, fixed-stance projection with level breakpoints in the selected skill only. */
final class LevelProjection {
    private static final int[] THRESHOLDS=new int[100];
    static {for(int i=1;i<=99;i++)THRESHOLDS[i]=xpForLevel(i);}
    static int levelForXp(int xp){
        if(xp<0||xp>200_000_000)throw new IllegalArgumentException("invalid XP");
        int i=99;while(i>1&&xp<THRESHOLDS[i])i--;return i;
    }
    static double hours(int currentXp,int target,IntToDoubleFunction rateAtLevel){
        long remaining=remaining(currentXp,target);
        if(remaining==0)return 0;
        double total=0;int start=levelForXp(currentXp);
        for(int lv=start;lv<target;lv++){
            long xp=THRESHOLDS[lv+1]-Math.max(currentXp,THRESHOLDS[lv]);
            double rate=rateAtLevel.applyAsDouble(lv);
            if(!Double.isFinite(rate)||rate<=0)return Double.POSITIVE_INFINITY;
            total+=xp/rate;
        }
        return total;
    }
    static GearCatalog.Levels at(GearCatalog.Levels base,Skill skill,int level){
        Map<String,Integer> extra=new HashMap<>(base.extra);
        extra.put(skill.name().toLowerCase(Locale.ROOT),level);
        return new GearCatalog.Levels(skill==Skill.ATTACK?level:base.attack,
            skill==Skill.STRENGTH?level:base.strength,skill==Skill.DEFENCE?level:base.defence,
            skill==Skill.RANGED?level:base.ranged,skill==Skill.MAGIC?level:base.magic,base.hp,extra);
    }
    static final class Rate {
        final double xp,upkeep;
        Rate(double xp,double upkeep){this.xp=xp;this.upkeep=upkeep;}
    }
    static final class Projection {
        final boolean complete;
        final double hours,consumption;
        final int blockedLevel;
        Projection(boolean complete,double hours,double consumption,int blockedLevel){
            this.complete=complete;this.hours=hours;this.consumption=consumption;this.blockedLevel=blockedLevel;
        }
    }
    static int level(GearCatalog.Levels base,Skill skill){
        switch(skill){case ATTACK:return base.attack;case STRENGTH:return base.strength;case DEFENCE:return base.defence;
            case RANGED:return base.ranged;case MAGIC:return base.magic;default:throw new IllegalArgumentException("skill");}
    }
    /** Integrate time and replacement consumption at actual level boundaries.
     * Unknown price does not block time. Unusable kit blocks the projection,
     * never skip the inaccessible levels or present a partial total. */
    static Projection project(int xp,int target,GearCatalog.Levels base,Skill skill,java.util.function.IntFunction<Rate> calculate){
        long left=remaining(xp,target);
        if(left==0)return new Projection(true,0,0,0);
        int start=levelForXp(xp);
        if(start!=level(base,skill))return new Projection(false,Double.NaN,Double.NaN,start);
        double hours=0,cost=0;
        for(int l=start;l<target;l++){
            var r=calculate.apply(l);
            if(r==null||!Double.isFinite(r.xp)||r.xp<=0)return new Projection(false,Double.NaN,Double.NaN,l);
            double segment=(THRESHOLDS[l+1]-Math.max(xp,THRESHOLDS[l]))/r.xp;
            hours+=segment;
            cost+=Double.isFinite(r.upkeep)&&r.upkeep>=0?segment*r.upkeep:Double.NaN;
        }
        return new Projection(true,hours,cost,0);
    }
    static Projection melee(CrabOptimizer.Result kit,int xp,int target,GearCatalog.Levels base,Skill skill,double uptime,
                            CrabOptimizer.Boost boost,TrainingUpkeep.Prices prices,double fixedUpkeep){
        return project(xp,target,base,skill,l->{
            var lv=at(base,skill,l);
            if(kit.gear.stream().anyMatch(g->!lv.permits(g.entry)))return null;
            var r=CrabOptimizer.score(kit.gear,kit.style,lv,skill,uptime,boost);
            return new Rate(r.xp,TrainingUpkeep.melee(r,prices,uptime).total()+fixedUpkeep);
        });
    }
    static Projection style(OtherStyleOptimizer.Plan kit,int xp,int target,GearCatalog.Levels base,boolean range,boolean potion,
                            com.bestdps.calc.PrayerBonuses prayer,double uptime,Map<Integer,Long> prices,double restoration){
        Skill skill=OtherStyleOptimizer.defenceTraining(base)?Skill.DEFENCE:range?Skill.RANGED:Skill.MAGIC;
        String attack=kit.result.getAttackType();
        var stance=!range||OtherStyleOptimizer.defenceTraining(base)?OtherStyleOptimizer.RangedStance.AUTO:
            attack.equals("ranged accurate")||attack.equals("ranged short fuse")?OtherStyleOptimizer.RangedStance.ACCURATE:OtherStyleOptimizer.RangedStance.RAPID;
        return project(xp,target,base,skill,l->{
            var lv=at(base,skill,l);
            var r=OtherStyleOptimizer.score(kit.kit,range,lv,potion,prayer,uptime,kit.spell,kit.cost,prices,false,stance);
            return r==null?null:new Rate(r.xp,r.upkeep+restoration);
        });
    }
    static double rate(CrabOptimizer.Result kit,GearCatalog.Levels base,Skill skill,int level,double uptime,CrabOptimizer.Boost boost){
        var levels=at(base,skill,level);
        if(kit.gear.stream().anyMatch(g->!levels.permits(g.entry)))return 0;
        return CrabOptimizer.score(kit.gear,kit.style,levels,skill,uptime,boost).xp;
    }
    /** Lazily cache each kit's modeled level rate; invalidated when the snapshot changes. */
    static final class Rates implements IntToDoubleFunction {
        private final double[] rates=new double[100];
        private final IntToDoubleFunction calculate;
        Rates(IntToDoubleFunction calculate){this.calculate=calculate;Arrays.fill(rates,Double.NaN);}
        public double applyAsDouble(int level){
            if(Double.isNaN(rates[level]))rates[level]=calculate.applyAsDouble(level);
            return rates[level];
        }
    }
}
