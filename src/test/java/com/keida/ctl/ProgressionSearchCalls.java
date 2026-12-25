package com.keida.ctl;

import java.util.*;
import java.util.function.IntFunction;
import static com.keida.ctl.ProgressionSearch.*;

/** Shorter forms of ProgressionSearch calls, used only by tests. */
final class ProgressionSearchCalls {
    private ProgressionSearchCalls(){}
    static Result search(int xp,int target,List<Kit> kits,Set<Integer> owned,double cash,Map<Integer,Quote> quotes,
                         Map<Integer,Double> stock,Map<Integer,Long> supplyPrices,boolean allowSales,long limit){
        return search(xp,target,kits,owned,cash,quotes,stock,supplyPrices,allowSales,limit,true);
    }
    static Result search(int xp,int target,List<Kit> kits,Set<Integer> owned,double cash,Map<Integer,Quote> quotes,
                         Map<Integer,Double> stock,Map<Integer,Long> supplyPrices,boolean allowSales,long limit,boolean compressStages){
        return search(xp,target,kits,owned,cash,quotes,stock,supplyPrices,allowSales,limit,compressStages,Map.of());
    }
    static Result search(int xp,int target,List<Kit> kits,Set<Integer> owned,double cash,Map<Integer,Quote> quotes,
                         Map<Integer,Double> stock,Map<Integer,Long> supplyPrices,boolean allowSales,long limit,boolean compressStages,Map<Integer,Double> loaded){
        return search(xp,target,kits,owned,cash,quotes,stock,supplyPrices,allowSales,limit,compressStages,loaded,DEFAULT_STATE_LIMIT);
    }
    static Result search(int xp,int target,List<Kit> kits,Set<Integer> owned,double cash,Map<Integer,Quote> quotes,
                         Map<Integer,Double> stock,Map<Integer,Long> supplyPrices,boolean allowSales,long limit,boolean compressStages,Map<Integer,Double> loaded,int stateLimit){
        return ProgressionSearch.search(xp,target,kits,owned,cash,quotes,stock,supplyPrices,allowSales,limit,compressStages,loaded,stateLimit,false);
    }
}
