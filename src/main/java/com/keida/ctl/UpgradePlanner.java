package com.keida.ctl;

import java.util.*;
import static com.keida.ctl.GearCatalog.*;

/** Compares complete supported worn kits and single purchases against the free owned optimum. */
final class UpgradePlanner {
    static final class Quote {
        final CrabOptimizer.Gear gear;
        final long price,rawBasePrice;final boolean assembly;
        Quote(CrabOptimizer.Gear gear,long price){this(gear,price,false);}
        Quote(CrabOptimizer.Gear gear,long price,boolean assembly){this(gear,price,assembly,0);}
        Quote(CrabOptimizer.Gear gear,long price,boolean assembly,long rawBasePrice){this.gear=Objects.requireNonNull(gear);this.price=price;this.assembly=assembly;this.rawBasePrice=rawBasePrice;}
        boolean actionable(){return price!=Long.MAX_VALUE&&(price>0||price==0&&assembly);}
    }
    static final class Option {
        final Quote quote;
        final CrabOptimizer.Result result;
        final double gain;
        Option(Quote q,CrabOptimizer.Result r,double baseline){quote=q;result=r;gain=r.xp-baseline;}
        double xpPerMillion(){return gain*1_000_000.0/quote.price;}
        double hoursSaved(long xp,double baseline){return TrainingMath.hoursSaved(xp,baseline,result.xp);}
        double gpPerHourSaved(long xp,double baseline){return TrainingMath.gpPerHourSaved(quote.price,hoursSaved(xp,baseline));}
    }
    static Optional<CrabOptimizer.Result> worn(Collection<CrabOptimizer.Gear> supported,Set<Integer> worn,
            Levels lv,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost) {
        Map<Integer,CrabOptimizer.Gear> lookup=new HashMap<>();
        for(var g:supported)lookup.put(g.entry.id,g);
        Map<Slot,CrabOptimizer.Gear> slots=new EnumMap<>(Slot.class);
        for(int id:worn){
            var g=lookup.get(id);
            if(g==null || !lv.permits(g.entry) || slots.put(g.entry.slot,g)!=null)return Optional.empty();
        }
        var w=slots.remove(Slot.WEAPON);
        if(w==null || w.entry.twoHanded && slots.containsKey(Slot.SHIELD))return Optional.empty();
        List<CrabOptimizer.Gear> kit=new ArrayList<>(List.of(w));kit.addAll(slots.values());
        CrabOptimizer.Result best=null;
        for(var style:w.entry.styles) {
            if(style.stance.share(skill)==0 || !shared && style.stance==TrainingMath.Stance.CONTROLLED)continue;
            var r=CrabOptimizer.score(kit,style,lv,skill,uptime,boost);
            if(best==null || r.dps*r.style.stance.share(skill)>best.dps*best.style.stance.share(skill))best=r;
        }
        // A supported kit with no eligible stance earns zero in this training mode.
        return Optional.ofNullable(best);
    }
    static List<Option> purchases(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<Quote> quotes,
            Levels lv,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,
            long budget,CrabOptimizer.Result baseline) {
        if(baseline==null || uptime<=0 || budget<=0)return List.of();
        var options=new ArrayList<Option>();
        var seen=new HashSet<Integer>();
        var equivalents=new HashSet<Integer>();
        for(int id:ownedIds)equivalents.add(GearCatalog.equivalentId(id));
        for(var q:quotes) {
            if(Thread.currentThread().isInterrupted())return List.of();
            int id=q.gear.entry.id;
            if(!q.actionable() || q.price>budget || equivalents.contains(GearCatalog.equivalentId(id)) || !lv.permits(q.gear.entry) || !seen.add(id))continue;
            var pool=new ArrayList<>(owned);pool.add(q.gear);
            var ranked=CrabOptimizer.rank(pool,lv,skill,shared,uptime,boost);
            if(ranked.isEmpty())continue;
            var r=ranked.get(0);
            if(r.xp>baseline.xp+1e-7 && r.gear.stream().anyMatch(g->g.entry.id==id))
                options.add(new Option(q,r,baseline.xp));
        }
        options.sort(Comparator.comparingDouble(Option::xpPerMillion).reversed().thenComparingLong(o->o.quote.price).thenComparingInt(o->o.quote.gear.entry.id));
        return List.copyOf(options);
    }
}
