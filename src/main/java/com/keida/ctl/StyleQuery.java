package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import java.util.*;
import static com.keida.ctl.OtherStyleOptimizer.*;

/** A session-local fixed-level XP query. The engine, target and data are static
 * for the lifetime of the plugin. No cross-session or persistent identity. */
final class StyleQuery {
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
        this.range=range;this.lv=lv;this.owned=Set.copyOf(owned);this.prices=Map.copyOf(prices);
        this.purchases=purchases;this.potion=potion;this.prayers=prayers;this.uptime=uptime;
        this.ammo=ammo;this.spell=spell;this.preview=preview;
        // extra includes modeled quantities, boosts, charge and unlock assumptions.
        // Character/mode switches discard the panel cache in resetSession.
        key=List.of(range,lv.attack,lv.strength,lv.defence,lv.ranged,lv.magic,lv.hp,lv.extra,
            this.owned,this.prices,purchases,potion,prayers.getRangedAccuracy(),prayers.getRangedStrength(),
            prayers.getMagicAccuracy(),prayers.getMagicDamagePercent(),uptime,ammo,spell==null?-1:spell.ordinal(),preview);
        hash=key.hashCode();
    }
    StyleFrontier calculate(long cap){
        return calculate(cap,new XpSearchGuard());
    }
    StyleFrontier calculate(long cap,XpSearchGuard guard){
        if(cap<0||purchases!=(cap>0))throw new IllegalArgumentException("Wrong budget policy");
        return frontier(range,lv,owned,prices,cap,potion,prayers,uptime,ammo,spell,preview,null,true,guard);
    }
    @Override public int hashCode(){return hash;}
    @Override public boolean equals(Object o){return o instanceof StyleQuery&&key.equals(((StyleQuery)o).key);}
}
