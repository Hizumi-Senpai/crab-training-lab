package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.*;
import com.bestdps.data.*;
import static com.keida.ctl.GearCatalog.*;

/** Exact XP-score frontier search over supported owned candidates for Gemstone Crab. */
final class CrabOptimizer {
    private static final MonsterStats CRAB=new MonsterStats(net.runelite.api.gameval.NpcID.GEMSTONE_CRAB,
        "Gemstone Crab","",160,50000,5,1,1,0,MonsterDefences.ZERO,List.of(),false,"",0);
    private static final DpsCalculator ENGINE=new DpsCalculator();
    static final int DEFENCE_ROLL=640; // (1 + 9) * (0 + 64)
    static final class Gear {
        final Entry entry; final int stab,slash,crush,str,defence,prayer; final GearItem engineItem;
        Gear(Entry e,int stab,int slash,int crush,int str) {this(e,stab,slash,crush,str,0,0,0,0,0);}
        Gear(Entry e,int stab,int slash,int crush,int str,int dstab,int dslash,int dcrush,int drange,int prayer) {
            entry=e;this.stab=stab;this.slash=slash;this.crush=crush;this.str=str;this.defence=dstab+dslash+dcrush+drange;this.prayer=prayer;
            engineItem=new GearItem(e.id,e.name,"",GearSlot.valueOf(e.slot.name()),"",e.ticks,e.twoHanded,true,false,0,
                new StatBlock(stab,slash,crush,0,0,0,0,0,0),new StatBlock(dstab,dslash,dcrush,0,drange,0,0,0,0),new StatBlock(0,0,0,0,0,str,0,0,prayer),GearRequirements.NONE);}
        int frontierStrength(boolean bulwarkScaled){return bulwarkScaled?12*str+defence:str;}
        int attack(Damage d) {return d==Damage.STAB?stab:d==Damage.SLASH?slash:crush;}
    }
    static final class Result {
        final List<Gear> gear; final Style style; final double dps,xp,accuracy,ticks; final int maxHit;
        Result(List<Gear> gear,Style style,double dps,double xp,double accuracy,double ticks,int maxHit) {
            this.gear=List.copyOf(gear);this.style=style;this.dps=dps;this.xp=xp;this.accuracy=accuracy;this.ticks=ticks;this.maxHit=maxHit;
        }
    }
    static double hitChance(long a,long d) {return RollMath.normalAccuracy(a,d);}
    static double fangChance(long a,long d) {return RollMath.fangAccuracy(a,d);}
    static double meanHit(int max) {return RollMath.normalExpectedHit(1,max);}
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
    static Result score(List<Gear> gear,Style style,Levels levels,TrainingMath.Skill skill,double uptime) {
        return score(gear,style,levels,skill,uptime,Boost.NONE);
    }
    static Result score(List<Gear> gear,Style style,Levels levels,TrainingMath.Skill skill,double uptime,Boost boost) {
        return scoreEffective(gear,style,levels,skill,uptime,boost.level(levels.attack),boost.level(levels.strength),boost.accuracy,boost.strength);
    }
    static Result scoreEffective(List<Gear> gear,Style style,Levels levels,TrainingMath.Skill skill,double uptime,int attackLevel,int strengthLevel,double accuracyMultiplier,double strengthMultiplier){
        Gear weapon=gear.get(0);
        if(weapon.entry.slot!=Slot.WEAPON || !weapon.entry.styles.contains(style))throw new IllegalArgumentException("invalid weapon style");
        var request=new OptimizationRequest(CRAB,CombatStyle.MELEE,
            new PlayerLevels(attackLevel,strengthLevel,levels.defence,levels.ranged,levels.magic,1,levels.hp),
            new PrayerBonuses(accuracyMultiplier,strengthMultiplier,1,1,1),null,0,CandidateMode.OWNED_ONLY,true,false,OwnedItems.EMPTY,1);
        // Sustained training scenario: Soulreaper stacks are hypothetical,
        // not inferred from live HP or combat state. No spec or HP cost modeled.
        request=request.withCombatContext(new CombatContext(dharokHp(levels),levels.hp,soulreaper(weapon.entry)?soulreaperStacks(levels):0,false,false,false));
        Map<GearSlot,GearItem> items=new EnumMap<>(GearSlot.class);
        for(var g:gear)items.put(g.engineItem.getSlot(),g.engineItem);
        int attack=style.stance==TrainingMath.Stance.ACCURATE?3:style.stance==TrainingMath.Stance.CONTROLLED?1:0;
        int strength=style.stance==TrainingMath.Stance.AGGRESSIVE?3:style.stance==TrainingMath.Stance.CONTROLLED?1:0;
        DpsResult r=ENGINE.compareMeleeStance(request,new Loadout(items),style.damage.name().toLowerCase(Locale.ROOT),attack,strength);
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

    static Optional<Result> best(Collection<Gear> owned,Levels levels,TrainingMath.Skill skill,boolean shared,double uptime) {
        return rank(owned,levels,skill,shared,uptime).stream().findFirst();
    }
    static List<Result> rank(Collection<Gear> owned,Levels levels,TrainingMath.Skill skill,boolean shared,double uptime) {
        return rank(owned,levels,skill,shared,uptime,Boost.NONE);
    }
    static List<Result> rank(Collection<Gear> owned,Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,Boost boost) {
        Map<Slot,List<Gear>> by=new EnumMap<>(Slot.class);
        // Same named variants have equal offensive stats; keep unique stat/slot variants only.
        Set<String> seen=new HashSet<>();
        for(Gear g:owned.stream().sorted(Comparator.comparingInt(g->g.entry.id)).collect(java.util.stream.Collectors.toList())) {
            Entry e=g.entry;
            if(!levels.permits(e))continue;
            String key=e.name+"|"+g.stab+"|"+g.slash+"|"+g.crush+"|"+g.str+"|"+g.defence;
            if(seen.add(key))by.computeIfAbsent(e.slot,k->new ArrayList<>()).add(g);
        }
        Map<String,Result> byWeapon=new LinkedHashMap<>();
        // For a given damage type and shield availability, accessory dominance
        // is independent of a weapon's fixed stats. Reuse these fronts once
        // per rank call instead of rebuilding them for each weapon/stance.
        Map<String,List<Frontier>> accessoryCache=new HashMap<>();
        for(Gear w:by.getOrDefault(Slot.WEAPON,List.of())) {
            Result[] best={null};
            for(Style style:w.entry.styles) {
                if(style.stance.share(skill)==0 || (!shared && style.stance==TrainingMath.Stance.CONTROLLED))continue;
                if(Thread.currentThread().isInterrupted())return List.of();
                int dharokRelevant=verac(w.entry)?2:dharok(w.entry)&&dharokHp(levels)<levels.hp?1:0;
                boolean obsidianRelevant=obsidianWeapon(w.entry);
                String key=style.damage.name()+"|"+w.entry.twoHanded+"|"+dharokRelevant+"|"+obsidianRelevant;
                var front=accessoryCache.computeIfAbsent(key,k->frontier(by,w.entry.twoHanded,style,dharokRelevant,obsidianRelevant,false));
                if(bulwark(w.entry)){
                    var both=new ArrayList<>(front);
                    both.addAll(accessoryCache.computeIfAbsent(key+"|defence",k->frontier(by,w.entry.twoHanded,style,dharokRelevant,obsidianRelevant,true)));
                    front=both;
                }
                for(Frontier state:front) {
                    if(Thread.currentThread().isInterrupted())return List.of();
                    var kit=new ArrayList<Gear>(state.kit.size()+1);kit.add(w);kit.addAll(state.kit);
                    Result next=score(kit,style,levels,skill,uptime,boost);
                    if(best[0]==null || better(next,best[0],skill))best[0]=next;
                }
            }
            if(best[0]!=null)byWeapon.merge(w.entry.name,best[0],(a,b)->better(b,a,skill)?b:a);
        }
        List<Result> ranked=new ArrayList<>(byWeapon.values());
        ranked.sort(Comparator.comparingDouble((Result r)->r.dps*r.style.stance.share(skill)).reversed());
        return List.copyOf(ranked);
    }
    private static boolean better(Result next,Result old,TrainingMath.Skill skill) {
        double a=next.dps*next.style.stance.share(skill), b=old.dps*old.style.stance.share(skill);
        return a>b+1e-9 || (Math.abs(a-b)<1e-9 && next.gear.size()>old.gear.size());
    }
    // For the supported mechanics, more attack and strength cannot reduce
    // expected damage, and only the Moon set changes the cycle time. Inquisitor crush bonus
    // is another discrete state dimension.
    // Keep separate fronts by Moon count, Inquisitor units and Obsidian count, so ordinary armour
    // cannot prune an eventual complete set. No arbitrary top-N cutoff.
    private static final class Frontier {
        final int attack,strength,moon,inq,obsidian,voidMask;
        final List<Gear> kit;
        Frontier(int a,int s,int m,int q,int o,int v,List<Gear> k){attack=a;strength=s;moon=m;inq=q;obsidian=o;voidMask=v;kit=k;}
        Frontier add(Gear g,Style style,int dharokRelevant,boolean obsidianRelevant,boolean scaled) {
            var next=new ArrayList<>(kit);next.add(g);
            return new Frontier(attack+g.attack(style.damage),strength+g.frontierStrength(scaled),moon+(g.entry.moon?1:0),inq+(style.damage==Damage.CRUSH?inquisitorUnits(g.entry):0),obsidian+obsidianPiece(g.entry),voidMask|voidPiece(g.entry)|relevantBarrowsPiece(g.entry,dharokRelevant)|(obsidianRelevant?berserkerEffect(g.entry):0),next);
        }
    }
    private static List<Frontier> prune(List<Frontier> states) {
        states.sort(Comparator.comparingInt((Frontier f)->((f.moon*6+f.inq)*4+f.obsidian)*256+f.voidMask)
            .thenComparing(Comparator.comparingInt((Frontier f)->f.attack).reversed())
            .thenComparing(Comparator.comparingInt((Frontier f)->f.strength).reversed())
            .thenComparing(Comparator.comparingInt((Frontier f)->f.kit.size()).reversed()));
        var kept=new ArrayList<Frontier>();
        int moon=-1,maxStr=Integer.MIN_VALUE;
        for(var f:states) {
            if(((f.moon*6+f.inq)*4+f.obsidian)*256+f.voidMask!=moon){moon=((f.moon*6+f.inq)*4+f.obsidian)*256+f.voidMask;maxStr=Integer.MIN_VALUE;}
            if(f.strength>maxStr){kept.add(f);maxStr=f.strength;}
        }
        return kept;
    }
    private static List<Frontier> frontier(Map<Slot,List<Gear>> by,boolean twoHanded,Style style,int dharokRelevant,boolean obsidianRelevant,boolean scaled) {
        List<Frontier> states=List.of(new Frontier(0,0,0,0,0,0,List.of()));
        for(Slot slot:Slot.values()) {
            if(Thread.currentThread().isInterrupted())return List.of();
            if(slot==Slot.WEAPON || slot==Slot.SHIELD && twoHanded)continue;
            List<Frontier> next=new ArrayList<>();
            for(var state:states) {
                next.add(state);
                for(Gear g:by.getOrDefault(slot,List.of()))next.add(state.add(g,style,dharokRelevant,obsidianRelevant,scaled));
            }
            states=prune(next);
        }
        return states;
    }
}
