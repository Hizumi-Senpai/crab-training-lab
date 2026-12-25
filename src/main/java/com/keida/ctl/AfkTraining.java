package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;

/** Read-only comparison of time to the first intervention that maintains
 * the selected modeled XP rate. A supply stockpile is not an AFK window.
 * Full attacking rate (not average uptime) consumes ready resources.
 * No clicks, alerts, inferred live timers, or guaranteed safety. */
final class AfkTraining {
    private AfkTraining(){}
    static final class Profile {
        final String label;
        final double xp,prayerPerHour,refreshMinutes;
        final ResourceLedger ledger;
        final boolean manual,healthOrDurabilityUnknown;
        Profile(String label,double xp,double prayerPerHour,double refreshMinutes,ResourceLedger ledger,
                boolean manual,boolean healthOrDurabilityUnknown){
            this.label=label;this.xp=xp;this.prayerPerHour=prayerPerHour;this.refreshMinutes=refreshMinutes;
            this.ledger=ledger;this.manual=manual;this.healthOrDurabilityUnknown=healthOrDurabilityUnknown;
        }
    }
    static final class Inputs {
        final double resetMinutes,otherMinutes;
        final int prayerPoints;
        final Map<String,Long> ready;
        final boolean otherConfirmed;
        Inputs(double resetMinutes,int prayerPoints,double otherMinutes,boolean otherConfirmed,Map<String,Long> ready){
            if(!Double.isFinite(resetMinutes)||resetMinutes<0||resetMinutes>10||prayerPoints< -1||
                !Double.isFinite(otherMinutes)||otherMinutes<0)throw new IllegalArgumentException("invalid AFK assumptions");
            this.resetMinutes=resetMinutes;this.prayerPoints=prayerPoints;this.otherMinutes=otherMinutes;
            this.otherConfirmed=otherConfirmed;this.ready=Map.copyOf(ready);
        }
    }
    static final class Result {
        final Profile profile;
        final double minutes;
        final List<String> limiting,unknown;
        Result(Profile p,double m,List<String> limiting,List<String> unknown){
            profile=p;minutes=m;this.limiting=List.copyOf(limiting);this.unknown=List.copyOf(unknown);
        }
        boolean qualifies(double target){return unknown.isEmpty()&&minutes>0&&minutes>=target&&Double.isFinite(profile.xp)&&profile.xp>0;}
        double xpPerWindow(){return profile.xp*minutes/60;}
    }
    static Result evaluate(Profile p,Inputs in){
        var bounds=new LinkedHashMap<String,Double>();var unknown=new ArrayList<String>();
        bounds.put("Crab relocation (assumed remaining)",in.resetMinutes);
        if(p.manual)bounds.put("Manual casting",0.0);
        if(p.prayerPerHour!=0){
            if(in.prayerPoints<0||!Double.isFinite(p.prayerPerHour)||p.prayerPerHour<0)unknown.add("Starting prayer points / drain");
            else bounds.put("Prayer depletion / restore",60*in.prayerPoints/p.prayerPerHour);
        }
        if(Double.isNaN(p.refreshMinutes))unknown.add("Boost refresh interval");
        else if(Double.isFinite(p.refreshMinutes))bounds.put("Boost refresh",p.refreshMinutes);
        for(var line:p.ledger.readyLines()){
            long n=in.ready.getOrDefault(line.key,-1L);
            if(n<0||!Double.isFinite(line.rate))unknown.add(line.label);
            else if(line.rate>0)bounds.put(line.label,60*n/line.rate);
        }
        if(in.otherConfirmed)bounds.put("Entered health / durability / other limit",in.otherMinutes);
        else unknown.add("Health / durability / other interruptions not confirmed");
        if(p.ledger.incomplete())unknown.add("Unmodeled resource consumption");
        if(p.healthOrDurabilityUnknown&&!in.otherConfirmed)unknown.add("Kit-specific health or degradation");
        double min=bounds.values().stream().mapToDouble(Double::doubleValue).min().orElse(0);
        var limiting=new ArrayList<String>();bounds.forEach((k,v)->{if(Math.abs(v-min)<1e-8)limiting.add(k);});
        return new Result(p,min,limiting,unknown);
    }
    static Optional<Result> longest(List<Result> results){
        return results.stream().filter(r->r.qualifies(0)).max(Comparator.comparingDouble((Result r)->r.minutes).thenComparingDouble(r->r.profile.xp));
    }
    static Optional<Result> fastestMeeting(List<Result> results,double target){
        return results.stream().filter(r->r.qualifies(target)).max(Comparator.comparingDouble((Result r)->r.profile.xp).thenComparingDouble(r->r.minutes));
    }
    static List<Profile> melee(CrabOptimizer.Result selected,GearCatalog.Levels lv,TrainingMath.Skill skill,
                               CrabOptimizer.Boost boost,boolean divine,double doses,int blessing){
        return melee(selected,lv,skill,boost,divine,doses,blessing,false);
    }
    static List<Profile> melee(CrabOptimizer.Result selected,GearCatalog.Levels lv,TrainingMath.Skill skill,
                               CrabOptimizer.Boost boost,boolean divine,double doses,int blessing,boolean fullUptime){
        var out=new ArrayList<Profile>();
        var options=new LinkedHashSet<CrabOptimizer.Boost>();
        options.add(boost);options.add(boost.withPotion(false));options.add(CrabOptimizer.Boost.NONE.withPotion(boost.potion));options.add(CrabOptimizer.Boost.NONE);
        for(var b:options){
            var p=fullUptime&&b==boost?selected:CrabOptimizer.score(selected.gear,selected.style,lv,skill,1,b);
            var ledger=TrainingResources.melee(p,1,b.potion,divine,doses);
            int bonus=p.gear.stream().mapToInt(g->g.prayer).sum()+blessing;
            double refresh=b.potion?(divine?5:Double.NaN):Double.POSITIVE_INFINITY;
            boolean health=p.gear.stream().anyMatch(g->GearCatalog.barrows(g.entry)||g.entry.moon||GearCatalog.soulreaper(g.entry));
            out.add(new Profile(b.label,p.xp,PrayerSustain.pointsPerHour(PrayerSustain.meleeDrain(b),bonus),refresh,ledger,false,health));
        }
        return List.copyOf(out);
    }
    static List<Profile> style(OtherStyleOptimizer.Plan selected,GearCatalog.Levels lv,boolean range,boolean potion,
                               PrayerBonuses prayers,int blessing,Map<Integer,Long> prices){
        return style(selected,lv,range,potion,prayers,blessing,prices,OtherStyleOptimizer.RangedStance.AUTO);
    }
    static List<Profile> style(OtherStyleOptimizer.Plan selected,GearCatalog.Levels lv,boolean range,boolean potion,
                               PrayerBonuses prayers,int blessing,Map<Integer,Long> prices,OtherStyleOptimizer.RangedStance stance){
        return style(selected,lv,range,potion,prayers,blessing,prices,stance,false);
    }
    static List<Profile> style(OtherStyleOptimizer.Plan selected,GearCatalog.Levels lv,boolean range,boolean potion,
                               PrayerBonuses prayers,int blessing,Map<Integer,Long> prices,OtherStyleOptimizer.RangedStance stance,boolean fullUptime){
        var out=new ArrayList<Profile>();
        boolean atlatl=selected.kit.get(com.bestdps.data.GearSlot.WEAPON).atlatl()&&lv.extra.getOrDefault("ctl_atlatl_boost",0)>0;
        boolean anyPotion=potion||atlatl;
        boolean prayer=PrayerSupply.styleDrain(range,prayers)>0;
        for(boolean usePotion:anyPotion?new boolean[]{true,false}:new boolean[]{false})
            for(boolean usePrayer:prayer?new boolean[]{true,false}:new boolean[]{false}){
                var scenario=OtherStyleOptimizer.atlatlBoost(lv,usePotion&&atlatl);
                var pr=usePrayer?prayers:PrayerBonuses.NONE;
                var p=fullUptime&&usePotion==anyPotion&&pr==prayers?selected:OtherStyleOptimizer.score(selected.kit,range,scenario,usePotion&&potion,pr,1,selected.spell,0,prices,false,stance);
                if(p==null)continue;
                double refresh=usePotion?5:Double.POSITIVE_INFINITY;
                if(p.spell!=null&&p.spell.charge(scenario,p.kit))refresh=Math.min(refresh,7);
                boolean manual=p.spell!=null&&p.spell.manualCast(p.kit.get(com.bestdps.data.GearSlot.WEAPON));
                int bonus=p.kit.values().stream().mapToInt(i->i.gear.getBonuses().getPrayer()).sum()+blessing;
                out.add(new Profile((usePotion?"Potion":"No potion")+" / "+(usePrayer?"Prayer":"No prayer"),p.xp,
                    PrayerSustain.pointsPerHour(PrayerSupply.styleDrain(range,pr),bonus),refresh,
                    TrainingResources.style(p,range,scenario,usePotion&&potion,1,prices),manual,true));
            }
        return List.copyOf(out);
    }
}
