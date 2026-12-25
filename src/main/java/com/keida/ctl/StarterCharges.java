package com.keida.ctl;

import java.util.*;

/** Minimum usable starter batch, priced separately from recurring upkeep. One weapon per kit. */
final class StarterCharges {
    private static final Set<Integer> WEAPONS=Set.of(12926,11905,12899,22323,27275,34725,31113,28585,22555,27665,22550,27655,28922);
    static boolean weapon(int id){return WEAPONS.contains(id);}
    static long materials(Map<Integer,Integer> requirements,Map<Integer,Long> prices,GearCatalog.Levels lv){
        long result=0;
        for(var e:requirements.entrySet())
            result=CraftingLedger.add(result,CraftingLedger.buy(prices,e.getKey(),Math.max(0,e.getValue()-CraftingLedger.count(lv,e.getKey()))));
        return result;
    }
    static long weaponCost(int id,Map<Integer,Long> prices,GearCatalog.Levels lv){
        // 1 cast/throw, or the minimum mandatory activation batch. Darts are separate modeled ammunition.
        switch(id){
            case 12926:return materials(Map.of(12934,1),prices,lv);
            case 11905:return CraftingLedger.add(10,materials(Map.of(560,1,562,1,554,5),prices,lv));
            case 12899:return materials(Map.of(560,1,562,1,554,5,12934,1),prices,lv);
            case 22323:return materials(Map.of(565,2),prices,lv);
            case 27275:return materials(Map.of(566,2,562,5),prices,lv);
            case 34725:return materials(Map.of(9075,3,561,2),prices,lv);
            case 28585:return materials(Map.of(562,2,557,5),prices,lv);
            case 22555:case 27665:case 22550:case 27655:return materials(Map.of(21820,1001),prices,lv);
            case 28922:return materials(Map.of(28924,1),prices,lv);
            // Tears are also used by boots and gloves; do not independently credit them.
            case 31113:return Math.min(CraftingLedger.buy(prices,31111,1),materials(Map.of(560,2,562,1),prices,lv));
            default:return Long.MAX_VALUE;
        }
    }
    static long quote(int id,Set<Integer> owned,Map<Integer,Long> prices,GearCatalog.Levels lv){
        int base=OtherStyleOptimizer.purchaseId(id);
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
