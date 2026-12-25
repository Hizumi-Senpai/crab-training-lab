package com.keida.ctl;

import java.util.*;
import static com.keida.ctl.GearCatalog.*;

/** Fixed-kit single-slot comparisons, unlike the full-loadout optimizer. */
final class SlotAlternatives {
    static final class Option {
        final CrabOptimizer.Gear item;
        final long cost;
        final CrabOptimizer.Result result;
        final boolean fullSetup;
        final boolean reward;
        final List<UpgradePlanner.Quote> purchases;
        Option(CrabOptimizer.Gear item,long cost,CrabOptimizer.Result result){this(item,cost,result,false,List.of());}
        Option(CrabOptimizer.Gear item,long cost,CrabOptimizer.Result result,boolean fullSetup,List<UpgradePlanner.Quote> purchases){
            this(item,cost,result,fullSetup,purchases,false);}
        Option(CrabOptimizer.Gear item,long cost,CrabOptimizer.Result result,boolean fullSetup,List<UpgradePlanner.Quote> purchases,boolean reward){this.item=item;this.cost=cost;this.result=result;this.fullSetup=fullSetup;this.purchases=List.copyOf(purchases);this.reward=reward;
        }
    }
    static List<Option> optimizedWeapons(CrabOptimizer.Result base,List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,
            List<UpgradePlanner.Quote> quotes,Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget){return optimizedWeapons(base,owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,false);}
    static List<Option> optimizedWeapons(CrabOptimizer.Result base,List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,
            List<UpgradePlanner.Quote> quotes,Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget,boolean futureLevels){
        if(base==null||levels==null)return List.of();
        return fromWeaponPlans(base,BudgetOptimizer.byWeapon(owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,futureLevels));
    }
    static List<Option> capeRewards(CrabOptimizer.Result base,Set<Integer> owned,Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost){
        if(base==null||levels==null)return List.of();
        var out=new ArrayList<Option>();
        for(int id:new int[]{6570,21295}){
            if(owned.stream().anyMatch(x->equivalentId(x)==equivalentId(id))||base.gear.stream().anyMatch(g->g.entry.id==id))continue;
            var entry=ITEMS.get(id);if(entry==null)continue;
            var item=new CrabOptimizer.Gear(entry,id==21295?4:1,id==21295?4:1,id==21295?4:1,id==21295?8:4);
            var kit=new ArrayList<CrabOptimizer.Gear>();for(var g:base.gear)if(g.entry.slot!=Slot.CAPE)kit.add(g);kit.add(item);
            var result=CrabOptimizer.score(kit,base.style,levels,skill,uptime,boost);
            out.add(new Option(item,0,result,false,List.of(),true));
        }
        return out;
    }
    static List<Option> fromWeaponPlans(CrabOptimizer.Result base,List<BudgetOptimizer.Plan> plans){
        var out=new ArrayList<Option>();
        for(var plan:plans){
            var weapon=plan.result.gear.get(0);
            if(equivalentId(weapon.entry.id)==equivalentId(base.gear.get(0).entry.id))continue;
            out.add(new Option(weapon,plan.cost,plan.result,true,plan.purchases));
        }
        return List.copyOf(out);
    }
    static List<Option> compare(CrabOptimizer.Result base,Slot slot,List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,
            List<UpgradePlanner.Quote> quotes,Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget){return compare(base,slot,owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,false);}
    static List<Option> compare(CrabOptimizer.Result base,Slot slot,List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,
            List<UpgradePlanner.Quote> quotes,Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget,boolean futureLevels){
        if(base==null||levels==null||budget<0)return List.of();
        var current=base.gear.stream().filter(g->g.entry.slot==slot).findFirst().orElse(null);
        if(slot==Slot.SHIELD&&base.gear.get(0).entry.twoHanded)return List.of();
        Map<Integer,UpgradePlanner.Quote> pool=new TreeMap<>();
        Set<Integer> equivalents=new HashSet<>();
        for(int id:ownedIds)equivalents.add(equivalentId(id));
        for(var g:owned){
            equivalents.add(equivalentId(g.entry.id));
            if(g.entry.slot==slot&&CollectionRank.permits(levels,g.entry)&&(futureLevels||levels.permits(g.entry)))pool.put(g.entry.id,new UpgradePlanner.Quote(g,0));
        }
        for(var q:quotes)if(q.gear.entry.slot==slot&&CollectionRank.permits(levels,q.gear.entry)&&budget>0&&q.actionable()&&q.price<=budget&&(futureLevels||levels.permits(q.gear.entry))&&!equivalents.contains(equivalentId(q.gear.entry.id)))
            pool.merge(q.gear.entry.id,q,(a,b)->a.price<=b.price?a:b);
        var out=new ArrayList<Option>();
        for(var q:pool.values()){
            if(Thread.currentThread().isInterrupted())return List.of();
            var item=q.gear;
            if(current!=null&&equivalentId(current.entry.id)==equivalentId(item.entry.id))continue;
            var kit=new ArrayList<CrabOptimizer.Gear>();
            if(slot==Slot.WEAPON)kit.add(item);
            for(var g:base.gear)if(g.entry.slot!=slot&&!(slot==Slot.WEAPON&&item.entry.twoHanded&&g.entry.slot==Slot.SHIELD))kit.add(g);
            if(slot!=Slot.WEAPON)kit.add(item);
            CrabOptimizer.Result best=null;
            for(var style:kit.get(0).entry.styles){
                if(style.stance.share(skill)==0||!shared&&style.stance==TrainingMath.Stance.CONTROLLED)continue;
                var r=CrabOptimizer.score(kit,style,levels,skill,uptime,boost);
                if(best==null||r.xp>best.xp)best=r;
            }
            if(best!=null)out.add(new Option(item,q.price,best,false,q.assembly?List.of(q):List.of()));
        }
        out.sort(Comparator.comparingDouble((Option o)->o.result.xp).reversed().thenComparingLong(o->o.cost).thenComparingInt(o->o.item.entry.id));
        return List.copyOf(out);
    }
}
