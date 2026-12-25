package com.keida.ctl;

import java.util.*;
import com.bestdps.data.Tables;
import java.util.function.*;
import java.util.regex.Pattern;

/** Narrow, explicit ordinary armour equivalence for economic search only.
 * Not a general name/stats alias rule. Only explicitly reviewed owned
 * special variants may share a key; charged pieces and unknown effects do not. Actual
 * eligible ID and acquisition price are preserved on the retained witness.
 */
final class EconomicCompression {
    private static final Pattern PLAIN=Pattern.compile(
        "(?:(?:bronze|iron|steel|black|mithril|adamant|rune) (?:full helm|med helm|platebody|platelegs|plateskirt|chainbody)|(?:green|blue|red|black) d'hide (?:body|chaps|vambraces))(?: \\([gt]\\))?");
    // Explicit ordinary stat-only accessories in the current crab model.
    // Excludes sets, charge/degrade effects, prayer restoration boosters,
    // recovery capes, salve/berserker necklaces, special rings and shields.
    private static final Set<String> SIMPLE=Tables.names("plain-accessories");
    // Reviewed R/M stat-only armour rows; exact IDs avoid accidental
    // inclusion of similarly named charged or set-effect equipment.
    private static final Set<Integer> STYLE_ARMOUR=Tables.ids("plain-style-armour");
    private EconomicCompression(){}
    static boolean ordinary(String name){return family(name)!=null||SIMPLE.contains(name.toLowerCase(Locale.ROOT));}
    static int[] styleStats(OtherStyleOptimizer.Item i){
        if(i==null||(!ordinary(i.gear.getName())&&!STYLE_ARMOUR.contains(i.gear.getId()))||i.gear.getSlot()==com.bestdps.data.GearSlot.WEAPON||
            i.gear.getSlot()==com.bestdps.data.GearSlot.AMMO||
            (i.gear.getSlot()==com.bestdps.data.GearSlot.CAPE||i.gear.getSlot()==com.bestdps.data.GearSlot.SHIELD)&&!STYLE_ARMOUR.contains(i.gear.getId())||
            PrayerSupply.equippedBoost(i.gear.getId()))return null;
        var o=i.gear.getOffensive();var b=i.gear.getBonuses();
        return new int[]{o.getRanged(),o.getMagic(),b.getRangedStrength(),b.getMagicDamage(),b.getStrength(),b.getPrayer()};
    }
    /** Only the selected attack model consumes these ordinary stats.
     * Ranged retains melee strength for atlatl/hunter weapons; prayer is
     * always retained. No special-effect rows enter this projection. */
    static int[] styleStats(OtherStyleOptimizer.Item i,boolean range){
        int[] all=styleStats(i);
        if(all==null)return null;
        return range?new int[]{all[0],all[2],all[4],all[5]}:
            new int[]{all[1],all[3],all[5]};
    }
    static int[] styleStats(OtherStyleOptimizer.Item i,boolean range,OtherStyleOptimizer.Item weapon){
        var all=styleStats(i,range);
        if(all==null||!range)return all;
        String name=weapon.gear.getNormalizedName();
        return weapon.atlatl()||name.contains("hunter's spear")?all:new int[]{all[0],all[1],all[3]};
    }
    static int[] meleeStats(BudgetOptimizer.Choice c){
        if(c==null||c.assembly)return null;
        var g=c.gear;var e=g.entry;
        if(!ordinary(e.name)||e.slot==GearCatalog.Slot.WEAPON||e.slot==GearCatalog.Slot.CAPE||
            e.slot==GearCatalog.Slot.SHIELD||e.moon||e.mechanic!=GearCatalog.Mechanic.NORMAL)return null;
        return new int[]{g.stab,g.slash,g.crush,g.str,g.defence,g.prayer};
    }
    /** Damage-dependent hourly costs are not monotone in accuracy.
     * Preserve all four offensive axes exactly, while still compressing
     * defence, prayer and capital. Also safe across low-max-hit thresholds. */
    static int[] chargeSensitiveMelee(int[] stats){
        if(stats==null)return null;
        var v=Arrays.copyOf(stats,stats.length+4);
        for(int i=0;i<4;i++)v[stats.length+i]=-stats[i];
        return v;
    }
    static boolean covers(int[] better,int[] worse){
        if(better==null||worse==null||better.length!=worse.length)return false;
        for(int i=0;i<better.length;i++)if(better[i]<worse[i])return false;
        return true;
    }
    static <T> List<T> ordinaryFront(List<T> values,Function<T,int[]> stats,Function<T,Object> partition,ToLongFunction<T> cost,ToIntFunction<T> id){
        var kept=new ArrayList<T>();
        for(T x:values){
            var xs=stats.apply(x);
            boolean dominated=false;
            if(xs!=null)for(T y:values){
                if(x==y||!Objects.equals(partition.apply(x),partition.apply(y)))continue;
                long xc=cost.applyAsLong(x),yc=cost.applyAsLong(y);
                var ys=stats.apply(y);
                if(yc<=xc&&covers(ys,xs)&&(yc<xc||!covers(xs,ys)||id.applyAsInt(y)<id.applyAsInt(x))){
                    dominated=true;break;
                }
            }
            if(!dominated)kept.add(x);
        }
        return List.copyOf(kept);
    }
    static boolean freeNonnegative(int[] stats,long cost){return cost==0&&stats!=null&&covers(stats,new int[stats.length]);}

    static String family(String name){
        String n=name.toLowerCase(Locale.ROOT);
        return PLAIN.matcher(n).matches()?n.replaceFirst(" \\([gt]\\)$",""):null;
    }
}
