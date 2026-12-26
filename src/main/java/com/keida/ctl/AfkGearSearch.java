package com.keida.ctl;

import com.keida.ctl.TrainingMath.Skill;
import com.keida.ctl.GearCatalog.*;
import com.keida.ctl.CrabOptimizer.*;
import com.keida.ctl.AfkTraining.Inputs;
import java.util.*;
import java.util.stream.Collectors;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;

/** Exhaustive within currently eligible owned/direct-price pool, with explicit cap.
 * No XP-only dominance: slower gear can have longer ready-supply duration.
 * No cross-weapon sharing of internal charge balances. */
final class AfkGearSearch extends KitWalk {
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
    private final Inputs input;
    private final double target;
    private final Map<Integer,Long> purchasePrices;
    private final Set<Integer> owned;
    private long scored,unknown;
    private AfkTraining.Result fastest,longest;
    private AfkGearSearch(Set<Integer> owned,Inputs input,double target,long limit,long budget,Map<Integer,Long> purchasePrices){
        super(limit,budget);
        if(!Double.isFinite(target)||target<=0||target>10)throw new IllegalArgumentException("bounds");
        this.owned=owned;this.input=input;this.target=target;this.purchasePrices=Map.copyOf(purchasePrices);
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
    static Result melee(List<Gear> pool,Set<Integer> owned,Levels lv,Skill skill,
                        boolean shared,Boost boost,boolean divine,double doses,
                        Inputs input,double target,long limit,List<UpgradePlanner.Quote> quotes,long budget,boolean compress){
        var prices=new HashMap<Integer,Long>();var combined=new ArrayList<>(pool);
        for(var q:quotes){
            int id=q.gear.entry.id;
            if(q.price>0&&q.price<Long.MAX_VALUE&&q.price<=budget&&!q.assembly&&ProgressionCandidates.directMelee(q.gear.entry,Set.of(id))){
                combined.add(q.gear);prices.put(id,q.price);
            }
        }
        var s=new AfkGearSearch(owned,input,target,limit,budget,prices);
        var slots=new EnumMap<Slot,List<Gear>>(Slot.class);
        var seen=new HashSet<Integer>();
        for(var g:combined)if((owned.contains(g.entry.id)||prices.containsKey(g.entry.id))&&lv.permits(g.entry)&&seen.add(g.entry.id))
            slots.computeIfAbsent(g.entry.slot,k->new ArrayList<>()).add(g);
        slots.values().forEach(list->list.sort(Comparator.comparingInt(g->g.entry.id)));
        slots.replaceAll((slot,rows)->slot==Slot.WEAPON?rows:
            ReadyCandidateFront.choices(rows,ReadyCandidateFront::melee,g->0,0,g->s.cost(g.entry.id),g->g.entry.id,compress));
        s.melee(slots,g->s.cost(g.entry.id),(kit,cost)->{
            var w=kit.get(0).entry;
            for(var stance:w.styles){
                if(stance.stance.share(skill)==0||!shared&&stance.stance==TrainingMath.Stance.CONTROLLED)continue;
                if(!s.visit())return;
                var p=CrabOptimizer.score(kit,stance,lv,skill,1,boost);
                int blessing=GearCatalog.fuel(w)==0?blessingPrayer(bestBlessing(owned,0)):0;
                String name=kit.stream().map(g->g.entry.name+" ["+g.entry.id+"]"+(owned.contains(g.entry.id)?"":" (buy)")).collect(Collectors.joining(", "))+" / "+stance.name;
                for(var profile:AfkTraining.melee(p,lv,skill,boost,divine,doses,blessing,true)){
                    s.evaluate(profile,name,w.id,0,0,0,cost);if(s.exhausted)return;
                }
            }
        });
        return s.result();
    }
    static Result style(Set<Integer> owned,Levels lv,boolean range,boolean potion,PrayerBonuses prayers,
                        Map<Integer,Long> prices,int selectedAmmo,Spell selectedSpell,
                        Inputs input,double target,long limit,Map<Integer,Long> direct,long budget,boolean compress){
        var s=new AfkGearSearch(owned,input,target,limit,budget,direct);
        var slots=new EnumMap<GearSlot,List<Item>>(GearSlot.class);
        for(var i:StyleIndex.of(range).ordered)if(i.eligible(lv,range)&&(owned.contains(i.id)||i.slot!=GearSlot.AMMO&&!i.thrown()&&ProgressionCandidates.directStyle(i,direct.keySet())&&s.cost(i.id)!=Long.MAX_VALUE&&s.cost(i.id)<=budget))
            slots.computeIfAbsent(i.slot,k->new ArrayList<>()).add(i);
        s.style(slots,range,lv,selectedAmmo,selectedSpell,
            (w,a)->(owned.contains(a.id)||!OWNED_QUEST_PROJECTILES.contains(a.id)&&(input.ready.getOrDefault("item:"+a.id,0L)>0||w.blowpipe()&&input.ready.getOrDefault("pool:darts:"+w.id+":"+a.id,0L)>0))&&a.eligible(lv,range),
            (w,rows)->ReadyCandidateFront.choices(rows,i->ReadyCandidateFront.style(i,w,range,true),i->0,0,i->s.cost(i.id),i->i.id,compress),
            i->s.cost(i.id),(kit,spell,cost)->s.score(kit,lv,range,potion,prayers,prices,spell,cost));
        return s.result();
    }
    private long cost(int id){
        if(owned.contains(id))return 0;
        long p=purchasePrices.getOrDefault(id,0L);
        return p>0?p:Long.MAX_VALUE;
    }
    private static int id(Map<GearSlot,Item> kit,GearSlot slot){var i=kit.get(slot);return i==null?0:i.id;}
    private void score(Map<GearSlot,Item> kit,Levels lv,boolean range,boolean potion,PrayerBonuses prayers,
            Map<Integer,Long> prices,Spell spell,long cost){
        var w=kit.get(GearSlot.WEAPON);
        var stances=range&&!defenceTraining(lv)&&!w.salamander()?List.of(RangedStance.RAPID,RangedStance.ACCURATE):List.of(RangedStance.AUTO);
        for(var stance:stances){
            if(!visit())return;
            var p=StyleScoring.score(kit,range,lv,potion,prayers,1,spell,0,prices,false,stance);
            if(p==null||manualCape(p,owned))continue;
            int blessing=freeAmmoSlot(p,range)?blessingPrayer(bestBlessing(owned,0)):0;
            String name=kit.values().stream().map(i->i.gear.getName()+" ["+i.id+"]"+(i.slot==GearSlot.AMMO||owned.contains(i.id)?"":" (buy)")).collect(Collectors.joining(", "))+" / "+p.attack()+" / "+stance;
            for(var profile:AfkTraining.style(p,lv,range,potion,prayers,blessing,prices,stance,true)){
                evaluate(profile,name,id(kit,GearSlot.WEAPON),id(kit,GearSlot.SHIELD),id(kit,GearSlot.CAPE),id(kit,GearSlot.AMMO),cost);if(exhausted)return;
            }
        }
    }
}
