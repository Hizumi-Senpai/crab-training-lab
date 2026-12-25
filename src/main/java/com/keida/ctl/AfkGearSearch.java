package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;

/** Exhaustive within currently eligible owned/direct-price pool, with explicit cap.
 * No XP-only dominance: slower gear can have longer ready-supply duration.
 * No cross-weapon sharing of internal charge balances. */
final class AfkGearSearch {
    static final long LIMIT=20_000;
    static final class Result {
        final boolean complete;
        final long visited,scored,unknown;
        final AfkTraining.Result fastest,longest;
        Result(boolean complete,long visited,long scored,long unknown,AfkTraining.Result fastest,AfkTraining.Result longest){
            this.complete=complete;this.visited=visited;this.scored=scored;this.unknown=unknown;
            this.fastest=complete?fastest:null;this.longest=complete?longest:null;
        }
    }
    private final AfkTraining.Inputs input;
    private final double target;
    private final long limit,budget;
    private final Map<Integer,Long> purchasePrices;
    private long visited,scored,unknown;
    private boolean exhausted;
    private AfkTraining.Result fastest,longest;
    private AfkGearSearch(AfkTraining.Inputs input,double target,long limit,long budget,Map<Integer,Long> purchasePrices){
        if(limit<=0||budget<0||!Double.isFinite(target)||target<=0||target>10)throw new IllegalArgumentException("bounds");
        this.input=input;this.target=target;this.limit=limit;this.budget=budget;this.purchasePrices=Map.copyOf(purchasePrices);
    }
    private boolean visit(){
        checkCancelled();
        if(visited>=limit){exhausted=true;return false;}visited++;return true;
    }
    private Result result(){return new Result(!exhausted,visited,scored,unknown,fastest,longest);}
    private void evaluate(AfkTraining.Profile p,String kit,int weapon,int tome,int cape,int ammo,long cost){
        if(!visit())return;
        var ready=new HashMap<String,Long>();
        for(var line:p.ledger.readyLines()){
            int owner=line.key.equals("pool:tome")?tome:line.key.equals("pool:quiver")?cape:weapon;
            String key=line.physical||line.key.startsWith("pool:crystal:")?line.key:line.key+":"+owner+(line.key.equals("pool:darts")?":"+ammo:"");
            ready.put(line.key,input.ready.getOrDefault(key,-1L));
        }
        var named=new AfkTraining.Profile(kit+" · "+p.label+" · "+cost+" GP equipment",p.xp,p.prayerPerHour,p.refreshMinutes,p.ledger,p.manual,p.healthOrDurabilityUnknown);
        var r=AfkTraining.evaluate(named,new AfkTraining.Inputs(input.resetMinutes,input.prayerPoints,input.otherMinutes,input.otherConfirmed,ready));
        scored++;
        if(!r.unknown.isEmpty()){unknown++;return;}
        if(r.qualifies(target)&&(fastest==null||r.profile.xp>fastest.profile.xp||
            r.profile.xp==fastest.profile.xp&&r.minutes>fastest.minutes))fastest=r;
        if(r.qualifies(0)&&(longest==null||r.minutes>longest.minutes||
            r.minutes==longest.minutes&&r.profile.xp>longest.profile.xp))longest=r;
    }
    static Result melee(List<CrabOptimizer.Gear> pool,Set<Integer> owned,GearCatalog.Levels lv,TrainingMath.Skill skill,
                        boolean shared,CrabOptimizer.Boost boost,boolean divine,double doses,
                        AfkTraining.Inputs input,double target,long limit){
        return melee(pool,owned,lv,skill,shared,boost,divine,doses,input,target,limit,List.of(),0);
    }
    static Result melee(List<CrabOptimizer.Gear> pool,Set<Integer> owned,GearCatalog.Levels lv,TrainingMath.Skill skill,
                        boolean shared,CrabOptimizer.Boost boost,boolean divine,double doses,
                        AfkTraining.Inputs input,double target,long limit,List<UpgradePlanner.Quote> quotes,long budget){
        return melee(pool,owned,lv,skill,shared,boost,divine,doses,input,target,limit,quotes,budget,true);
    }
    static Result melee(List<CrabOptimizer.Gear> pool,Set<Integer> owned,GearCatalog.Levels lv,TrainingMath.Skill skill,
                        boolean shared,CrabOptimizer.Boost boost,boolean divine,double doses,
                        AfkTraining.Inputs input,double target,long limit,List<UpgradePlanner.Quote> quotes,long budget,boolean compress){
        var prices=new HashMap<Integer,Long>();var combined=new ArrayList<>(pool);
        for(var q:quotes){
            int id=q.gear.entry.id;
            if(q.price>0&&q.price<Long.MAX_VALUE&&q.price<=budget&&!q.assembly&&ProgressionCandidates.directMelee(q.gear.entry,Set.of(id))){
                combined.add(q.gear);prices.put(id,q.price);
            }
        }
        var s=new AfkGearSearch(input,target,limit,budget,prices);
        var slots=new EnumMap<GearCatalog.Slot,List<CrabOptimizer.Gear>>(GearCatalog.Slot.class);
        var seen=new HashSet<Integer>();
        for(var g:combined)if((owned.contains(g.entry.id)||prices.containsKey(g.entry.id))&&lv.permits(g.entry)&&seen.add(g.entry.id))
            slots.computeIfAbsent(g.entry.slot,k->new ArrayList<>()).add(g);
        slots.values().forEach(list->list.sort(Comparator.comparingInt(g->g.entry.id)));
        slots.replaceAll((slot,rows)->slot==GearCatalog.Slot.WEAPON?rows:
            ReadyCandidateFront.choices(rows,ReadyCandidateFront::melee,g->0,0,g->s.cost(g.entry.id,owned),g->g.entry.id,compress));
        for(var w:slots.getOrDefault(GearCatalog.Slot.WEAPON,List.of())){
            if(!s.visit())break;
            var order=new ArrayList<GearCatalog.Slot>();
            for(var slot:GearCatalog.Slot.values())if(slot!=GearCatalog.Slot.WEAPON&&
                !(slot==GearCatalog.Slot.SHIELD&&w.entry.twoHanded)&&slots.containsKey(slot))order.add(slot);
            var kit=new ArrayList<CrabOptimizer.Gear>();kit.add(w);
            s.meleeWalk(kit,order,slots,0,lv,skill,shared,boost,divine,doses,owned,s.cost(w.entry.id,owned));
            if(s.exhausted)break;
        }
        return s.result();
    }
    private void meleeWalk(List<CrabOptimizer.Gear> kit,List<GearCatalog.Slot> order,
            Map<GearCatalog.Slot,List<CrabOptimizer.Gear>> slots,int depth,GearCatalog.Levels lv,
            TrainingMath.Skill skill,boolean shared,CrabOptimizer.Boost boost,boolean divine,double doses,Set<Integer> owned,long cost){
        if(!visit())return;
        if(depth==order.size()){
            var w=kit.get(0).entry;
            for(var stance:w.styles){
                if(stance.stance.share(skill)==0||!shared&&stance.stance==TrainingMath.Stance.CONTROLLED)continue;
                if(!visit())return;
                var p=CrabOptimizer.score(kit,stance,lv,skill,1,boost);
                int blessing=GearCatalog.fuel(w)==0?blessingPrayer(bestBlessing(owned,0)):0;
                String name=String.join(", ",kit.stream().map(g->g.entry.name+" ["+g.entry.id+"]"+(owned.contains(g.entry.id)?"":" (buy)")).collect(java.util.stream.Collectors.toList()))+" / "+stance.name;
                for(var profile:AfkTraining.melee(p,lv,skill,boost,divine,doses,blessing,true)){
                    evaluate(profile,name,w.id,0,0,0,cost);if(exhausted)return;
                }
            }
            return;
        }
        for(var g:slots.get(order.get(depth))){
            if(exhausted)return;
            if(g==null){meleeWalk(kit,order,slots,depth+1,lv,skill,shared,boost,divine,doses,owned,cost);continue;}
            long next=CraftingLedger.add(cost,cost(g.entry.id,owned));if(next>budget||next==Long.MAX_VALUE)continue;
            kit.add(g);meleeWalk(kit,order,slots,depth+1,lv,skill,shared,boost,divine,doses,owned,next);kit.remove(kit.size()-1);
        }
    }
    static Result style(Set<Integer> owned,GearCatalog.Levels lv,boolean range,boolean potion,PrayerBonuses prayers,
                        Map<Integer,Long> prices,int selectedAmmo,Spell selectedSpell,
                        AfkTraining.Inputs input,double target,long limit){
        return style(owned,lv,range,potion,prayers,prices,selectedAmmo,selectedSpell,input,target,limit,Map.of(),0);
    }
    static Result style(Set<Integer> owned,GearCatalog.Levels lv,boolean range,boolean potion,PrayerBonuses prayers,
                        Map<Integer,Long> prices,int selectedAmmo,Spell selectedSpell,
                        AfkTraining.Inputs input,double target,long limit,Map<Integer,Long> direct,long budget){
        return style(owned,lv,range,potion,prayers,prices,selectedAmmo,selectedSpell,input,target,limit,direct,budget,true);
    }
    static Result style(Set<Integer> owned,GearCatalog.Levels lv,boolean range,boolean potion,PrayerBonuses prayers,
                        Map<Integer,Long> prices,int selectedAmmo,Spell selectedSpell,
                        AfkTraining.Inputs input,double target,long limit,Map<Integer,Long> direct,long budget,boolean compress){
        var s=new AfkGearSearch(input,target,limit,budget,direct);var index=StyleIndex.of(range);
        var slots=new EnumMap<GearSlot,List<Item>>(GearSlot.class);
        for(var i:index.ordered)if(i.eligible(lv,range)&&(owned.contains(i.gear.getId())||i.gear.getSlot()!=GearSlot.AMMO&&!i.thrown()&&ProgressionCandidates.directStyle(i,direct.keySet())&&s.cost(i.gear.getId(),owned)!=Long.MAX_VALUE&&s.cost(i.gear.getId(),owned)<=budget))
            slots.computeIfAbsent(i.gear.getSlot(),k->new ArrayList<>()).add(i);
        for(var w:slots.getOrDefault(GearSlot.WEAPON,List.of())){
            if(!s.visit())break;
            if(range&&w.selfAmmo()&&selectedAmmo!=0)continue;
            var ammo=new ArrayList<Item>();
            if(range&&!w.selfAmmo()||w.salamander()){
                for(var a:index.projectiles(w))if((owned.contains(a.gear.getId())||!OWNED_QUEST_PROJECTILES.contains(a.gear.getId())&&(input.ready.getOrDefault("item:"+a.gear.getId(),0L)>0||w.blowpipe()&&input.ready.getOrDefault("pool:darts:"+w.gear.getId()+":"+a.gear.getId(),0L)>0))&&
                    a.eligible(lv,range)&&(!range||selectedAmmo==0||selectedAmmo==a.gear.getId()))ammo.add(a);
                if(ammo.isEmpty())continue;
            }
            var spells=range?List.<Spell>of():StyleIndex.casts(w,lv,selectedSpell);
            if(!range&&(w.powered()?selectedSpell!=null:spells.isEmpty()))continue;
            var order=new ArrayList<GearSlot>();
            for(var slot:GearSlot.values())if(slot!=GearSlot.WEAPON&&slot!=GearSlot.AMMO&&
                !(slot==GearSlot.SHIELD&&w.gear.isTwoHanded())&&slots.containsKey(slot))order.add(slot);
            var kit=new EnumMap<GearSlot,Item>(GearSlot.class);kit.put(GearSlot.WEAPON,w);
            var local=new EnumMap<GearSlot,List<Item>>(GearSlot.class);
            for(var slot:order){
                var rows=new ArrayList<Item>();
                for(var i:slots.get(slot))if(supportsWeapon(i,w,range))rows.add(i);
                local.put(slot,ReadyCandidateFront.choices(rows,i->ReadyCandidateFront.style(i,w,range,true),
                    i->0,0,i->s.cost(i.gear.getId(),owned),i->i.gear.getId(),compress));
            }
            s.styleWalk(kit,order,local,0,lv,range,potion,prayers,prices,ammo,spells,owned,s.cost(w.gear.getId(),owned));
            if(s.exhausted)break;
        }
        return s.result();
    }
    private void styleWalk(EnumMap<GearSlot,Item> kit,List<GearSlot> order,Map<GearSlot,List<Item>> slots,int depth,
            GearCatalog.Levels lv,boolean range,boolean potion,PrayerBonuses prayers,Map<Integer,Long> prices,
            List<Item> ammo,List<Spell> spells,Set<Integer> owned,long cost){
        if(!visit())return;
        if(depth==order.size()){
            if(!ammo.isEmpty()){
                for(var a:ammo){kit.put(GearSlot.AMMO,a);styleLeaf(kit,lv,range,potion,prayers,prices,null,owned,cost);if(exhausted)break;}
                kit.remove(GearSlot.AMMO);
            }else if(spells.isEmpty())styleLeaf(kit,lv,range,potion,prayers,prices,null,owned,cost);
            else for(var spell:spells){styleLeaf(kit,lv,range,potion,prayers,prices,spell,owned,cost);if(exhausted)break;}
            return;
        }
        var slot=order.get(depth);
        for(var i:slots.get(slot)){
            if(exhausted)break;
            if(i==null){kit.remove(slot);styleWalk(kit,order,slots,depth+1,lv,range,potion,prayers,prices,ammo,spells,owned,cost);continue;}
            long next=CraftingLedger.add(cost,cost(i.gear.getId(),owned));if(next>budget||next==Long.MAX_VALUE)continue;
            kit.put(slot,i);styleWalk(kit,order,slots,depth+1,lv,range,potion,prayers,prices,ammo,spells,owned,next);
        }
        kit.remove(slot);
    }
    private long cost(int id,Set<Integer> owned){
        if(owned.contains(id))return 0;
        long p=purchasePrices.getOrDefault(id,0L);
        return p>0?p:Long.MAX_VALUE;
    }
    private static int id(Map<GearSlot,Item> kit,GearSlot slot){var i=kit.get(slot);return i==null?0:i.gear.getId();}
    private void styleLeaf(Map<GearSlot,Item> kit,GearCatalog.Levels lv,boolean range,boolean potion,PrayerBonuses prayers,
            Map<Integer,Long> prices,Spell spell,Set<Integer> owned,long cost){
        var w=kit.get(GearSlot.WEAPON);
        var stances=range&&!defenceTraining(lv)&&!w.salamander()?List.of(RangedStance.RAPID,RangedStance.ACCURATE):List.of(RangedStance.AUTO);
        for(var stance:stances){
            if(!visit())return;
            var p=score(kit,range,lv,potion,prayers,1,spell,0,prices,false,stance);
            if(p==null||manualCape(p,owned))continue;
            int blessing=freeAmmoSlot(p,range)?blessingPrayer(bestBlessing(owned,0)):0;
            String name=String.join(", ",kit.values().stream().map(i->i.gear.getName()+" ["+i.gear.getId()+"]"+(i.gear.getSlot()==GearSlot.AMMO||owned.contains(i.gear.getId())?"":" (buy)")).collect(java.util.stream.Collectors.toList()))+" / "+p.attack()+" / "+stance;
            for(var profile:AfkTraining.style(p,lv,range,potion,prayers,blessing,prices,stance,true)){
                evaluate(profile,name,id(kit,GearSlot.WEAPON),id(kit,GearSlot.SHIELD),id(kit,GearSlot.CAPE),id(kit,GearSlot.AMMO),cost);if(exhausted)return;
            }
        }
    }
}
