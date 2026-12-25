package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.DpsCalculator;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.calc.RollMath;
import com.bestdps.data.GearSlot;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;

/**
 * Gemstone Crab only. An ordinary elemental hit with min 0 has maximum
 * expectation at accuracy 1. Use the same tier, integer rounding and casting
 * XP as the reference. Never bound manual supplies or unsupported procs.
 */
final class SpellCeiling {
    private final Spell spell;
    private final int base,bonus,ticks,tome,effective;
    private static final long DEFENCE=DpsCalculator.DEFENCE_ROLL;
    private final String amulet;
    private final boolean bolt,smoke,defensive;
    private final double uptime;

    private static final Set<Integer> STAFF=Set.of(1379,1381,1383,1385,1387,1389,1391,1393,1395,1397,1399,
        1401,1403,1405,1407,3053,3054,6562,6563,6603,11787,11789,12795,12796,20730,20733,20736,20739,21198,21200,
        // Ordinary direct-hit standard casting on the crab, even where
        // the weapon has a special attack or another target/spell effect.
        4675,6908,6910,6912,6914,9084,10440,10442,10444,12199,12263,12275,
        11791,11998,12000,12422,12902,21006,22296,22368,23342,23363,24144,
        24422,24423,24424,24425,30634,27624,28260,28262,28264,28266,28988,29594,30070);
    // Explicit reviewed direct-hit autocast contexts. Secondary effects
    // (freeze, poison, healing, debuffs, grasp) do not enter this economic
    // XP model. Keep spellbooks separate for Virtus and staff modifiers.
    private static final Set<Integer> ANCIENT=Set.of(4675,6914,21006,24422,24424,24425,27624,28988,30070);
    private static final Set<Integer> ARCEUUS=Set.of(9013,21276,28988,11791,12902,29594,6914,21006,24422,24424,24425);
    static boolean ordinary(Item w,Spell spell,GearCatalog.Levels lv){
        if(spell==null||spell.manualSupply()||!w.eligible(lv,false)||!spell.unlocked(lv))return false;
        int id=w.gear.getId();
        if(spell.ancient())return ANCIENT.contains(id)&&spell.allowed(w,lv,Map.of());
        if(spell.arceuus())return ARCEUUS.contains(id)&&spell.allowed(w,lv,Map.of());
        return STAFF.contains(id)&&!spell.stats.getElement().isEmpty();
    }

    static SpellCeiling create(Item weapon, Spell spell, GearCatalog.Levels lv,
                               boolean potion, PrayerBonuses prayers, double uptime){
        String name=weapon.gear.getNormalizedName();
        if(spell.manualSupply()||(spell.stats.getElement().isEmpty()&&!spell.ancient()&&!spell.arceuus())||uptime<=0||
            (name.contains("twinflame")&&weapon.gear.getId()!=30634)||name.contains("sanguinesti")||name.contains("dawnbringer"))return null;
        return new SpellCeiling(name,spell,lv,potion,prayers,uptime);
    }

