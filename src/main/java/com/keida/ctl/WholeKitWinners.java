package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;

/** The sidebar's whole-kit comparison: at most four winners, or a stated
 * reason why no winner is claimed. Magic uses the winner search; Ranged, and
 * any Magic result that fails its final check, use the full reference. */
final class WholeKitWinners {
    final boolean complete,empty;final String limitReason,summary;
    private final Map<TrainingEconomics.Order,EconomicSearch.Option> best=new EnumMap<>(TrainingEconomics.Order.class);
    private final EconomicSearch.Option prayer;

    private WholeKitWinners(boolean complete,String limitReason,String summary,Map<TrainingEconomics.Order,Optional<EconomicSearch.Option>> best,Optional<EconomicSearch.Option> prayer){
        this.complete=complete;this.limitReason=limitReason;this.summary=summary;
        best.forEach((order,option)->option.ifPresent(o->this.best.put(order,o)));this.prayer=prayer.orElse(null);
        empty=this.best.isEmpty()&&this.prayer==null;
    }
    Optional<EconomicSearch.Option> best(TrainingEconomics.Order order){return Optional.ofNullable(best.get(order));}
    Optional<EconomicSearch.Option> longestPrayer(){return Optional.ofNullable(prayer);}

    static WholeKitWinners search(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,
            boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell,boolean allowLevels,
            int prayerPoints,int drain,boolean extended,boolean inventoryRestore,int selectedWeapon){
        if(!range){
            var r=new MagicWinnerSearch(lv,owned,prices,budget,potion,prayers,uptime,selectedSpell,allowLevels,prayerPoints,drain,
                extended?MagicWinnerSearch.EXTENDED_LIMIT:MagicWinnerSearch.DEFAULT_LIMIT,MagicWinnerSearch.DEFAULT_LIVE_KITS,true,inventoryRestore,selectedWeapon).run();
            if(r.verified)return of(r);
        }
        var r=EconomicSearch.search(range,lv,owned,prices,budget,potion,prayers,uptime,selectedAmmo,selectedSpell,allowLevels,prayerPoints,drain,
            extended?EconomicSearch.EXTENDED_LIMIT:EconomicSearch.DEFAULT_LIMIT,true,true,inventoryRestore,selectedWeapon);
        var best=new EnumMap<TrainingEconomics.Order,Optional<EconomicSearch.Option>>(TrainingEconomics.Order.class);
        for(var order:TrainingEconomics.Order.values())best.put(order,r.best(order));
        return new WholeKitWinners(r.complete,r.limitReason,String.format(Locale.US,"Compared %,d modeled kits",r.scored),best,r.longestPrayer());
    }
    static WholeKitWinners of(MagicWinnerSearch.Result r){
        return new WholeKitWinners(r.complete,r.limitReason,"Best eligible modeled kits",Map.of(
            TrainingEconomics.Order.XP,r.winner(MagicWinnerSearch.Goal.XP),
            TrainingEconomics.Order.UPKEEP,r.winner(MagicWinnerSearch.Goal.UPKEEP),
            TrainingEconomics.Order.GP_PER_XP,r.winner(MagicWinnerSearch.Goal.GP_PER_XP)),r.winner(MagicWinnerSearch.Goal.PRAYER));
    }
}
