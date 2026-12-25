package com.keida.ctl;

import java.util.*;
import java.util.function.*;

/** Shared completed-kit Pareto frontier. No partial-state XP dominance.
 * Unknown modeled upkeep cannot dominate known, or vice versa. */
final class EconomicFrontier<T> {
    private static final class Point<T> {
        final T value;final double xp,upkeep,sustain;final long capital;
        Point(T v,double x,long c,double u,double s){value=v;xp=x;capital=c;upkeep=u;sustain=s;}
    }
    // Capital bands bound all complete equipment contexts in that band.
    // Extrema are conservative even after removals: stale extrema can only
    // cause extra comparisons, never erase an actual dominating point.
    private static final class Band<T> {
        final NavigableMap<Long,List<Point<T>>> buckets=new TreeMap<>();
        double maxXp=Double.NEGATIVE_INFINITY,maxSustain=Double.NEGATIVE_INFINITY,minUpkeep=Double.POSITIVE_INFINITY;
        double minXp=Double.POSITIVE_INFINITY,minSustain=Double.POSITIVE_INFINITY,maxUpkeep=Double.NEGATIVE_INFINITY;
        void add(Point<T> p){
            buckets.computeIfAbsent(p.capital,k->new ArrayList<>()).add(p);
            if(!Double.isNaN(p.xp)&&!Double.isNaN(p.sustain)){
                maxXp=Math.max(maxXp,p.xp);minXp=Math.min(minXp,p.xp);
                maxSustain=Math.max(maxSustain,p.sustain);minSustain=Math.min(minSustain,p.sustain);
                if(Double.isFinite(p.upkeep)){minUpkeep=Math.min(minUpkeep,p.upkeep);maxUpkeep=Math.max(maxUpkeep,p.upkeep);}
            }
        }
        boolean couldCover(double x,double u,double s){
            return maxXp>=x&&maxSustain>=s&&(Double.isNaN(u)||minUpkeep<=u);
        }
        boolean couldRemove(double x,double u,double s){
            return minXp<=x&&minSustain<=s&&(Double.isNaN(u)||maxUpkeep>=u);
        }
    }
    // Sixteen subdivisions per power of two. No price-scale assumption,
    // no overflow for Long.MAX_VALUE and no rounding of actual capital.
    private static long band(long c){
        if(c<=0)return c;
        long step=Math.max(1,Long.highestOneBit(c)>>>4);
        return c&-step;
    }
    private final Set<Point<T>> kept=new LinkedHashSet<>();
    private final NavigableMap<Long,Band<T>> known=new TreeMap<>(),unknown=new TreeMap<>(),other=new TreeMap<>();
    private final ToDoubleFunction<T> xp,upkeep,sustain;
    private final ToLongFunction<T> capital;
    EconomicFrontier(ToDoubleFunction<T> xp,ToLongFunction<T> capital,ToDoubleFunction<T> upkeep,ToDoubleFunction<T> sustain){
        this.xp=xp;this.capital=capital;this.upkeep=upkeep;this.sustain=sustain;
    }
    private NavigableMap<Long,Band<T>> index(double u){
        return Double.isFinite(u)?known:Double.isNaN(u)?unknown:other;
    }
    boolean covered(double x,long c,double u,double s){
        if(Double.isNaN(x)||Double.isNaN(s)||!Double.isFinite(u)&&!Double.isNaN(u))return false;
        for(var block:index(u).headMap(band(c),true).values()){
            if(!block.couldCover(x,u,s))continue;
            for(var bucket:block.buckets.headMap(c,true).values())for(var p:bucket)
                if(p.xp>=x&&p.sustain>=s&&(Double.isNaN(u)||p.upkeep<=u))return true;
        }
        return false;
    }
    void add(T candidate){
        double x=xp.applyAsDouble(candidate),u=upkeep.applyAsDouble(candidate),s=sustain.applyAsDouble(candidate);
        long c=capital.applyAsLong(candidate);
        if(covered(x,c,u,s))return;
        var idx=index(u);
        if(!Double.isNaN(x)&&!Double.isNaN(s)&&(Double.isFinite(u)||Double.isNaN(u))){
            var bands=idx.tailMap(band(c),true).entrySet().iterator();
            while(bands.hasNext()){
                var block=bands.next().getValue();
                if(!block.couldRemove(x,u,s))continue;
                var buckets=block.buckets.tailMap(c,true).entrySet().iterator();
                while(buckets.hasNext()){
                    var bucket=buckets.next().getValue();
                    var it=bucket.iterator();
                    while(it.hasNext()){
                        var p=it.next();
                        if(x>=p.xp&&s>=p.sustain&&(Double.isNaN(u)||u<=p.upkeep)){
                            it.remove();kept.remove(p);
                        }
                    }
                    if(bucket.isEmpty())buckets.remove();
                }
                if(block.buckets.isEmpty())bands.remove();
            }
        }
        var point=new Point<>(candidate,x,c,u,s);kept.add(point);
        idx.computeIfAbsent(band(c),k->new Band<>()).add(point);
    }
    int size(){return kept.size();}
    List<T> options(){
        var out=new ArrayList<T>(kept.size());for(var p:kept)out.add(p.value);return List.copyOf(out);
    }
    static <T> Optional<T> best(List<T> options,TrainingEconomics.Order order,ToDoubleFunction<T> xp,ToLongFunction<T> capital,ToDoubleFunction<T> upkeep){
        var known=new ArrayList<>(options);
        if(order!=TrainingEconomics.Order.XP)known.removeIf(o->!Double.isFinite(upkeep.applyAsDouble(o)));
        return TrainingEconomics.order(known,order,xp,capital,upkeep).stream().findFirst();
    }
}