    private SpellCeiling(String name,Spell spell,GearCatalog.Levels lv,boolean potion,PrayerBonuses prayers,double uptime){
        this.spell=spell;
        this.uptime=uptime;
        defensive=defenceTraining(lv);
        var stats=effectiveSpell(spell,lv);
        effective=RollMath.prayerLevel(lv.magic+(potion?4:0),prayers.getMagicAccuracy())+9;
        base=DpsCalculator.elementalMaxHit(stats,lv.magic+(potion?4:0))+stats.getElementalUnlockBonus();
        smoke=!stats.getElement().isEmpty()&&(name.contains("smoke battlestaff")||name.contains("mystic smoke staff")||name.contains("twinflame staff"));
        bonus=(int)Math.round(prayers.getMagicDamagePercent()*10)+(smoke?100:0);
        // Twinflame's secondary hit is intentionally absent from XP_ENGINE.
        ticks=name.contains("twinflame staff")?6:!stats.getElement().isEmpty()&&name.contains("harmonised nightmare staff")?4:5;
        amulet="amulet of "+stats.getElement();
        bolt=stats.getName().endsWith("Bolt");
        switch(stats.getElement()){
            case "fire":tome=554;break;
            case "water":tome=555;break;
            case "earth":tome=557;break;
            case "":case "air":tome=-1;break;
            default:throw new IllegalArgumentException("Unknown element");
        }
    }
    // Scratch belongs to a single worker. No gear references escape the inner loop.
    static final class Roll {
        int hit,ticks;
        double accuracy,expected,xp;
    }
    double upper(State state){return evaluate(state,null);}
    private static int id(State s,GearSlot slot){
        var item=s.kit.get(slot);
        if(item==null)return 0;
        int id=item.gear.getId();switch(id){case 26463:return 8839;case 26465:return 8840;case 26467:return 8842;case 26469:return 13072;case 26471:return 13073;case 26473:return 11663;case 30437:return 26241;case 30439:return 26243;case 30441:return 26245;default:return id;}
    }
    // A finite result with scratch is the ordinary direct-hit XP. Full scoring
    // remains authoritative for winners, ties, repairs and special effects.
    double evaluate(State state,Roll scratch){
        var kit=state.kit;
        var neck=kit.get(GearSlot.NECK);
        var hands=kit.get(GearSlot.HANDS);
        if(neck!=null&&damned(kit)&&barrowsSet(kit,"ahrim's"))return Double.POSITIVE_INFINITY;
        int hit=base;
        if(bolt&&hands!=null&&hands.gear.getId()==777)hit+=3;
        if(neck!=null&&!spell.stats.getElement().isEmpty()&&(neck.gear.getNormalizedName().equals(amulet)||neck.gear.getId()==34428))hit+=2;
        boolean gloves=id(state,GearSlot.HANDS)==8842;
        boolean mageVoid=gloves&&id(state,GearSlot.HEAD)==11663&&
            (id(state,GearSlot.BODY)==8839||id(state,GearSlot.BODY)==13072)&&
            (id(state,GearSlot.LEGS)==8840||id(state,GearSlot.LEGS)==13073);
        boolean elite=mageVoid&&id(state,GearSlot.BODY)==13072&&id(state,GearSlot.LEGS)==13073;
        int damage=state.damage+bonus+(elite?50:0);
        if(spell.ancient()){
            if(id(state,GearSlot.HEAD)==26241)damage+=30;
            if(id(state,GearSlot.BODY)==26243)damage+=30;
            if(id(state,GearSlot.LEGS)==26245)damage+=30;
        }
        hit+=Math.floorDiv(hit*damage,1000);
        if(tomeRune(kit.get(GearSlot.SHIELD))==tome)hit=hit*11/10;
        if(scratch==null)return targetRate(RollMath.expectedHit(1,0,hit,1)/(ticks*.6));
        long attack=RollMath.attackRoll(mageVoid?effective*29/20:effective,state.accuracy);
        if(smoke)attack=Math.floorDiv(attack*11,10);
        if(tome==555&&tomeRune(kit.get(GearSlot.SHIELD))==555)attack=Math.floorDiv(attack*11,10);
        boolean confliction=id(state,GearSlot.HANDS)==31106&&!kit.get(GearSlot.WEAPON).gear.isTwoHanded();
        double accuracy=chance(attack,DEFENCE,confliction);
        if(id(state,GearSlot.RING)==22975)accuracy=accuracy*.75+chance(attack,DEFENCE*9/10,confliction)*.25;
        scratch.hit=hit;scratch.ticks=ticks;scratch.accuracy=accuracy;
        scratch.expected=RollMath.expectedHit(accuracy,0,hit,1);
        scratch.xp=targetRate(scratch.expected/(ticks*.6));
        return scratch.xp;
    }
    private double targetRate(double dps){
        return defensive?defenceRate(false,dps,uptime):rate(false,dps,ticks,spell.baseXp,uptime);
    }
    private static double chance(long attack,long defence,boolean confliction){
        return confliction?DpsCalculator.conflictionAccuracy(attack,defence):RollMath.normalAccuracy(attack,defence);
    }
}
