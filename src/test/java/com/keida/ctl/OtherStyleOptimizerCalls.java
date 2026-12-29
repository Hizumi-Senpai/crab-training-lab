package com.keida.ctl;

import net.runelite.api.gameval.ItemID;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.bestdps.calc.*;
import com.bestdps.data.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleCandidates.eligibleCandidates;
import static com.keida.ctl.StyleScoring.*;
import static com.keida.ctl.OtherStyleOptimizer.*;

/** Shorter forms of OtherStyleOptimizer calls, used only by tests. */
final class OtherStyleOptimizerCalls {
    private OtherStyleOptimizerCalls(){}
    static List<Plan> slotAlternatives(Plan base,GearSlot slot,boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime){return OtherStyleOptimizer.slotAlternatives(base,slot,range,lv,owned,prices,budget,potion,prayers,uptime,false);}
    static List<Plan> rewardCapeAlternatives(Plan base,boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime){return OtherStyleOptimizer.rewardCapeAlternatives(base,range,lv,owned,prices,budget,potion,prayers,uptime,false);}
    static List<State> prune(List<State> states){
        return OtherStyleOptimizer.prune(states,-1L,false,Set.of(),false);
    }
    static double crystalArmourUpkeep(Map<GearSlot,Item> kit,GearCatalog.Levels lv,Map<Integer,Long> prices,double uptime){
        long pieces=crystalArmourPieces(kit);
        int hits=lv.extra.getOrDefault("ctl_crystal_hits",-1);
        if(pieces==0||hits==0||uptime==0)return 0;
        if(hits<0)return Double.NaN;
        return pieces*hits*uptime*price(prices,23959)/15000;
    }
    // Compare known alternative charge methods; missing quotes never imply free charges.
    static double ayakCharge(Map<Integer,Long> prices){
        var cost=new TrainingResources.Cost(prices);TrainingResources.ayak(cost,1,prices);return cost.total;
    }
    static double chargeCost(Item staff,Item shield,Map<Integer,Long> prices){
        var cost=new TrainingResources.Cost(prices);TrainingResources.charge(cost,staff,shield,1);return cost.total;
    }
    static double spellCost(Spell spell,Item staff,Map<Integer,Long> prices){return spellCost(spell,staff,null,prices);}
    static double spellCost(Spell spell,Item staff,Item shield,Map<Integer,Long> prices){
        var cost=new TrainingResources.Cost(prices);TrainingResources.spell(cost,spell,staff,shield,1);return cost.total;
    }
    static List<Plan> search(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime){
        return search(range,lv,owned,prices,budget,potion,prayers,uptime,0,null);
    }
    static List<Plan> search(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell){return search(range,lv,owned,prices,budget,potion,prayers,uptime,selectedAmmo,selectedSpell,false);}
    static List<Plan> search(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell,boolean allowLevels){
        return search(range,lv,owned,prices,budget,potion,prayers,uptime,selectedAmmo,selectedSpell,allowLevels,null);
    }
    static List<Plan> search(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell,boolean allowLevels,SearchStats stats){
        return search(range,lv,owned,prices,budget,potion,prayers,uptime,selectedAmmo,selectedSpell,allowLevels,stats,true);
    }
    static List<Plan> search(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell,boolean allowLevels,SearchStats stats,boolean share){
        return frontier(range,lv,owned,prices,budget,potion,prayers,uptime,selectedAmmo,selectedSpell,allowLevels,stats,share).at(budget);
    }
    static StyleFrontier frontier(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell,boolean allowLevels,SearchStats stats,boolean share){
        return OtherStyleOptimizer.frontier(range,lv,owned,prices,budget,potion,prayers,uptime,selectedAmmo,selectedSpell,allowLevels,stats,share,null);
    }
}
