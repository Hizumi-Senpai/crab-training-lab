package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.*;
import com.bestdps.data.*;
import com.keida.ctl.OtherStyleOptimizer.Item;
import static com.keida.ctl.OtherStyleOptimizer.*;

/** Pure fixed-kit selected-skill XP scoring adapter. No candidate enumeration,
 * pricing search, client access or UI. Preserve distinct XP-awarding damage
 * and base casting XP, and the same legality and resource assumptions.
 */
final class StyleScoring {
    private StyleScoring(){}
    static final MonsterStats CRAB=new MonsterStats(14779,"Gemstone Crab","",160,50000,5,1,1,0,MonsterDefences.ZERO,List.of(),false,"",0);
    static final DpsCalculator ENGINE=new DpsCalculator(), XP_ENGINE=new DpsCalculator(false);
    static final class Plan {
        final Map<GearSlot,Item> kit;final DpsResult result;final Spell spell;final double xp,upkeep;final long cost;
        Plan(Map<GearSlot,Item> kit,DpsResult r,Spell spell,double xp,double upkeep,long cost){this.kit=Map.copyOf(kit);result=r;this.spell=spell;this.xp=xp;this.upkeep=upkeep;this.cost=cost;}
        String attack(){return result.getAttackType().startsWith("defensive autocast")?result.getAttackType():spell!=null?spell.displayName():result.getAttackType();}
    }
    static double defenceRate(boolean range,double xpDps,double uptime){
        return xpDps*(range?2:1)*.875*3600*uptime;
    }
    static double rate(boolean range,double dps,int ticks,double castXp,double uptime){
        return (dps*(range?4:2)*.875+(castXp==0?0:castXp/(ticks*.6)))*3600*uptime;
    }
    static Plan score(Map<GearSlot,Item> kit,boolean range,GearCatalog.Levels lv,boolean potion,PrayerBonuses prayers,double uptime,Spell spell,long cost,Map<Integer,Long> prices){return score(kit,range,lv,potion,prayers,uptime,spell,cost,prices,false);}
    static Plan score(Map<GearSlot,Item> kit,boolean range,GearCatalog.Levels lv,boolean potion,PrayerBonuses prayers,double uptime,Spell spell,long cost,Map<Integer,Long> prices,boolean allowLevels){
        return score(kit,range,lv,potion,prayers,uptime,spell,cost,prices,allowLevels,RangedStance.AUTO);
    }
    enum RangedStance { AUTO,RAPID,ACCURATE }
    static Plan score(Map<GearSlot,Item> kit,boolean range,GearCatalog.Levels lv,boolean potion,PrayerBonuses prayers,double uptime,Spell spell,long cost,Map<Integer,Long> prices,boolean allowLevels,RangedStance stance){
        return score(kit,range,lv,potion,prayers,uptime,spell,cost,prices,allowLevels,stance,false);
    }
    static Plan scoreManual(Map<GearSlot,Item> kit,GearCatalog.Levels lv,boolean potion,PrayerBonuses prayers,double uptime,Spell spell,Map<Integer,Long> prices){
        return score(kit,false,lv,potion,prayers,uptime,spell,0,prices,false,RangedStance.AUTO,true);
    }
    private static Plan score(Map<GearSlot,Item> kit,boolean range,GearCatalog.Levels lv,boolean potion,PrayerBonuses prayers,double uptime,Spell spell,long cost,Map<Integer,Long> prices,boolean allowLevels,RangedStance stance,boolean manual){
        var w=kit.get(GearSlot.WEAPON);
        if(w==null||!w.previewEligible(lv,range,allowLevels)||(!range&&!manual&&w.powered()!=(spell==null))||w.gear.isTwoHanded()&&kit.containsKey(GearSlot.SHIELD))return null;
        if(manual&&(!ManualMagicPreview.supports(w,spell,lv)||defenceTraining(lv)))return null;
        if(!manual&&ManualMagicPreview.WEAPONS.containsKey(w.gear.getId()))return null;
        if(kit.values().stream().anyMatch(i->!i.previewEligible(lv,range,allowLevels)||!supportsWeapon(i,w,range)))return null;
        if((range||w.salamander())&&(w.selfAmmo()?kit.containsKey(GearSlot.AMMO):!compatibleAmmo(kit.get(GearSlot.AMMO),w)))return null;
        if(!range&&!manual&&spell!=null&&!spell.allowed(w,lv,kit))return null;
        Map<GearSlot,GearItem> gear=new EnumMap<>(GearSlot.class);kit.forEach((k,v)->gear.put(k,v.gear));
        int rl=lv.ranged+(potion?4+lv.ranged/10:0),ml=lv.magic+(potion?4:0);
        var req=new OptimizationRequest(CRAB,range?CombatStyle.RANGED:CombatStyle.MAGIC,new PlayerLevels(lv.attack,lv.strength+(w.atlatl()&&lv.extra.getOrDefault("ctl_atlatl_boost",0)>0?5+lv.strength*15/100:0),lv.defence,rl,ml,1,lv.hp),prayers,spell==null?null:effectiveSpell(spell,lv,kit),0,CandidateMode.OWNED_ONLY,true,false,OwnedItems.EMPTY,1);
        req=req.withCombatContext(new CombatContext(lv.extra.getOrDefault("ctl_ruby_low_hp",0)>0?Math.min(9,lv.hp):lv.hp,lv.hp,0,false,lv.extra.getOrDefault("kandarin_hard",0)>0,false,lv.extra.getOrDefault("ctl_chin_distance",1)));
        var loadout=new Loadout(gear);
        boolean defensive=defenceTraining(lv);
        if(defensive&&(w.salamander()||spell!=null&&spell.manualCast(w)))return null;
        var result=styleResult(ENGINE,req,loadout,range,defensive,stance);
        if(result.getAttackSpeed()<=0||result.getDps()<=0&&(range||spell==null||spell.baseXp<=0||result.getSpellName().isEmpty()))return null;
        double upkeep=TrainingResources.styleCost(kit,range,lv,potion,uptime,result.getAttackSpeed(),spell,prices,loadout);
        double xpDps=(range&&barrowsSet(kit,"karil's")&&damned(kit)||!range&&w.gear.getId()==30634)?styleResult(XP_ENGINE,req,loadout,range,defensive,stance).getDps():result.getDps();
        return new Plan(kit,result,spell,defensive?defenceRate(range,xpDps,uptime):rate(range,xpDps,result.getAttackSpeed(),spell==null?0:spell.baseXp,uptime),upkeep,cost);
    }
    private static DpsResult styleResult(DpsCalculator engine,OptimizationRequest req,Loadout loadout,boolean range,boolean defensive,RangedStance stance){
        if(defensive)return range?engine.compareRangedLongrange(req,loadout):engine.compareMagicDefensive(req,loadout);
        if(range&&stance!=RangedStance.AUTO)return engine.compareRangedStance(req,loadout,stance==RangedStance.RAPID);
        return engine.calculate(req,loadout);
    }
    static SpellStats effectiveSpell(Spell spell,GearCatalog.Levels lv){
        var s=spell.stats;int bonus=!s.getElement().isEmpty()&&lv.extra.getOrDefault("fragment_"+s.getElement(),0)>0?2:0;
        return bonus==0&&!spell.manualSupply()?s:new SpellStats(s.getName(),s.getMaxHit(),s.getMagicLevel(),s.getSpellbook(),s.getElement(),bonus,spell.manualSupply());
    }
    static SpellStats effectiveSpell(Spell spell,GearCatalog.Levels lv,Map<GearSlot,Item> kit){
        if(spell.charge(lv,kit))return new SpellStats(spell.stats.getName(),30,spell.stats.getMagicLevel(),"standard","");
        return effectiveSpell(spell,lv);
    }
}
