package com.keida.ctl;

import java.util.*;
import java.util.function.*;
import com.bestdps.data.GearSlot;
import static com.keida.ctl.OtherStyleOptimizer.*;

/**
 * Drops plain accessories that another one beats in every way. Never touches sets, charges or recovery items. AFK also
 * compares defence.
 */
final class ReadyCandidateFront {
    private ReadyCandidateFront(){}
    static int[] style(Item i,Item w,boolean range,boolean afk){
        if(i.slot==GearSlot.CAPE||i.slot==GearSlot.SHIELD||
            PrayerSupply.equippedBoost(i.id))return null;
        var v=EconomicCompression.styleStats(i,range,w);
        if(v==null||!afk)return v;
        var d=i.gear.getDefensive();
        var all=Arrays.copyOf(v,v.length+5);
        all[v.length]=d.getStab();all[v.length+1]=d.getSlash();all[v.length+2]=d.getCrush();
        all[v.length+3]=d.getMagic();all[v.length+4]=d.getRanged();
        return all;
    }
    static int[] melee(CrabOptimizer.Gear g){
        if(PrayerSupply.equippedBoost(g.entry.id)||GearCatalog.barrows(g.entry)||GearCatalog.voidPiece(g.entry)!=0)return null;
        return EconomicCompression.meleeStats(new BudgetOptimizer.Choice(g,0));
    }
    static int[] unlocked(int[] stats,int first){
        if(stats==null)return null;
        var v=Arrays.copyOf(stats,stats.length+1);v[stats.length]=-first;return v;
    }
    static int first(GearCatalog.Levels base,TrainingMath.Skill skill,int target,Predicate<GearCatalog.Levels> legal){
        for(int l=LevelProjection.level(base,skill);l<target;l++)
            if(legal.test(LevelProjection.at(base,skill,l)))return l;
        return target;
    }
    /** An empty slot is only dropped for a free item that can be worn from the start and has no negative stats. */
    static <T> List<T> choices(List<T> rows,Function<T,int[]> stats,ToIntFunction<T> first,
                              int start,ToLongFunction<T> cost,ToIntFunction<T> id,boolean compress){
        var out=new ArrayList<T>();
        if(!compress){out.add(null);out.addAll(rows);return out;}
        var vectors=new HashMap<T,int[]>();var availability=new HashMap<T,Integer>();var prices=new HashMap<T,Long>();
        for(var row:rows){
            vectors.put(row,stats.apply(row));availability.put(row,first.applyAsInt(row));prices.put(row,cost.applyAsLong(row));
        }
        var projected=new HashMap<T,int[]>();
        for(var row:rows)projected.put(row,unlocked(vectors.get(row),availability.get(row)));
        var kept=EconomicCompression.ordinaryFront(rows,projected::get,i->Boolean.TRUE,prices::get,id);
        if(kept.stream().noneMatch(i->availability.get(i)<=start&&EconomicCompression.freeNonnegative(vectors.get(i),prices.get(i))))out.add(null);
        out.addAll(kept);return out;
    }
}
