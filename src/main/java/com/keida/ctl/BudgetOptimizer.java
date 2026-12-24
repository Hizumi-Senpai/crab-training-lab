package com.keida.ctl;

import java.util.*;
import java.util.concurrent.CancellationException;
import static com.keida.ctl.GearCatalog.*;

/** Gross-cost, skill-first loadout search. No sale proceeds, no automatic purchases. */
final class BudgetOptimizer {
    // Fail explicitly rather than silently truncate the search on pathological inputs.
    private static final int MAX_EXPANSION=500_000;
    private static final long MAX_SCORES=1_000_000;
    static final class Plan {
        final CrabOptimizer.Result result;
        final long cost;
        final List<UpgradePlanner.Quote> purchases;
        Plan(CrabOptimizer.Result r,long cost,List<UpgradePlanner.Quote> purchases){
            result=r;this.cost=cost;this.purchases=List.copyOf(purchases);
        }
        double gain(double baseline){return result.xp-baseline;}
    }
    static final class Choice {
        final CrabOptimizer.Gear gear;
        final long price;
        Choice(CrabOptimizer.Gear gear,long price){this.gear=gear;this.price=price;}
    }
    private static final class State {
        final int attack,strength,moon,inq,obsidian;
        final long cost;
        final List<Choice> kit;
        State(int a,int s,int m,int q,int o,long cost,List<Choice> kit){
            attack=a;strength=s;moon=m;inq=q;obsidian=o;this.cost=cost;this.kit=kit;
        }
        int group(){return (moon*6+inq)*4+obsidian;}
        State add(Choice c,Damage d,boolean moonRelevant,boolean obsidianRelevant) {
            var g=c.gear;var next=new ArrayList<>(kit);next.add(c);
            return new State(attack+g.attack(d),strength+g.str,moon+(moonRelevant&&g.entry.moon?1:0),
                inq+(d==Damage.CRUSH?inquisitorUnits(g.entry):0),obsidian+(obsidianRelevant?obsidianPiece(g.entry):0),cost+c.price,next);
        }
    }
    private static void check(){if(Thread.currentThread().isInterrupted())throw new CancellationException();}
    // Within an identical set-effect signature, keep only non-dominated
    // cost/attack/strength states. Sort ascending cost, then descending stats.
    // Fenwick prefix maximum over descending attack coordinates gives O(n log n).
    private static List<State> prune(List<State> states) {
        Map<Integer,List<State>> groups=new TreeMap<>();
        for(var s:states)groups.computeIfAbsent(s.group(),k->new ArrayList<>()).add(s);
        var out=new ArrayList<State>();
        for(var group:groups.values()){
            check();
            int[] attacks=group.stream().mapToInt(s->s.attack).distinct().sorted().toArray();
            int[] tree=new int[attacks.length+1];Arrays.fill(tree,Integer.MIN_VALUE);
            group.sort(Comparator.comparingLong((State s)->s.cost)
                .thenComparing(Comparator.comparingInt((State s)->s.attack).reversed())
                .thenComparing(Comparator.comparingInt((State s)->s.strength).reversed()));
            for(var s:group){
                int pos=attacks.length-Arrays.binarySearch(attacks,s.attack),best=Integer.MIN_VALUE;
                for(int i=pos;i>0;i-=i&-i)best=Math.max(best,tree[i]);
                if(best>=s.strength)continue;
                out.add(s);
                for(int i=pos;i<tree.length;i+=i&-i)tree[i]=Math.max(tree[i],s.strength);
            }
        }
        return out;
    }
    private static List<State> accessoryFront(Map<Slot,List<Choice>> by,Damage d,boolean two,long budget,boolean moonRelevant,boolean obsidianRelevant) {
        List<State> front=List.of(new State(0,0,0,0,0,0,List.of()));
        for(var slot:Slot.values()){
            check();
            if(slot==Slot.WEAPON||two&&slot==Slot.SHIELD)continue;
            var next=new ArrayList<State>();
            for(var s:front){
                check();next.add(s);
                for(var c:by.getOrDefault(slot,List.of())){
                    if(c.price>budget-s.cost)continue;
                    if(next.size()>=MAX_EXPANSION)throw new IllegalStateException("Budget search too large; narrow the budget or candidate pool.");
                    next.add(s.add(c,d,moonRelevant,obsidianRelevant));
                }
            }
            front=prune(next);
        }
        return front;
    }
    static List<Plan> optimize(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget) {
        return search(owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,null);
    }
    static final class SearchResult {
        final List<Plan> frontier,weapons;
        SearchResult(List<Plan> frontier,List<Plan> weapons){this.frontier=List.copyOf(frontier);this.weapons=List.copyOf(weapons);}
    }
    static SearchResult detailed(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget){
        Map<String,Plan> perWeapon=new TreeMap<>();
        var frontier=search(owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,perWeapon);
        return new SearchResult(frontier,sortedWeapons(perWeapon));
    }
    static List<Plan> byWeapon(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget){
        Map<String,Plan> perWeapon=new TreeMap<>();
        search(owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,perWeapon);
        return sortedWeapons(perWeapon);
    }
    private static List<Plan> sortedWeapons(Map<String,Plan> perWeapon){
        var out=new ArrayList<>(perWeapon.values());
        out.sort(Comparator.comparingDouble((Plan p)->p.result.xp).reversed().thenComparingLong(p->p.cost));
        return List.copyOf(out);
    }
    private static List<Plan> search(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget,Map<String,Plan> perWeapon){
        if(budget<0)throw new IllegalArgumentException("negative budget");
        // Existing scanned items cost zero. A stat-equivalent owned alias blocks
        // purchasing the same item; unknown/unpriced gear is not assumed free.
        var ownedEquivalents=new HashSet<Integer>();
        for(int id:ownedIds)ownedEquivalents.add(equivalentId(id));
        Map<Integer,Choice> choices=new TreeMap<>();
        for(var g:owned){ownedEquivalents.add(equivalentId(g.entry.id));if(levels.permits(g.entry))choices.put(g.entry.id,new Choice(g,0));}
        if(budget>0)for(var q:quotes){
            var g=q.gear;
            if(q.price<=0||q.price>budget||!levels.permits(g.entry)||ownedEquivalents.contains(equivalentId(g.entry.id)))continue;
            choices.merge(g.entry.id,new Choice(g,q.price),(a,b)->a.price<=b.price?a:b);
        }
        var by=new EnumMap<Slot,List<Choice>>(Slot.class);
        for(var c:choices.values())by.computeIfAbsent(c.gear.entry.slot,k->new ArrayList<>()).add(c);
        Map<String,List<State>> cache=new HashMap<>();
        // Map of actual gross cost to fastest setup; then remove inferior cost/rate points.
        TreeMap<Long,Plan> rates=new TreeMap<>();
        long scores=0;
        for(var w:by.getOrDefault(Slot.WEAPON,List.of())){
            check();
            for(var style:w.gear.entry.styles){
                if(style.stance.share(skill)==0||!shared&&style.stance==TrainingMath.Stance.CONTROLLED)continue;
                String name=w.gear.entry.name.toLowerCase(Locale.ROOT);
                boolean moonRelevant=name.contains("dual macuahuitl");
                boolean obsidianRelevant=List.of("tzhaar-ket-em","tzhaar-ket-om","toktz-xil-ak","toktz-xil-ek","toktz-mej-tal").stream().anyMatch(name::contains);
                String key=style.damage.name()+"|"+w.gear.entry.twoHanded+"|"+moonRelevant+"|"+obsidianRelevant;
                var front=cache.computeIfAbsent(key,k->accessoryFront(by,style.damage,w.gear.entry.twoHanded,budget,moonRelevant,obsidianRelevant));
                for(var s:front){
                    check();if(s.cost>budget-w.price)continue;
                    if(++scores>MAX_SCORES)throw new IllegalStateException("Budget search too large; narrow the budget or candidate pool.");
                    long cost=s.cost+w.price;
                    var kit=new ArrayList<CrabOptimizer.Gear>();kit.add(w.gear);
                    for(var c:s.kit)kit.add(c.gear);
                    var r=CrabOptimizer.score(kit,style,levels,skill,uptime,boost);
                    String family=w.gear.entry.name;
                    var previous=perWeapon==null?null:perWeapon.get(family);
                    boolean weaponBetter=perWeapon!=null&&(previous==null||previous.result.xp<r.xp||
                        previous.result.xp==r.xp&&previous.cost>cost);
                    var old=rates.get(cost);
                    var cheaper=rates.lowerEntry(cost);
                    boolean frontierBetter=(old==null||old.result.xp<r.xp)&&(cheaper==null||cheaper.getValue().result.xp<r.xp);
                    if(!weaponBetter&&!frontierBetter)continue;
                    var buy=new ArrayList<UpgradePlanner.Quote>();
                    if(w.price>0)buy.add(new UpgradePlanner.Quote(w.gear,w.price));
                    for(var c:s.kit)if(c.price>0)buy.add(new UpgradePlanner.Quote(c.gear,c.price));
                    if(weaponBetter)perWeapon.put(family,new Plan(r,cost,buy));
                    if(!frontierBetter)continue;
                    rates.put(cost,new Plan(r,cost,buy));
                    for(var it=rates.tailMap(cost,false).entrySet().iterator();it.hasNext();){
                        var e=it.next();if(e.getValue().result.xp<=r.xp)it.remove();else break;
                    }
                }
            }
        }
        return List.copyOf(rates.values());
    }
}
