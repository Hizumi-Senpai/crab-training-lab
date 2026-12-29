package com.keida.ctl;

import com.keida.ctl.CrabOptimizer.*;
import java.util.*;
import static com.keida.ctl.GearCatalog.*;

/** Compares what's worn and single purchases with the best owned kit. */
final class UpgradePlanner {
    static final class Quote {
        final Gear gear;
        final long price,rawBasePrice;final boolean assembly;
        Quote(Gear gear,long price){this(gear,price,false);}
        Quote(Gear gear,long price,boolean assembly){this(gear,price,assembly,0);}
        Quote(Gear gear,long price,boolean assembly,long rawBasePrice){this.gear=Objects.requireNonNull(gear);this.price=price;this.assembly=assembly;this.rawBasePrice=rawBasePrice;}
        boolean actionable(){return price!=Long.MAX_VALUE&&(price>0||price==0&&assembly);}
    }
    static Optional<Result> worn(Collection<Gear> supported,Set<Integer> worn,
            Levels lv,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost) {
        Map<Integer,Gear> lookup=new HashMap<>();
        for(var g:supported)lookup.put(g.entry.id,g);
        Map<Slot,Gear> slots=new EnumMap<>(Slot.class);
        for(int id:worn){
            var g=lookup.get(id);
            if(g==null || !lv.permits(g.entry) || slots.put(g.entry.slot,g)!=null)return Optional.empty();
        }
        var w=slots.remove(Slot.WEAPON);
        if(w==null || w.entry.twoHanded && slots.containsKey(Slot.SHIELD))return Optional.empty();
        List<Gear> kit=new ArrayList<>(List.of(w));kit.addAll(slots.values());
        Result best=null;
        for(var style:w.entry.styles) {
            if(style.stance.share(skill)==0 || !shared && style.stance==TrainingMath.Stance.CONTROLLED)continue;
            var r=CrabOptimizer.score(kit,style,lv,skill,uptime,boost);
            if(best==null || r.dps*r.style.stance.share(skill)>best.dps*best.style.stance.share(skill))best=r;
        }
        // A supported kit with no eligible stance earns zero in this training mode.
        return Optional.ofNullable(best);
    }
}
