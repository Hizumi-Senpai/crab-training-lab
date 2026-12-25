package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import static com.keida.ctl.ProgressionPreview.*;

/** Shorter forms of ProgressionPreview calls, used only by tests. */
final class ProgressionPreviewCalls {
    private ProgressionPreviewCalls(){}
    static Result style(int xp,int target,GearCatalog.Levels lv,boolean range,EquipmentSnapshot snap,
                        Map<Integer,Long> directPrices,Map<Integer,Long> supplyPrices,long cash,
                        boolean buy,boolean creditCarried,boolean potion,PrayerBonuses prayers,
                        double uptime,int ammo,Spell spell,int points,
                        boolean inventoryBoost,long generationLimit,long routeLimit){
        return style(xp,target,lv,range,snap,directPrices,supplyPrices,cash,buy,creditCarried,potion,prayers,uptime,ammo,spell,points,inventoryBoost,generationLimit,routeLimit,false);
    }
    static Result style(int xp,int target,GearCatalog.Levels lv,boolean range,EquipmentSnapshot snap,
                        Map<Integer,Long> directPrices,Map<Integer,Long> supplyPrices,long cash,
                        boolean buy,boolean creditCarried,boolean potion,PrayerBonuses prayers,
                        double uptime,int ammo,Spell spell,int points,
                        boolean inventoryBoost,long generationLimit,long routeLimit,boolean sell){
        return ProgressionPreview.style(xp,target,lv,range,snap,directPrices,supplyPrices,cash,buy,creditCarried,potion,prayers,uptime,ammo,spell,points,inventoryBoost,generationLimit,routeLimit,sell,Map.of());
    }
    static Result melee(int xp,int target,GearCatalog.Levels lv,TrainingMath.Skill skill,EquipmentSnapshot snap,
                        List<CrabOptimizer.Gear> ownedGear,List<UpgradePlanner.Quote> pricedGear,Map<Integer,String> locks,
                        Map<Integer,Long> supplyPrices,long cash,boolean buy,boolean creditCarried,boolean sell,
                        boolean shared,double uptime,CrabOptimizer.Boost boost,boolean divine,double potionDoses,
                        double manualPrayerDoses,long generationLimit,long routeLimit){
        return melee(xp,target,lv,skill,snap,ownedGear,pricedGear,locks,supplyPrices,cash,buy,creditCarried,sell,shared,uptime,boost,divine,potionDoses,manualPrayerDoses,generationLimit,routeLimit,Map.of());
    }
    static Result melee(int xp,int target,GearCatalog.Levels lv,TrainingMath.Skill skill,EquipmentSnapshot snap,
                        List<CrabOptimizer.Gear> ownedGear,List<UpgradePlanner.Quote> pricedGear,Map<Integer,String> locks,
                        Map<Integer,Long> supplyPrices,long cash,boolean buy,boolean creditCarried,boolean sell,
                        boolean shared,double uptime,CrabOptimizer.Boost boost,boolean divine,double potionDoses,
                        double manualPrayerDoses,long generationLimit,long routeLimit,Map<Integer,Long> rawMaterials){
        return ProgressionPreview.melee(xp,target,lv,skill,snap,ownedGear,pricedGear,locks,supplyPrices,cash,buy,creditCarried,sell,shared,uptime,boost,divine,potionDoses,manualPrayerDoses,generationLimit,routeLimit,rawMaterials,Map.of());
    }
}
