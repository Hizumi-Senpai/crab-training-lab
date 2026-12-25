package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;

/** Snapshot-scoped read-only preview; optional modeled sales and explicit
 * acquisition recipes. Gear and consumables have disjoint balances. Bank/pouch/quiver
 * quantities are not automatically added to observed carried quantities.
 */
final class ProgressionPreview {
    private ProgressionPreview(){}
    static final long GENERATION_LIMIT=20_000, ROUTE_LIMIT=100_000;
    static final class Result {
        final ProgressionCatalog.Result catalog;
        final ProgressionSearch.Result route;
        Result(ProgressionCatalog.Result catalog,ProgressionSearch.Result route){this.catalog=catalog;this.route=route;}
    }
    static Result style(int xp,int target,GearCatalog.Levels lv,boolean range,EquipmentSnapshot snap,
                        Map<Integer,Long> directPrices,Map<Integer,Long> supplyPrices,long cash,
                        boolean buy,boolean creditCarried,boolean potion,PrayerBonuses prayers,
                        double uptime,int ammo,OtherStyleOptimizer.Spell spell,int points,
                        boolean inventoryBoost,long generationLimit,long routeLimit){
        return style(xp,target,lv,range,snap,directPrices,supplyPrices,cash,buy,creditCarried,potion,prayers,uptime,ammo,spell,points,inventoryBoost,generationLimit,routeLimit,false);
    }
    static Result style(int xp,int target,GearCatalog.Levels lv,boolean range,EquipmentSnapshot snap,
                        Map<Integer,Long> directPrices,Map<Integer,Long> supplyPrices,long cash,
                        boolean buy,boolean creditCarried,boolean potion,PrayerBonuses prayers,
                        double uptime,int ammo,OtherStyleOptimizer.Spell spell,int points,
                        boolean inventoryBoost,long generationLimit,long routeLimit,boolean sell){
        return style(xp,target,lv,range,snap,directPrices,supplyPrices,cash,buy,creditCarried,potion,prayers,uptime,ammo,spell,points,inventoryBoost,generationLimit,routeLimit,sell,Map.of());
    }
    static Result style(int xp,int target,GearCatalog.Levels lv,boolean range,EquipmentSnapshot snap,
                        Map<Integer,Long> directPrices,Map<Integer,Long> supplyPrices,long cash,
                        boolean buy,boolean creditCarried,boolean potion,PrayerBonuses prayers,
                        double uptime,int ammo,OtherStyleOptimizer.Spell spell,int points,
                        boolean inventoryBoost,long generationLimit,long routeLimit,boolean sell,Map<Integer,Double> loaded){
        if(sell&&!buy)throw new IllegalArgumentException("resale requires purchase preview");
        var skill=OtherStyleOptimizer.defenceTraining(lv)?TrainingMath.Skill.DEFENCE:range?TrainingMath.Skill.RANGED:TrainingMath.Skill.MAGIC;
        if(LevelProjection.levelForXp(xp)!=LevelProjection.level(lv,skill))throw new IllegalArgumentException("XP and level not synchronized");
        var owned=snap.owned();
        var quotes=new HashMap<Integer,ProgressionSearch.Quote>();
        if(buy||sell)for(var e:directPrices.entrySet()){
            var item=OtherStyleOptimizer.ITEMS.get(e.getKey());
            if(item!=null&&item.matches(range)&&item.gear.getSlot()!=com.bestdps.data.GearSlot.AMMO&&!item.thrown()&&
                ProgressionCandidates.directStyle(item,directPrices.keySet())&&e.getValue()>0&&e.getValue()!=Long.MAX_VALUE&&(buy||owned.contains(e.getKey())))
                quotes.put(e.getKey(),marketQuote(e.getValue(),sell));
        }
        if(buy)for(var item:OtherStyleOptimizer.ITEMS.values()){
            int id=item.gear.getId();
            if(!item.matches(range))continue;
            var recipe=ProgressionAcquisition.charged(id,directPrices,owned,spell);
            if(recipe==null)recipe=ProgressionAcquisition.shared(id,directPrices,lv,owned);
            if(recipe==null&&!item.ownedOnly())recipe=ProgressionAcquisition.staff(id,directPrices,lv,sell,owned);
            if(recipe!=null)quotes.put(id,recipe);
        }
        var restoration=new ProgressionCandidates.PrayerScenario(points,PrayerSupply.styleDrain(range,prayers),inventoryBoost);
        var catalog=ProgressionCatalog.style(lv,range,target,owned,quotes,buy?quotes.keySet():Set.of(),ProgressionCatalog.capital(cash,owned,quotes,sell),generationLimit,
            potion,prayers,uptime,supplyPrices,ammo,spell,0,restoration);
        return route(xp,target,snap,catalog,quotes,supplyPrices,cash,creditCarried,sell,routeLimit,loaded,buy&&lv.extra.getOrDefault("elves",0)>0);
    }
    static ProgressionSearch.Quote marketQuote(long price,boolean resale){
        return new ProgressionSearch.Quote(price,resale?price-TrainingCashflow.geFee(price,false):-1);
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
        return melee(xp,target,lv,skill,snap,ownedGear,pricedGear,locks,supplyPrices,cash,buy,creditCarried,sell,shared,uptime,boost,divine,potionDoses,manualPrayerDoses,generationLimit,routeLimit,rawMaterials,Map.of());
    }
    static Result melee(int xp,int target,GearCatalog.Levels lv,TrainingMath.Skill skill,EquipmentSnapshot snap,
                        List<CrabOptimizer.Gear> ownedGear,List<UpgradePlanner.Quote> pricedGear,Map<Integer,String> locks,
                        Map<Integer,Long> supplyPrices,long cash,boolean buy,boolean creditCarried,boolean sell,
                        boolean shared,double uptime,CrabOptimizer.Boost boost,boolean divine,double potionDoses,
                        double manualPrayerDoses,long generationLimit,long routeLimit,Map<Integer,Long> rawMaterials,Map<Integer,Double> loaded){
        if(sell&&!buy)throw new IllegalArgumentException("resale requires purchase preview");
        if(LevelProjection.levelForXp(xp)!=LevelProjection.level(lv,skill))throw new IllegalArgumentException("XP and level not synchronized");
        var owned=snap.owned();var pool=new TreeMap<Integer,CrabOptimizer.Gear>();
        for(var g:ownedGear)if(owned.contains(g.entry.id)&&!locks.containsKey(g.entry.id))pool.put(g.entry.id,g);
        var quotes=new HashMap<Integer,ProgressionSearch.Quote>();
        if(buy||sell)for(var q:pricedGear){
            var e=q.gear.entry;int id=e.id;
            if(locks.containsKey(id))continue;
            var recipe=buy?ProgressionAcquisition.melee(q,owned):null;
            if(buy&&ProgressionAcquisition.enhancedCrystal(id))recipe=ProgressionAcquisition.enhanced(id,rawMaterials,lv,owned);
            if(buy&&id==23987)recipe=ProgressionAcquisition.legacyCrystal(id,rawMaterials,lv,owned);
            if(buy&&recipe==null&&OtherStyleOptimizer.treadsMask(id)>0)recipe=ProgressionAcquisition.shared(id,rawMaterials,lv,owned);
            if(recipe!=null){pool.putIfAbsent(id,q.gear);quotes.put(id,recipe);continue;}
            if(q.price<=0||q.price==Long.MAX_VALUE||q.assembly||!ProgressionCandidates.directMelee(e,Set.of(id))||!buy&&!owned.contains(id))continue;
            pool.putIfAbsent(id,q.gear);quotes.put(id,marketQuote(q.price,sell));
        }
        var restoration=new ProgressionCandidates.PrayerScenario(lv.extra.getOrDefault("prayer",0),PrayerSustain.meleeDrain(boost),PrayerSupply.inventoryBoost(snap.inventory),manualPrayerDoses);
        var catalog=ProgressionCatalog.melee(lv,skill,target,List.copyOf(pool.values()),owned,quotes,buy?quotes.keySet():Set.of(),
            ProgressionCatalog.capital(cash,owned,quotes,sell),generationLimit,shared,uptime,boost,divine,potionDoses,0,restoration);
                var allSupplyPrices=new HashMap<>(supplyPrices);
        for(int id:List.of(CraftingLedger.TEARS))if(rawMaterials.getOrDefault(id,0L)>0)allSupplyPrices.put(id,rawMaterials.get(id));
        return route(xp,target,snap,catalog,quotes,allSupplyPrices,cash,creditCarried,sell,routeLimit,loaded,buy&&lv.extra.getOrDefault("elves",0)>0);
    }
    private static Result route(int xp,int target,EquipmentSnapshot snap,ProgressionCatalog.Result catalog,
                        Map<Integer,ProgressionSearch.Quote> quotes,Map<Integer,Long> supplyPrices,long cash,
                        boolean creditCarried,boolean sell,long routeLimit,Map<Integer,Double> loaded,boolean seedExchange){
        if(!catalog.complete)return new Result(catalog,null);
        var owned=snap.owned();
        var gear=new HashSet<Integer>();
        catalog.kits.forEach(k->gear.addAll(k.gear));
        for(int id:new HashSet<>(gear)){var q=quotes.get(id);if(q!=null)gear.addAll(q.allComponentIds());}
        if(sell)for(int id:owned){
            var q=quotes.get(id);if(q!=null&&q.netSale>=0)gear.add(id);
        }
        if(!loaded.keySet().stream().allMatch(key->owned.contains(PrepaidCharges.owner(key))))throw new IllegalArgumentException("loaded item must be observed owned");
        var retained=new HashSet<>(owned);retained.retainAll(gear);
        var chargeStock=new HashMap<>(loaded);chargeStock.keySet().removeIf(key->!retained.contains(PrepaidCharges.owner(key)));
        quotes.keySet().retainAll(gear);
        var supplies=new HashMap<Integer,Long>();
        supplyPrices.forEach((id,price)->{if(price>0&&id!=CraftingLedger.SHARDS&&!gear.contains(id))supplies.put(id,price);});
        var stock=new HashMap<Integer,Double>();
        if(creditCarried&&snap.carriedSuppliesKnown)snap.carriedSupplies.forEach((id,count)->{
            if(count>0&&!gear.contains(id))stock.put(id,count.doubleValue());
        });
        if(creditCarried&&snap.inventoryPrayerDoses>=0&&!gear.contains(2434))
            stock.put(2434,snap.inventoryPrayerDoses/4.0);
        var route=sell?ProgressionSearch.searchFastest(xp,target,catalog.kits,retained,cash,quotes,stock,supplies,true,routeLimit,chargeStock,ProgressionSearch.DEFAULT_STATE_LIMIT,seedExchange):
            ProgressionSearch.search(xp,target,catalog.kits,retained,cash,quotes,stock,supplies,false,routeLimit,true,chargeStock,ProgressionSearch.DEFAULT_STATE_LIMIT,seedExchange);
        return new Result(catalog,route);
    }
}
