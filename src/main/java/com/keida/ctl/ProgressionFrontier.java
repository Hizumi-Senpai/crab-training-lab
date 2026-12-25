package com.keida.ctl;

import java.util.*;
import com.keida.ctl.ProgressionInventory.Transition;
import com.keida.ctl.ProgressionSearch.Route;
import com.keida.ctl.ProgressionSearch.Step;

/** Routes retained after one level, grouped by exact owned gear.
 * Reaching the resident limit stops the search; it never drops a route
 * and continues. */
final class ProgressionFrontier {
    private final ProgressionWork work;
    private final int stateLimit;
    private Map<Set<Integer>,List<Route>> groups=new LinkedHashMap<>();
    private int count;
    private boolean terminal;

    ProgressionFrontier(ProgressionWork work,int stateLimit){this.work=work;this.stateLimit=stateLimit;}

    /** terminal keeps only the fastest route, then the most cash: valid
     * solely for the last level of a fastest-only search. */
    void begin(boolean terminal){groups=new LinkedHashMap<>();count=0;this.terminal=terminal;}

    List<Route> routes(){
        var all=new ArrayList<Route>(count);for(var group:groups.values())all.addAll(group);return all;
    }

    void offer(Transition t,Set<Integer> owned,Set<Integer> sold,double proceeds,double cash){
        if(terminal&&!groups.isEmpty()){
            var incumbent=groups.values().iterator().next().get(0);
            if(incumbent.hours<t.hours||incumbent.hours==t.hours&&incumbent.cash>=cash)return;
            groups.clear();count=0;
        }
        var stock=t.settled.stock;var loaded=retainedCharges(t.settled.loaded,owned);
        var group=groups.get(owned);
        if(group!=null){
            for(var prior:group)if(dominates(prior.cash,prior.hours,prior.stock,prior.loaded,cash,t.hours,stock,loaded))return;
            int before=group.size();
            group.removeIf(prior->dominates(cash,t.hours,stock,loaded,prior.cash,prior.hours,prior.stock,prior.loaded));
            count-=before-group.size();
        }
        if(count>=stateLimit){work.stop("resident route-state limit");return;}
        // Construct the history only for a route that survives exact
        // same-inventory dominance.
        var stage=t.stage;
        var steps=new ArrayList<>(stage.from.steps);
        steps.add(new Step(stage.level,stage.kit.id,stage.bought,sold,stage.hours,t.settled.spend,t.acquisition,proceeds,cash,t.labels,t.settled.recipe));
        var route=new Route(owned,stock,cash,t.hours,steps,loaded);
        if(group==null){group=new ArrayList<>();groups.put(route.owned,group);}
        group.add(route);count++;
    }
    /** Loaded charges leave with sold or consumed gear. */
    private static Map<Integer,Double> retainedCharges(Map<Integer,Double> loaded,Set<Integer> owned){
        if(loaded.isEmpty())return Map.of();
        var out=new HashMap<>(loaded);out.keySet().removeIf(key->!owned.contains(PrepaidCharges.owner(key)));return out;
    }
    // Same retained inventory, at least as much of each stock resource and
    // cash, no more elapsed time: every future action remains affordable.
    private static boolean dominates(double cashA,double hoursA,Map<Integer,Double> stockA,Map<Integer,Double> loadedA,
                                     double cashB,double hoursB,Map<Integer,Double> stockB,Map<Integer,Double> loadedB){
        if(cashA<cashB||hoursA>hoursB)return false;
        for(var e:stockB.entrySet())if(stockA.getOrDefault(e.getKey(),0.0)<e.getValue())return false;
        for(var e:loadedB.entrySet())if(loadedA.getOrDefault(e.getKey(),0.0)<e.getValue())return false;
        return true;
    }
}
