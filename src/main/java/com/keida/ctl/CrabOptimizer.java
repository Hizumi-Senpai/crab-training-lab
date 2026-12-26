package com.keida.ctl;

import com.keida.ctl.TrainingMath.Stance;
import com.keida.ctl.TrainingMath.Skill;
import java.util.*;
import com.bestdps.calc.*;
import com.bestdps.data.*;
import static com.keida.ctl.GearCatalog.*;

/** Exact XP-score frontier search over supported owned candidates for Gemstone Crab. */
final class CrabOptimizer {
    private static final DpsCalculator ENGINE=new DpsCalculator();
    static final class Gear {
        final Entry entry; final int stab,slash,crush,str,defence,prayer; final GearItem engineItem;
        Gear(Entry e,int stab,int slash,int crush,int str) {this(e,stab,slash,crush,str,0,0,0,0,0);}
        Gear(Entry e,int stab,int slash,int crush,int str,int dstab,int dslash,int dcrush,int drange,int prayer) {
            entry=e;this.stab=stab;this.slash=slash;this.crush=crush;this.str=str;this.defence=dstab+dslash+dcrush+drange;this.prayer=prayer;
            engineItem=new GearItem(e.id,e.name,"",GearSlot.valueOf(e.slot.name()),"",e.ticks,e.twoHanded,
                new StatBlock(stab,slash,crush,0,0,0,0,0,0),new StatBlock(dstab,dslash,dcrush,0,drange,0,0,0,0),new StatBlock(0,0,0,0,0,str,0,0,prayer));}
        int frontierStrength(boolean bulwarkScaled){return bulwarkScaled?12*str+defence:str;}
        int attack(Damage d) {return d==Damage.STAB?stab:d==Damage.SLASH?slash:crush;}
    }
    static final class Result {
        final List<Gear> gear; final Style style; final double dps,xp,accuracy,ticks; final int maxHit;
        Result(List<Gear> gear,Style style,double dps,double xp,double accuracy,double ticks,int maxHit) {
            this.gear=List.copyOf(gear);this.style=style;this.dps=dps;this.xp=xp;this.accuracy=accuracy;this.ticks=ticks;this.maxHit=maxHit;
        }
    }
    enum Boost {
        NONE("No boosts",false,1,1), SUPER("Super combat (peak)",true,1,1),
        BURST("Burst of Strength",false,1,1.05), SUPER_BURST("Super + Burst of Strength",true,1,1.05),
        BASIC("5% melee prayers",false,1.05,1.05), SUPER_BASIC("Super + 5% prayers",true,1.05,1.05),
        MIXED_LOW("Clarity + Superhuman Strength",false,1.05,1.10), SUPER_MIXED_LOW("Super + Clarity/Superhuman",true,1.05,1.10),
        MID("10% melee prayers",false,1.10,1.10), SUPER_MID("Super + 10% prayers",true,1.10,1.10),
        MIXED_HIGH("Improved Reflexes + Ultimate Strength",false,1.10,1.15), SUPER_MIXED_HIGH("Super + Improved/Ultimate",true,1.10,1.15),
        PRAYERS("15% melee prayers",false,1.15,1.15), SUPER_PRAYERS("Super + 15% prayers",true,1.15,1.15),
        CHIVALRY("Chivalry",false,1.15,1.18), SUPER_CHIVALRY("Super + Chivalry",true,1.15,1.18),
        PIETY("Piety",false,1.20,1.23), SUPER_PIETY("Super + Piety (peak)",true,1.20,1.23),
        ZEAL("Zeal",false,1.25,1.28), SUPER_ZEAL("Super + Zeal (peak)",true,1.25,1.28);
        final String label; final boolean potion; final double accuracy,strength;
        Boost(String label,boolean potion,double a,double s){this.label=label;this.potion=potion;accuracy=a;strength=s;}
        int level(int base){return potion?base+5+base*15/100:base;}
        boolean prayer(){return accuracy>1||strength>1;}
        Boost withPotion(boolean use){return values()[(ordinal()/2)*2+(use?1:0)];}
        public String toString(){return label;}
    }
    static Result score(List<Gear> gear,Style style,Levels levels,Skill skill,double uptime,Boost boost) {
        return scoreEffective(gear,style,levels,skill,uptime,boost.level(levels.attack),boost.level(levels.strength),boost.accuracy,boost.strength);
    }
    static Result scoreEffective(List<Gear> gear,Style style,Levels levels,Skill skill,double uptime,int attackLevel,int strengthLevel,double accuracyMultiplier,double strengthMultiplier){
        Gear weapon=gear.get(0);
        if(weapon.entry.slot!=Slot.WEAPON || !weapon.entry.styles.contains(style))throw new IllegalArgumentException("invalid weapon style");
        // Sustained training scenario: Soulreaper stacks are hypothetical,
        // not inferred from live HP or combat state. No spec or HP cost modeled.
        var request=new AttackRequest(new PlayerLevels(attackLevel,strengthLevel,levels.ranged,levels.magic),new PrayerBonuses(accuracyMultiplier,strengthMultiplier,1,1,1,0),null,
            new CombatContext(dharokHp(levels),levels.hp,soulreaper(weapon.entry)?soulreaperStacks(levels):0,false,1));
        Map<GearSlot,GearItem> items=new EnumMap<>(GearSlot.class);
        for(var g:gear)items.put(g.engineItem.getSlot(),g.engineItem);
        int attack=style.stance==Stance.ACCURATE?3:style.stance==Stance.CONTROLLED?1:0;
        int strength=style.stance==Stance.AGGRESSIVE?3:style.stance==Stance.CONTROLLED?1:0;
        DpsResult r=ENGINE.melee(request,new Loadout(items),style.damage.name().toLowerCase(Locale.ROOT),attack,strength);
        // Gemstone Crab has equal melee defences and size 5. Charged Thrust
        // gets two damage rolls and +40% max hit; Smash is one roll at 3 ticks.
        // Reference calculator applies size bonus before rolls; live rounding needs confirmation.
        if(obligator(weapon.entry)){
            boolean smash=style.name.equals("Smash"),chargedThrust=chargedObligator(weapon.entry)&&!smash;
            int max=chargedThrust?r.getMaxHit()*14/10:r.getMaxHit();
            double cycle=smash?3:5;
            double expected=chargedThrust?bestOfTwo(max)*r.getAccuracy():r.getExpectedHit();
            double dps=expected/(cycle*.6);
            return new Result(gear,style,dps,TrainingMath.xpPerHour(skill,style.stance,dps,.875,uptime),r.getAccuracy(),cycle,max);
        }
        double ticks=r.getDps()>0?r.getExpectedHit()/r.getDps()/.6:weapon.entry.ticks;
        return new Result(gear,style,r.getDps(),TrainingMath.xpPerHour(skill,style.stance,r.getDps(),.875,uptime),r.getAccuracy(),ticks,r.getMaxHit());
    }

