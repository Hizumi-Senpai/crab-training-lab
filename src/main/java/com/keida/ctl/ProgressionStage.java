package com.keida.ctl;

import java.util.*;

/** One fixed decision: train this level with this kit from this route,
 * buying the missing gear through the selected acquisition recipes.
 * Settlement and inventory transitions derive outcomes from it and never
 * modify it. */
final class ProgressionStage {
    final ProgressionSearch.Route from;
    final ProgressionSearch.Kit kit;
    final ProgressionSearch.Rate rate;
    final int level;
    final double hours;
    final SortedSet<Integer> bought;
    final SortedMap<Integer,ProgressionSearch.Quote> selected;

    ProgressionStage(ProgressionSearch.Route from,ProgressionSearch.Kit kit,ProgressionSearch.Rate rate,int level,double hours,
                     Collection<Integer> bought,Map<Integer,ProgressionSearch.Quote> selected){
        this.from=from;this.kit=kit;this.rate=rate;this.level=level;this.hours=hours;
        this.bought=Collections.unmodifiableSortedSet(new TreeSet<>(bought));
        this.selected=Collections.unmodifiableSortedMap(new TreeMap<>(selected));
    }

    /** A fully paid resource outcome, before component credits and resale.
     * Collections are shared by every inventory outcome of this settlement;
     * receivers must not modify them. */
    static final class Settled {
        final double acquisition,spend;
        final Map<Integer,Double> stock,loaded;
        final String recipe;
        Settled(double acquisition,double spend,Map<Integer,Double> stock,Map<Integer,Double> loaded,String recipe){
            this.acquisition=acquisition;this.spend=spend;this.stock=stock;this.loaded=loaded;this.recipe=recipe;
        }
    }
}
