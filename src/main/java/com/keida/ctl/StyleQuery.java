package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import java.util.*;
import static com.keida.ctl.OtherStyleOptimizer.*;

/** A session-local fixed-level XP query. The engine, target and data are static
 * for the lifetime of the plugin. No cross-session or persistent identity. */
final class StyleQuery implements ResultCache.Query<StyleFrontier> {
    /** Owned items that can affect a search. Drinking a potion must not repeat one. */
    private static final Set<Integer> COUNTED=new HashSet<>(Set.of(CraftingLedger.ENHANCED_SEED,31109,31115));
    static {
        for(int id:ITEMS.keySet())COUNTED.addAll(List.of(id,StyleAcquisition.purchaseId(id),StyleAcquisition.inactiveCrystal(id)));
        COUNTED.addAll(THROWN.keySet());COUNTED.addAll(BLESSINGS.keySet());
    }
    static Set<Integer> counted(Set<Integer> owned){var ids=new HashSet<>(owned);ids.retainAll(COUNTED);return ids;}
    private final boolean range,potion,preview;
    private final GearCatalog.Levels lv;
    private final Set<Integer> owned;
    private final Map<Integer,Long> prices;
    private final PrayerBonuses prayers;
    private final double uptime;
    private final int ammo;
    private final Spell spell;
    private final List<?> key;
    private final int hash;
    final boolean purchases;

    StyleQuery(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,
               boolean purchases,boolean potion,PrayerBonuses prayers,double uptime,int ammo,Spell spell,boolean preview){
        this.range=range;this.lv=lv;this.owned=counted(owned);this.prices=Map.copyOf(prices);
        this.purchases=purchases;this.potion=potion;this.prayers=prayers;this.uptime=uptime;
        this.ammo=ammo;this.spell=spell;this.preview=preview;
        // extra includes modeled quantities, boosts, charge and unlock assumptions.
        // Character/mode switches discard the panel cache in resetSession.
        key=List.of(range,lv.key(),
            this.owned,this.prices,purchases,potion,prayers.getRangedAccuracy(),prayers.getRangedStrength(),
            prayers.getMagicAccuracy(),prayers.getMagicDamagePercent(),uptime,ammo,spell==null?-1:spell.ordinal(),preview);
        hash=key.hashCode();
    }
    @Override public boolean purchases(){return purchases;}
    @Override public StyleFrontier calculate(long cap){
        return calculate(cap,new XpSearchGuard());
    }
    StyleFrontier calculate(long cap,XpSearchGuard guard){
        if(cap<0||purchases!=(cap>0))throw new IllegalArgumentException("Wrong budget policy");
        return frontier(range,lv,owned,prices,cap,potion,prayers,uptime,ammo,spell,preview,null,true,guard);
    }
    @Override public int hashCode(){return hash;}
    @Override public boolean equals(Object o){return o instanceof StyleQuery&&key.equals(((StyleQuery)o).key);}
}
