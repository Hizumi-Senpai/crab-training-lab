package com.keida.ctl;

import com.keida.ctl.GearCatalog.Levels;
import java.util.*;

/** Minimum usable starter batch, priced separately from recurring upkeep. One weapon per kit. */
final class StarterCharges {
    private static final Set<Integer> WEAPONS=Set.of(12926,11905,12899,22323,27275,34725,31113,28585,22555,27665,22550,27655,28922);
    static boolean weapon(int id){return WEAPONS.contains(id);}
    static long materials(Map<Integer,Integer> requirements,Map<Integer,Long> prices,Levels lv){
        long result=0;
        for(var e:requirements.entrySet())
            result=CraftingLedger.add(result,CraftingLedger.buy(prices,e.getKey(),Math.max(0,e.getValue()-CraftingLedger.count(lv,e.getKey()))));
        return result;
    }
    static long weaponCost(int id,Map<Integer,Long> prices,Levels lv){
        // 1 cast/throw, or the minimum mandatory activation batch. Darts are separate modeled ammunition.
        if(!weapon(id))return Long.MAX_VALUE;
        // Tears are also used by boots and gloves; do not independently credit them.
        if(id==31113)return Math.min(CraftingLedger.buy(prices,31111,1),materials(Map.of(560,2,562,1),prices,lv));
        var recipe=ChargeRecipes.fixed(id);
        if(recipe==ChargeRecipes.ETHER)return materials(Map.of(21820,1001),prices,lv);
        if(recipe==null)return Long.MAX_VALUE;
        return CraftingLedger.add(recipe.gp,materials(recipe.units,prices,lv));
    }
    static long quote(int id,Set<Integer> owned,Map<Integer,Long> prices,Levels lv){
        int base=StyleAcquisition.purchaseId(id);
        long purchase=owned.contains(base)?0:CraftingLedger.buy(prices,id,1);
        if(id==12899&&lv.extra.getOrDefault("crafting",0)>=59){
            long trident=owned.contains(11908)||owned.contains(11905)?0:CraftingLedger.buy(prices,11908,1);
            long fang=owned.contains(12932)?0:CraftingLedger.buy(prices,12932,1);
            purchase=Math.min(purchase,CraftingLedger.add(trident,fang));
        }
        long charge=weaponCost(id,prices,lv);
        if(id==31113&&CraftingLedger.count(lv,CraftingLedger.TEARS)>0)charge=0;
        return CraftingLedger.add(purchase,charge);
    }
}