    /** Gemstone Crab, zero flat armour, independent Scythe splats.
     * The existing damage model floors successful nonzero-cap rolls at one.
     * Displayed max = m + floor(m/2) + floor(m/4), so thresholds
     * 1, 3 and 7 identify the number of positive-cap splats. */
    static double scytheChargeProbability(double accuracy,int totalMax){
        int hits=totalMax>=7?3:totalMax>=3?2:totalMax>=1?1:0;
        return hits==0?0:accuracy>=1?1:-Math.expm1(hits*Math.log1p(-Math.max(0,accuracy)));
    }

    static double bestOfTwo(int max){
        if(max<=0)return 0;
        // P(max of two uniform integer rolls = k) = (2k+1)/(max+1)^2.
        double sum=0;for(int k=0;k<=max;k++)sum+=Math.max(1,k)*(2.0*k+1);
        return sum/((max+1.0)*(max+1.0));
    }

    /** Best owned kit for each weapon, fastest first. */
    static List<Result> rank(List<Gear> owned,Levels levels,Skill skill,boolean shared,double uptime,Boost boost) {
        return rank(ownedQuery(owned,levels,skill,shared,boost).calculate(0),levels,skill,uptime,boost);
    }
    /** Searched at full uptime, so that an uptime of zero still has an order. */
    static MeleeQuery ownedQuery(List<Gear> owned,Levels levels,Skill skill,boolean shared,Boost boost){
        return new MeleeQuery(owned,Set.of(),List.of(),levels,skill,shared,1,boost,false);
    }
    static List<Result> rank(BudgetOptimizer.SearchResult found,Levels levels,Skill skill,double uptime,Boost boost) {
        var out=new ArrayList<Result>();
        for(var plan:found.weapons)out.add(score(plan.result.gear,plan.result.style,levels,skill,uptime,boost));
        return out;
    }
}
