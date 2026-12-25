package com.keida.ctl;

import java.util.*;
import java.util.function.ToDoubleFunction;
import java.util.function.ToLongFunction;

/** Fixed-rate economics for already evaluated alternatives, NOT a global
 * economics optimizer. Keep unknown prices out of monetary dominance.
 * Acquisition is capital; consumption is irreversible, resale not assumed.
 */
final class TrainingEconomics {
    enum Order {
        XP("XP / hr"), UPKEEP("Modeled GP / hr"), GP_PER_XP("Modeled GP / 1m XP");
        final String label; Order(String label){this.label=label;}
        @Override public String toString(){return label;}
    }
    private TrainingEconomics(){}
    static double costPerMillion(double xp,double upkeep){
        return Double.isFinite(xp)&&xp>0&&Double.isFinite(upkeep)&&upkeep>=0?upkeep/xp*1_000_000:Double.NaN;
    }
    static double consumption(long remaining,double xp,double upkeep){
        if(remaining<0)throw new IllegalArgumentException("negative XP remaining");
        if(remaining==0)return 0;
        if(!Double.isFinite(upkeep)||upkeep<0||!Double.isFinite(xp)||xp<=0)return Double.NaN;
        return remaining/xp*upkeep;
    }
    private static double finiteOrLast(double value){return Double.isFinite(value)&&value>=0?value:Double.POSITIVE_INFINITY;}
    static <T> List<T> order(Collection<T> values,Order order,ToDoubleFunction<T> xp,ToLongFunction<T> capital,ToDoubleFunction<T> upkeep){
        var result=new ArrayList<>(values);
        Comparator<T> speed=Comparator.comparingDouble(xp).reversed().thenComparingLong(capital);
        if(order==Order.UPKEEP)result.sort(Comparator.comparingDouble((T x)->finiteOrLast(upkeep.applyAsDouble(x))).thenComparing(speed));
        else if(order==Order.GP_PER_XP)result.sort(Comparator.comparingDouble((T x)->finiteOrLast(costPerMillion(xp.applyAsDouble(x),upkeep.applyAsDouble(x)))).thenComparing(speed));
        else result.sort(speed);
        return List.copyOf(result);
    }
}
