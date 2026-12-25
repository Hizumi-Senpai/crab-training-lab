package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;

/** The sidebar's whole-kit comparison: at most four winners, or a stated
 * reason why no winner is claimed. Magic and melee use the winner search;
 * Ranged, and any result that fails its final check, use the full reference. */
final class WholeKitWinners<W> {
    /** The melee panel has no extended option, so it gets more headroom. */
    static final long MELEE_LIMIT=3_000_000;
    final boolean complete,empty;final String limitReason,summary;
    private final Map<TrainingEconomics.Order,W> best=new EnumMap<>(TrainingEconomics.Order.class);
    private final W prayer;

    private WholeKitWinners(boolean complete,String limitReason,String summary,Optional<W> xp,Optional<W> upkeep,Optional<W> perXp,Optional<W> prayer){
        this.complete=complete;this.limitReason=limitReason;this.summary=summary;
        xp.ifPresent(o->best.put(TrainingEconomics.Order.XP,o));upkeep.ifPresent(o->best.put(TrainingEconomics.Order.UPKEEP,o));
        perXp.ifPresent(o->best.put(TrainingEconomics.Order.GP_PER_XP,o));this.prayer=prayer.orElse(null);
        empty=best.isEmpty()&&this.prayer==null;
    }
    Optional<W> best(TrainingEconomics.Order order){return Optional.ofNullable(best.get(order));}
    Optional<W> longestPrayer(){return Optional.ofNullable(prayer);}

    static WholeKitWinners<EconomicSearch.Option> style(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,
            boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell,boolean allowLevels,
            int prayerPoints,int drain,boolean extended,boolean inventoryRestore,int selectedWeapon){
        if(!range){
            var r=new MagicWinnerSearch(lv,owned,prices,budget,potion,prayers,uptime,selectedSpell,allowLevels,prayerPoints,drain,
                extended?WinnerSearch.EXTENDED_LIMIT:WinnerSearch.DEFAULT_LIMIT,WinnerSearch.DEFAULT_LIVE_KITS,true,inventoryRestore,selectedWeapon).run();
            if(r.verified)return of(r);
        }
        var r=EconomicSearch.search(range,lv,owned,prices,budget,potion,prayers,uptime,selectedAmmo,selectedSpell,allowLevels,prayerPoints,drain,
            extended?EconomicSearch.EXTENDED_LIMIT:EconomicSearch.DEFAULT_LIMIT,true,true,inventoryRestore,selectedWeapon);
        return new WholeKitWinners<>(r.complete,r.limitReason,compared(r.scored),
            r.best(TrainingEconomics.Order.XP),r.best(TrainingEconomics.Order.UPKEEP),r.best(TrainingEconomics.Order.GP_PER_XP),r.longestPrayer());
    }
    static WholeKitWinners<MeleeEconomicSearch.Option> melee(List<CrabOptimizer.Gear> owned,Set<Integer> ids,List<UpgradePlanner.Quote> quotes,
            GearCatalog.Levels lv,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget,boolean future,
            TrainingUpkeep.Prices prices,double fixedUpkeep,boolean autoPrayer,boolean inventoryRestore){
        var w=new MeleeWinnerSearch(owned,ids,quotes,lv,skill,shared,uptime,boost,budget,future,prices,fixedUpkeep,
            MELEE_LIMIT,WinnerSearch.DEFAULT_LIVE_KITS,autoPrayer,inventoryRestore).run();
        if(w.verified)return of(w);
        var r=MeleeEconomicSearch.search(owned,ids,quotes,lv,skill,shared,uptime,boost,budget,future,prices,fixedUpkeep,
            EconomicSearch.DEFAULT_LIMIT,true,autoPrayer,inventoryRestore);
        return new WholeKitWinners<>(r.complete,r.complete?"":"work limit",compared(r.scored),
            r.best(TrainingEconomics.Order.XP),r.best(TrainingEconomics.Order.UPKEEP),r.best(TrainingEconomics.Order.GP_PER_XP),r.longestPrayer());
    }
    private static String compared(long kits){return String.format(Locale.US,"Compared %,d modeled kits",kits);}
    static <W> WholeKitWinners<W> of(WinnerSearch.Result<W> r){
        return new WholeKitWinners<>(r.complete,r.limitReason,"Best eligible modeled kits",r.winner(WinnerSearch.Goal.XP),
            r.winner(WinnerSearch.Goal.UPKEEP),r.winner(WinnerSearch.Goal.GP_PER_XP),r.winner(WinnerSearch.Goal.PRAYER));
    }
}
