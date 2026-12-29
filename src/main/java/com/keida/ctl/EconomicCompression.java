package com.keida.ctl;

import com.keida.ctl.OtherStyleOptimizer.Item;
import com.keida.ctl.GearCatalog.Slot;
import java.util.*;
import com.bestdps.data.Tables;
import java.util.function.*;
import java.util.regex.Pattern;

/** Treats plain armour with the same stats as one item. Charged pieces and anything with an effect stay apart. */
final class EconomicCompression {
    private static final Pattern PLAIN=Pattern.compile(
        "(?:(?:bronze|iron|steel|black|mithril|adamant|rune) (?:full helm|med helm|platebody|platelegs|plateskirt|chainbody)|(?:green|blue|red|black) d'hide (?:body|chaps|vambraces))(?: \\([gt]\\))?");
    // Accessories that are nothing but stats: no sets, charges, prayer or recovery effects.
    private static final Set<String> SIMPLE=Tables.names("plain-accessories");
    // Ranged and Magic armour that is nothing but stats, by exact ID.
    private static final Set<Integer> STYLE_ARMOUR=Tables.ids("plain-style-armour");
    private EconomicCompression(){}
    static boolean ordinary(String name){return family(name)!=null||SIMPLE.contains(name.toLowerCase(Locale.ROOT));}
    static int[] styleStats(Item i){
        if(i==null||(!ordinary(i.gear.getName())&&!STYLE_ARMOUR.contains(i.id))||i.slot==com.bestdps.data.GearSlot.WEAPON||
            i.slot==com.bestdps.data.GearSlot.AMMO||
            (i.slot==com.bestdps.data.GearSlot.CAPE||i.slot==com.bestdps.data.GearSlot.SHIELD)&&!STYLE_ARMOUR.contains(i.id)||
            PrayerSupply.equippedBoost(i.id))return null;
        var o=i.gear.getOffensive();var b=i.gear.getBonuses();
        return new int[]{o.getRanged(),o.getMagic(),b.getRangedStrength(),b.getMagicDamage(),b.getStrength(),b.getPrayer()};
    }
    /** The stats this weapon uses. Ranged keeps melee strength for the atlatl and hunter's spear. */
    static int[] styleStats(Item i,boolean range){
        int[] all=styleStats(i);
        if(all==null)return null;
        return range?new int[]{all[0],all[2],all[4],all[5]}:
            new int[]{all[1],all[3],all[5]};
    }
    static int[] styleStats(Item i,boolean range,Item weapon){
        var all=styleStats(i,range);
        if(all==null||!range)return all;
        String name=weapon.plainName;
        return weapon.atlatl()||name.contains("hunter's spear")?all:new int[]{all[0],all[1],all[3]};
    }
    static int[] meleeStats(BudgetOptimizer.Choice c){
        if(c==null||c.assembly)return null;
        var g=c.gear;var e=g.entry;
        if(!ordinary(e.name)||e.slot==Slot.WEAPON||e.slot==Slot.CAPE||
            e.slot==Slot.SHIELD||e.moon||e.mechanic!=GearCatalog.Mechanic.NORMAL)return null;
        return new int[]{g.stab,g.slash,g.crush,g.str,g.defence,g.prayer};
    }
    /** When running cost depends on damage, offence has to be equal, not just better. */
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
