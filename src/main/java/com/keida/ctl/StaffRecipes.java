package com.keida.ctl;
import java.util.*;
/** One weapon slot, so these non-stackable components cannot be allocated to two staff recipes in a kit. */
final class StaffRecipes {
    static boolean supported(int id){return id==12902||id==22296;}
    static long quote(int id,Set<Integer> owned,Map<Integer,Long> prices,GearCatalog.Levels lv){
        long direct=CraftingLedger.buy(prices,id,1);
        if(!supported(id)||id==12902&&lv.extra.getOrDefault("crafting",0)<59)return direct;
        int component=id==12902?12932:13256;
        long staff=owned.contains(11791)?0:CraftingLedger.buy(prices,11791,1);
        long part=owned.contains(component)?0:CraftingLedger.buy(prices,component,1);
        return Math.min(direct,CraftingLedger.add(staff,part));
    }
}
