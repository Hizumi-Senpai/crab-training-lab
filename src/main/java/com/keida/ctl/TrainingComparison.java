package com.keida.ctl;
import java.util.*;
/** Gross cost of the complete selected preview, including retained paid gear. */
final class TrainingComparison {
    static List<UpgradePlanner.Quote> swapPurchases(SlotAlternatives.Option option,List<UpgradePlanner.Quote> previous){
        Map<Integer,UpgradePlanner.Quote> costs=new LinkedHashMap<>();
        for(var q:previous)if(option.result.gear.stream().anyMatch(g->g.entry.id==q.gear.entry.id))costs.put(q.gear.entry.id,q);
        for(var q:option.purchases)costs.put(q.gear.entry.id,q);
        if(option.cost>0)costs.put(option.item.entry.id,new UpgradePlanner.Quote(option.item,option.cost));
        return List.copyOf(costs.values());
    }
    static long totalCost(List<UpgradePlanner.Quote> costs){
        long sum=0;for(var q:costs){if(q.price>Long.MAX_VALUE-sum)return Long.MAX_VALUE;sum+=q.price;}return sum;
    }
}
