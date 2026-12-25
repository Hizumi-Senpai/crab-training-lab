package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.DpsCalculator;
import com.bestdps.calc.RollMath;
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
        final long price;final boolean assembly;
        Choice(CrabOptimizer.Gear gear,long price){this(gear,price,false);}
        Choice(CrabOptimizer.Gear gear,long price,boolean assembly){this.gear=gear;this.price=price;this.assembly=assembly;}
    }
    private static final class State {
        final int attack,strength,moon,inq,obsidian,voidMask;
        final long cost;
        final List<Choice> kit;
        State(int a,int s,int m,int q,int o,int v,long cost,List<Choice> kit){
            attack=a;strength=s;moon=m;inq=q;obsidian=o;voidMask=v;this.cost=cost;this.kit=kit;
        }
        int group(){return ((moon*6+inq)*4+obsidian)*256+voidMask;}
        State add(Choice c,Damage d,boolean moonRelevant,boolean obsidianRelevant,int dharokRelevant,boolean scaled) {
            var g=c.gear;var next=new ArrayList<>(kit);next.add(c);
            return new State(attack+g.attack(d),strength+g.frontierStrength(scaled),moon+(moonRelevant&&g.entry.moon?1:0),
                inq+(d==Damage.CRUSH?inquisitorUnits(g.entry):0),obsidian+(obsidianRelevant?obsidianPiece(g.entry):0),voidMask|voidPiece(g.entry)|relevantBarrowsPiece(g.entry,dharokRelevant)|(obsidianRelevant?berserkerEffect(g.entry):0),cost+c.price,next);
        }
    }
    private static void check(){if(Thread.currentThread().isInterrupted())throw new CancellationException();}
    // Within an identical set-effect signature, keep only non-dominated
    // cost/attack/strength states. Sort ascending cost, then descending stats.
    // Fenwick prefix maximum over descending attack coordinates gives O(n log n).
    private static List<State> prune(List<State> states) {return prune(states,false);}
    private static int completedGroup(State s){
        // No slots remain, so partial set pieces cannot activate a set.
        int mask=((s.voidMask&15)==15?15:0)|((s.voidMask&112)==112?112:0)|(s.voidMask&128);
        return (((s.moon==3?3:0)*6+s.inq)*4+(s.obsidian==3?3:0))*256+mask;
    }
    private static List<State> prune(List<State> states,boolean completed) {
        Map<Integer,List<State>> groups=new TreeMap<>();
        for(var s:states)groups.computeIfAbsent(completed?completedGroup(s):s.group(),k->new ArrayList<>()).add(s);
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
    private static List<State> accessoryFront(Map<Slot,List<Choice>> by,Damage d,boolean two,long budget,boolean moonRelevant,boolean obsidianRelevant,int dharokRelevant,boolean scaled) {
        List<State> front=List.of(new State(0,0,0,0,0,0,0,List.of()));
        for(var slot:Slot.values()){
            check();
            if(slot==Slot.WEAPON||two&&slot==Slot.SHIELD)continue;
            // Exact local Pareto reduction before forming the Cartesian product.
            // Group by the same effect signature used in the full frontier so
            // no cheaper/weaker piece with a unique set effect is discarded.
            var empty=new State(0,0,0,0,0,0,0,List.of());
            var local=new ArrayList<State>();local.add(empty);
            for(var c:by.getOrDefault(slot,List.of()))if(c.price<=budget)
                local.add(empty.add(c,d,moonRelevant,obsidianRelevant,dharokRelevant,scaled));
            var choices=new ArrayList<Choice>();
            for(var st:prune(local))if(!st.kit.isEmpty())choices.add(st.kit.get(0));
            var next=new ArrayList<State>();
            for(var s:front){
                check();next.add(s);
                for(var c:choices){
                    if(c.price>budget-s.cost)continue;
                    if(next.size()>=MAX_EXPANSION)throw new IllegalStateException("Budget search too large; narrow the budget or candidate pool.");
                    next.add(s.add(c,d,moonRelevant,obsidianRelevant,dharokRelevant,scaled));
                }
            }
            front=prune(next);
        }
        return prune(front,true);
    }
    static List<Plan> optimize(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget) {
        return search(owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,null,false);
    }
    static final class SearchResult {
        final List<Plan> frontier,weapons;
        SearchResult(List<Plan> frontier,List<Plan> weapons){this.frontier=List.copyOf(frontier);this.weapons=List.copyOf(weapons);}
    }
    static SearchResult detailed(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget){return detailed(owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,false);}
    static SearchResult detailed(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget,boolean futureLevels){
        Map<String,Plan> perWeapon=new TreeMap<>();
        var frontier=search(owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,perWeapon,futureLevels);
        return new SearchResult(frontier,sortedWeapons(perWeapon));
    }
    static List<Plan> byWeapon(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget){return byWeapon(owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,false);}
    static List<Plan> byWeapon(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget,boolean futureLevels){
        Map<String,Plan> perWeapon=new TreeMap<>();
        search(owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,perWeapon,futureLevels);
        return sortedWeapons(perWeapon);
    }
    private static List<Plan> sortedWeapons(Map<String,Plan> perWeapon){
        var out=new ArrayList<>(perWeapon.values());
        out.sort(Comparator.comparingDouble((Plan p)->p.result.xp).reversed().thenComparingLong(p->p.cost));
        return List.copyOf(out);
    }
    // Ordinary metal weapons have no weapon-specific normal-attack modifier
    // at the crab. Their special attacks are not part of this model. Only
    // reduce the global optimum search; keep every family for inspection.
    private static final Set<String> ORDINARY_CRAB_WEAPONS=Set.of(
        "goblin paint cannon","ham joint","swift blade","mystic cards",
        "bone spear","bone club","training shortsword","barb-tail harpoon","iron sickle",
        "guthix mjolnir","saradomin mjolnir","zamorak mjolnir",
        "silverlight","darklight","wolfbane","keris partisan","keris partisan of breaching",
        "keris partisan of corruption","keris partisan of the sun","blue moon spear",
        "wooden spoon","egg whisk","spork","spatula","frying pan","skewer","rolling pin","kitchen knife","meat tenderiser","cleaver","pharaoh's sceptre","merfolk trident","amy's saw","rod of ivandis","blurite sword","dramen staff","machete","opal machete","jade machete","red topaz machete","silver sickle", "silver sickle (b)","emerald sickle (b)","enchanted emerald sickle (b)","ruby sickle (b)","enchanted ruby sickle (b)","diamond sickle (b)","enchanted diamond sickle (b)","heavy casket","imcando hammer","bruma torch","golden tench","cattleprod","dark dagger","glowing dagger","cursed goblin staff",
        "assorted flowers","red flowers","blue flowers","yellow flowers","purple flowers","orange flowers","mixed flowers","white flowers","black flowers","trollweiss","rubber chicken",
        "katana","nunchaku","dual sai","wilderness sword 1","wilderness sword 2","wilderness sword 3","wilderness sword 4",
        "crystal axe","crystal pickaxe","crystal harpoon","crystal felling axe","noose wand","magic secateurs","swamp lizard","orange salamander","red salamander","black salamander","tecu salamander","viggora's chainmace","ursine chainmace");
    private static boolean ordinaryWeapon(Entry e){
        String name=e.name.toLowerCase(Locale.ROOT);
        // Explicitly reviewed direct-attack families only. Crab is not a
        // demon/kalphite/vampyre, and cast-triggered melee is outside this query.
        return e.mechanic==Mechanic.NORMAL&&(ORDINARY_CRAB_WEAPONS.contains(name)||e.id==34027||e.id==33722||e.id==34766||e.id>=6773&&e.id<=6779||e.id>=13141&&e.id<=13144||name.endsWith(" staff of collection")||name.matches(
            "(bronze|iron|steel|black|mithril|adamant|rune|dragon|3rd age|white) (dagger|shortsword|longsword|scimitar|mace|battleaxe|warhammer|2h sword|claws|spear|axe|pickaxe|felling axe|hasta|halberd)"));
    }
    private static boolean dominatedEquivalentStance(Choice w,Style style,List<Choice> weapons,boolean globalOnly){
        // Same canonical functional family (including poison/ornament aliases)
        // is sufficient even for detailed per-family search. Preserve distinct
        // charged/degraded IDs unless the catalog explicitly marks equivalence.
        int canonical=equivalentId(w.gear.entry.id);
        boolean ordinary=globalOnly&&ordinaryWeapon(w.gear.entry);
        for(var other:weapons){
            if(other==w||other.price>w.price||other.gear.entry.twoHanded!=w.gear.entry.twoHanded
                ||other.gear.entry.ticks!=w.gear.entry.ticks||other.gear.entry.mechanic!=w.gear.entry.mechanic
                ||other.gear.attack(style.damage)<w.gear.attack(style.damage)||other.gear.str<w.gear.str)continue;
            boolean equivalent=canonical==equivalentId(other.gear.entry.id)&&w.gear.entry.name.equals(other.gear.entry.name);
            if(!equivalent&&!(ordinary&&ordinaryWeapon(other.gear.entry)))continue;
            if(other.price==w.price&&other.gear.attack(style.damage)==w.gear.attack(style.damage)
                &&other.gear.str==w.gear.str&&other.gear.entry.id>=w.gear.entry.id)continue;
            if(other.gear.entry.styles.stream().anyMatch(st->st.damage==style.damage&&st.stance==style.stance))return true;
        }
        return false;
    }
    // For reviewed one-hit ordinary weapons, even a guaranteed hit cannot
    // exceed this rate. Allow the full Inquisitor bonus on every crush setup
    // (including incomplete sets) to remain conservative about aliases.
    static double ordinaryCeiling(Entry weapon,Style style,int strength,boolean fullVoid,
            Levels levels,TrainingMath.Skill skill,double uptime,CrabOptimizer.Boost boost){
        int stance=style.stance==TrainingMath.Stance.AGGRESSIVE?3:style.stance==TrainingMath.Stance.CONTROLLED?1:0;
        int effective=RollMath.effectiveDamageLevel(boost.level(levels.strength),boost.strength,stance);
        if(fullVoid)effective=effective*11/10;
        int max=RollMath.maxHitFromEffective(effective,strength);
        if(style.damage==Damage.CRUSH)max=max*205/200;
        return TrainingMath.xpPerHour(skill,style.stance,RollMath.expectedHit(1,0,max,1)/(weapon.ticks*.6),.875,uptime);
    }
    static double ordinaryAccuracyCeiling(Entry weapon,Style style,int attack,int strength,boolean fullVoid,
            Levels levels,TrainingMath.Skill skill,double uptime,CrabOptimizer.Boost boost){
        int stance=style.stance==TrainingMath.Stance.ACCURATE?3:style.stance==TrainingMath.Stance.CONTROLLED?1:0;
        int effective=RollMath.effectiveLevel(boost.level(levels.attack),boost.accuracy,stance);
        if(fullVoid)effective=effective*11/10;
        long roll=RollMath.attackRoll(effective,attack);
        if(style.damage==Damage.CRUSH&&roll>0)roll=roll*205/200;
        double accuracy=RollMath.normalAccuracy(roll,DpsCalculator.DEFENCE_ROLL);
        return ordinaryCeiling(weapon,style,strength,fullVoid,levels,skill,uptime,boost)*accuracy;
    }
    static Map<Slot,List<Choice>> eligibleChoices(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,Levels levels,long budget,boolean futureLevels){
        if(budget<0)throw new IllegalArgumentException("negative budget");
        // Existing scanned items cost zero. A stat-equivalent owned alias blocks
        // purchasing the same item; unknown/unpriced gear is not assumed free.
        var ownedEquivalents=new HashSet<Integer>();
        for(int id:ownedIds)ownedEquivalents.add(equivalentId(id));
        Map<Integer,Choice> choices=new TreeMap<>();
        for(var g:owned){ownedEquivalents.add(equivalentId(g.entry.id));if(CollectionRank.permits(levels,g.entry)&&(futureLevels||levels.permits(g.entry)))choices.put(g.entry.id,new Choice(g,0));}
        if(budget>0)for(var q:quotes){
            var g=q.gear;
            if(!CollectionRank.permits(levels,g.entry)||!q.actionable()||q.price>budget||!futureLevels&&!levels.permits(g.entry)||ownedEquivalents.contains(equivalentId(g.entry.id)))continue;
            choices.merge(g.entry.id,new Choice(g,q.price,q.assembly),(a,b)->a.price<=b.price?a:b);
        }
        var by=new EnumMap<Slot,List<Choice>>(Slot.class);
        for(var c:choices.values())by.computeIfAbsent(c.gear.entry.slot,k->new ArrayList<>()).add(c);
        return by;
    }
    private static List<Plan> search(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget,Map<String,Plan> perWeapon,boolean futureLevels){
        var by=eligibleChoices(owned,ownedIds,quotes,levels,budget,futureLevels);
        Map<String,List<State>> cache=new HashMap<>();
        // Map of actual gross cost to fastest setup; then remove inferior cost/rate points.
        TreeMap<Long,Plan> rates=new TreeMap<>();
        long scores=0;
        var weapons=new ArrayList<>(by.getOrDefault(Slot.WEAPON,List.of()));
        // Visit likely strong weapons first to establish a tight incumbent.
        // This is ordering only; the same exact Pareto and ceiling rules apply.
        weapons.sort(Comparator.comparingDouble((Choice c)->(c.gear.str+80.0)/Math.max(1,c.gear.entry.ticks)).reversed().thenComparingInt(c->c.gear.entry.id));
        for(var w:weapons){
            check();
            var seenStances=new HashSet<String>();
            for(var style:w.gear.entry.styles){
                if(!obligator(w.gear.entry)&&!seenStances.add(style.damage.name()+":"+style.stance.name()))continue;
                if(style.stance.share(skill)==0||!shared&&style.stance==TrainingMath.Stance.CONTROLLED)continue;
                if(dominatedEquivalentStance(w,style,weapons,perWeapon==null))continue;
                String name=w.gear.entry.name.toLowerCase(Locale.ROOT);
                boolean moonRelevant=name.contains("dual macuahuitl");
                boolean obsidianRelevant=obsidianWeapon(w.gear.entry);
                int dharokRelevant=verac(w.gear.entry)?2:dharok(w.gear.entry)&&dharokHp(levels)<levels.hp?1:0;
                String key=style.damage.name()+"|"+w.gear.entry.twoHanded+"|"+moonRelevant+"|"+obsidianRelevant+"|"+dharokRelevant;
                var front=cache.computeIfAbsent(key,k->accessoryFront(by,style.damage,w.gear.entry.twoHanded,budget,moonRelevant,obsidianRelevant,dharokRelevant,false));
                if(bulwark(w.gear.entry)){
                    var both=new ArrayList<>(front);
                    both.addAll(cache.computeIfAbsent(key+"|defence",k->accessoryFront(by,style.damage,w.gear.entry.twoHanded,budget,moonRelevant,obsidianRelevant,dharokRelevant,true)));
                    front=both;
                }
                // The full accessory frontier is sorted by effect signature,
                // then cost. For each final exact signature retain cheapest
                // candidate; pruning already guarantees that in this front.
                boolean bounded=ordinaryWeapon(w.gear.entry);
                for(var s:front){
                    check();if(s.cost>budget-w.price)continue;
                    long cost=s.cost+w.price;
                    if(bounded){
                        var incumbent=rates.floorEntry(cost);
                        var familyBest=perWeapon==null?null:perWeapon.get(w.gear.entry.name);
                        if(incumbent!=null&&(perWeapon==null||familyBest!=null)){
                            double upper=ordinaryAccuracyCeiling(w.gear.entry,style,w.gear.attack(style.damage)+s.attack,w.gear.str+s.strength,(s.voidMask&15)==15,levels,skill,uptime,boost);
                            if(upper+1e-8<incumbent.getValue().result.xp&&(perWeapon==null||upper+1e-8<familyBest.result.xp))continue;
                        }
                    }
                    if(++scores>MAX_SCORES)throw new IllegalStateException("Budget search too large at "+w.gear.entry.name+"; narrow the budget or candidate pool.");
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
                    if(w.price>0||w.assembly)buy.add(new UpgradePlanner.Quote(w.gear,w.price,w.assembly));
                    for(var c:s.kit)if(c.price>0||c.assembly)buy.add(new UpgradePlanner.Quote(c.gear,c.price,c.assembly));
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
