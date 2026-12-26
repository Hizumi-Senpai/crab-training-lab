package com.keida.ctl;

import com.keida.ctl.UpgradePlanner.Quote;
import com.keida.ctl.TrainingMath.*;
import com.keida.ctl.CrabOptimizer.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.function.*;
import static com.keida.ctl.GearCatalog.*;

/** Gross-cost, skill-first loadout search. No sale proceeds, no automatic purchases. */
final class BudgetOptimizer {
    // Fail explicitly rather than silently truncate the search on pathological inputs.
    private static final int MAX_KITS=500_000;
    private static final long MAX_SCORES=1_000_000;
    static final class Plan {
        final CrabOptimizer.Result result;
        final long cost;
        final List<Quote> purchases;
        Plan(CrabOptimizer.Result r,long cost,List<Quote> purchases){
            result=r;this.cost=cost;this.purchases=List.copyOf(purchases);
        }
        double gain(double baseline){return result.xp-baseline;}
    }
    static final class Choice {
        final Gear gear;
        final long price;final boolean assembly;
        Choice(Gear gear,long price){this(gear,price,false);}
        Choice(Gear gear,long price,boolean assembly){this.gear=gear;this.price=price;this.assembly=assembly;}
    }
    /** A partial accessory kit, linked so that candidates need no list copy. */
    private static final class State {
        static final State EMPTY=new State(null,null,0,0,0,0,0);
        final State rest;final Choice last;
        final int attack,strength,group,owned,source;
        final long cost;
        State(State rest,Choice last,int attack,int strength,int group,long cost,int source){
            this.rest=rest;this.last=last;this.attack=attack;this.strength=strength;this.group=group;this.cost=cost;this.source=source;
            // On equal stats and cost, keep wearing what the player already owns.
            owned=last==null?0:rest.owned+free(last);
        }
        List<Choice> kit(){
            var kit=new LinkedList<Choice>();
            for(var s=this;s.last!=null;s=s.rest)kit.addFirst(s.last);
            return kit;
        }
        // No slots remain, so partial set pieces cannot activate a set.
        int completed(){
            int mask=group%256,sets=group/256,moon=sets/24,inq=sets/4%6,obsidian=sets%4;
            mask=((mask&15)==15?15:0)|((mask&112)==112?112:0)|(mask&128);
            return (((moon==3?3:0)*6+inq)*4+(obsidian==3?3:0))*256+mask;
        }
    }
    private static int free(Choice c){return c.price==0&&!c.assembly?1:0;}
    /** Set effects of a kit as one number. Each slot adds its own part. */
    private static int effects(Entry e,Damage d,boolean moon,boolean obsidian,int dharok){
        int inq=d==Damage.CRUSH?inquisitorUnits(e):0;
        return (((moon&&e.moon?1:0)*6+inq)*4+(obsidian?obsidianPiece(e):0))*256
            +(voidPiece(e)|relevantBarrowsPiece(e,dharok)|(obsidian?berserkerEffect(e):0));
    }
    private static void check(){if(Thread.currentThread().isInterrupted())throw new CancellationException();}
    private static final Comparator<State> ORDER=(a,b)->{
        if(a.cost!=b.cost)return a.cost<b.cost?-1:1;
        if(a.attack!=b.attack)return b.attack-a.attack;
        if(a.strength!=b.strength)return b.strength-a.strength;
        return a.owned!=b.owned?b.owned-a.owned:a.source-b.source;
    };
    /** Best Strength bonus so far at each attack bonus or better. */
    private static final class Best {
        private static final int RANGE=2048,OFFSET=1024;
        private final int[] tree=new int[RANGE+1];
        /** False when something no dearer is at least as good in both bonuses. */
        boolean add(int attack,int strength){
            int pos=RANGE-(attack+OFFSET),best=Integer.MIN_VALUE;
            if(pos<1||pos>RANGE)throw new IllegalArgumentException("attack bonus");
            for(int i=pos;i>0;i-=i&-i)best=Math.max(best,tree[i]);
            strength+=1<<20; // so that zero means "nothing yet"
            if(best>=strength)return false;
            for(int i=pos;i<=RANGE;i+=i&-i)tree[i]=Math.max(tree[i],strength);
            return true;
        }
    }
    /** Keep kits not beaten on cost, attack and Strength by one with the same set effects. */
    private static List<State> prune(List<State> states,boolean completed) {
        Map<Integer,List<State>> groups=new TreeMap<>();
        for(var s:states)groups.computeIfAbsent(completed?s.completed():s.group,k->new ArrayList<>()).add(s);
        var out=new ArrayList<State>();
        for(var group:groups.values()){
            check();group.sort(ORDER);
            var best=new Best();
            for(var s:group)if(best.add(s.attack,s.strength))out.add(s);
        }
        return out;
    }
    /** Add one item to every kit of a front and merge the result into another.
     * Both are sorted, so beaten kits are dropped before they are built. */
    private static List<State> merge(List<State> into,List<State> from,State item,long budget){
        var c=item.last;int attack=item.attack,strength=item.strength;
        var out=new ArrayList<State>();var best=new Best();
        for(int i=0,j=0;i<into.size()||j<from.size();){
            check();
            var s=j<from.size()?from.get(j):null;
            if(s!=null&&c.price>budget-s.cost){j=from.size();continue;}
            var old=i<into.size()?into.get(i):null;
            boolean keep=s==null;
            if(!keep&&old!=null){
                long cost=s.cost+c.price;int owned=s.owned+free(c);
                keep=old.cost!=cost?old.cost<cost:old.attack!=s.attack+attack?old.attack>s.attack+attack:
                    old.strength!=s.strength+strength?old.strength>s.strength+strength:old.owned!=owned?old.owned>owned:old.source<=s.source;
            }
            if(keep){i++;if(best.add(old.attack,old.strength))out.add(old);}
            else{
                j++;
                if(best.add(s.attack+attack,s.strength+strength))
                    out.add(new State(s,c,s.attack+attack,s.strength+strength,s.group+item.group,s.cost+c.price,s.source));
            }
        }
        return out;
    }
    private static List<State> accessoryFront(Map<Slot,List<Choice>> by,Levels levels,Damage d,boolean two,long budget,boolean moonRelevant,boolean obsidianRelevant,int dharokRelevant,boolean scaled) {
        List<State> front=List.of(State.EMPTY);
        for(var slot:Slot.values()){
            check();
            if(slot==Slot.WEAPON||two&&slot==Slot.SHIELD)continue;
            // Exact local reduction first. Items are grouped by the same set
            // effects as whole kits, so a weaker set piece is not discarded.
            var local=new ArrayList<State>();if(!forced(by,slot,levels))local.add(State.EMPTY);
            for(var c:by.getOrDefault(slot,List.of()))if(c.price<=budget)
                local.add(new State(State.EMPTY,c,c.gear.attack(d),c.gear.frontierStrength(scaled),effects(c.gear.entry,d,moonRelevant,obsidianRelevant,dharokRelevant),c.price,0));
            var groups=new TreeMap<Integer,List<State>>();
            int index=0;
            for(var s:front)groups.computeIfAbsent(s.group,k->new ArrayList<>()).add(new State(s.rest,s.last,s.attack,s.strength,s.group,s.cost,index++));
            var next=forced(by,slot,levels)?new TreeMap<Integer,List<State>>():new TreeMap<>(groups);
            for(var c:prune(local,false))if(c.last!=null)
                groups.forEach((group,from)->next.merge(group+c.group,merge(next.getOrDefault(group+c.group,List.of()),from,c,budget),(a,b)->b));
            var all=new ArrayList<State>();next.values().forEach(all::addAll);
            if(all.size()>MAX_KITS)throw new IllegalStateException("Budget search too large; narrow the budget or candidate pool.");
            front=all;
        }
        return prune(front,true);
    }
    /** A kit without its full score, so that thousands can be kept. */
    private static final class Step {
        final double xp;final long cost;final Choice weapon;final Style style;final State kit;
        Step(double xp,long cost,Choice weapon,Style style,State kit){this.xp=xp;this.cost=cost;this.weapon=weapon;this.style=style;this.kit=kit;}
        Plan plan(BiFunction<List<Gear>,Style,CrabOptimizer.Result> scorer){
            var gear=new ArrayList<Gear>();var buy=new ArrayList<Quote>();
            var all=kit.kit();all.add(0,weapon);
            for(var c:all){
                gear.add(c.gear);
                if(c.price>0||c.assembly)buy.add(new Quote(c.gear,c.price,c.assembly));
            }
            return new Plan(scorer.apply(gear,style),cost,buy);
        }
    }
    /** Every useful cost step up to a budget, overall and for each weapon.
     * Any smaller budget can be read from it without searching again. */
    static final class SearchResult implements ResultCache.Entry {
        final long envelope;
        final List<Plan> frontier,weapons;
        private final List<Step> steps;
        private final List<List<Step>> families;
        private final BiFunction<List<Gear>,Style,CrabOptimizer.Result> scorer;
        private SearchResult(long envelope,List<Step> steps,List<List<Step>> families,BiFunction<List<Gear>,Style,CrabOptimizer.Result> scorer){
            this.envelope=envelope;this.steps=steps;this.families=families;this.scorer=scorer;
            var overall=new ArrayList<Plan>();
            for(var step:steps)if(step.cost<=envelope)overall.add(step.plan(scorer));
            var each=new ArrayList<Plan>();
            for(var family:families){
                Step best=null;
                for(var step:family)if(step.cost<=envelope)best=step;else break;
                if(best!=null)each.add(best.plan(scorer));
            }
            each.sort(Comparator.comparingDouble((Plan p)->p.result.xp).reversed().thenComparingLong(p->p.cost));
            frontier=List.copyOf(overall);weapons=List.copyOf(each);
        }
        SearchResult at(long budget){
            if(budget<0||budget>envelope||(budget==0)!=(envelope==0))throw new IllegalArgumentException("Outside budget policy");
            return budget==envelope?this:new SearchResult(budget,steps,families,scorer);
        }
        @Override public long envelope(){return envelope;}
        @Override public double[][] steps(){return steps.stream().map(s->new double[]{s.cost,s.xp}).toArray(double[][]::new);}
        @Override public int points(){return families.stream().mapToInt(List::size).sum();}
    }
    private static boolean dominatedEquivalentStance(Choice w,Style style,List<Choice> weapons){
        // Same canonical functional family (including poison/ornament aliases)
        // is sufficient even for detailed per-family search. Preserve distinct
        // charged/degraded IDs unless the catalog explicitly marks equivalence.
        int canonical=equivalentId(w.gear.entry.id);
        for(var other:weapons){
            if(other==w||other.price>w.price||other.gear.entry.twoHanded!=w.gear.entry.twoHanded
                ||other.gear.entry.ticks!=w.gear.entry.ticks||other.gear.entry.mechanic!=w.gear.entry.mechanic
                ||other.gear.attack(style.damage)<w.gear.attack(style.damage)||other.gear.str<w.gear.str)continue;
            if(canonical!=equivalentId(other.gear.entry.id)||!w.gear.entry.name.equals(other.gear.entry.name))continue;
            if(other.price==w.price&&other.gear.attack(style.damage)==w.gear.attack(style.damage)
                &&other.gear.str==w.gear.str&&other.gear.entry.id>=w.gear.entry.id)continue;
            if(other.gear.entry.styles.stream().anyMatch(st->st.damage==style.damage&&st.stance==style.stance))return true;
        }
        return false;
    }
    static Map<Slot,List<Choice>> eligibleChoices(List<Gear> owned,Set<Integer> ownedIds,List<Quote> quotes,Levels levels,long budget,boolean futureLevels){
        if(budget<0)throw new IllegalArgumentException("negative budget");
        // Existing scanned items cost zero. A stat-equivalent owned alias blocks
        // purchasing the same item; unknown/unpriced gear is not assumed free.
        var ownedEquivalents=new HashSet<Integer>();
        for(int id:ownedIds)ownedEquivalents.add(equivalentId(id));
        Map<Integer,Choice> choices=new TreeMap<>();
        for(var g:owned){ownedEquivalents.add(equivalentId(g.entry.id));if(g.entry.id==Pins.at(levels,g.entry.slot)||CollectionRank.permits(levels,g.entry)&&(futureLevels||levels.permits(g.entry)))choices.put(g.entry.id,new Choice(g,0));}
        if(budget>0)for(var q:quotes){
            var g=q.gear;
            if(!CollectionRank.permits(levels,g.entry)||!q.actionable()||q.price>budget||!futureLevels&&!levels.permits(g.entry)||ownedEquivalents.contains(equivalentId(g.entry.id)))continue;
            choices.merge(g.entry.id,new Choice(g,q.price,q.assembly),(a,b)->a.price<=b.price?a:b);
        }
        var by=new EnumMap<Slot,List<Choice>>(Slot.class);
        for(var c:choices.values())by.computeIfAbsent(c.gear.entry.slot,k->new ArrayList<>()).add(c);
        for(var row:by.values())if(row.stream().anyMatch(c->pinned(c,levels)))row.removeIf(c->!pinned(c,levels));
        if(forced(by,Slot.SHIELD,levels)&&by.containsKey(Slot.WEAPON))by.get(Slot.WEAPON).removeIf(c->c.gear.entry.twoHanded);
        return by;
    }
    private static boolean pinned(Choice c,Levels levels){return c.gear.entry.id==Pins.at(levels,c.gear.entry.slot);}
    /** A pinned item must be worn, so its slot may not stay empty. */
    static boolean forced(Map<Slot,List<Choice>> by,Slot slot,Levels levels){return by.containsKey(slot)&&by.get(slot).stream().anyMatch(c->pinned(c,levels));}
    /** Highest XP one weapon and style can reach near a kit's bonuses. With the
     * same set effects, XP never falls as attack or Strength bonus rises, so
     * the scorer's answer for the top of each block covers the whole block. */
    private static final class Ceiling {
        private static final int BLOCK=8;
        private final Map<Long,Double> known=new HashMap<>();
        private final ToDoubleFunction<List<Gear>> scorer;
        private final Gear weapon;private final Damage damage;
        Ceiling(Gear weapon,Damage damage,ToDoubleFunction<List<Gear>> scorer){this.weapon=weapon;this.damage=damage;this.scorer=scorer;}
        double xp(State s){
            // Dinh's bulwark also counts defence, which a state does not hold.
            if(bulwark(weapon.entry))return Double.POSITIVE_INFINITY;
            int attack=Math.floorDiv(s.attack,BLOCK),strength=Math.floorDiv(s.strength,BLOCK);
            return known.computeIfAbsent(((long)s.completed()<<32)+((attack+4096L)<<16)+strength+4096,k->{
                int moreAttack=attack*BLOCK+BLOCK-1-s.attack,moreStrength=strength*BLOCK+BLOCK-1-s.strength;
                var kit=new ArrayList<Gear>();var g=weapon;
                kit.add(new Gear(g.entry,g.stab+moreAttack,g.slash+moreAttack,g.crush+moreAttack,g.str+moreStrength));
                for(var c:s.kit())kit.add(c.gear);
                return scorer.applyAsDouble(kit);
            });
        }
    }
    static SearchResult detailed(List<Gear> owned,Set<Integer> ownedIds,List<Quote> quotes,
            Levels levels,Skill skill,boolean shared,double uptime,Boost boost,long budget,boolean futureLevels){
        var by=eligibleChoices(owned,ownedIds,quotes,levels,budget,futureLevels);
        Map<String,List<State>> cache=new HashMap<>();
        // Gross cost to fastest setup, without points a cheaper one matches.
        var rates=new TreeMap<Long,Step>();
        var families=new TreeMap<String,TreeMap<Long,Step>>();
        long scores=0;
        var weapons=new ArrayList<>(by.getOrDefault(Slot.WEAPON,List.of()));
        // Visit likely strong weapons first. This is ordering only.
        weapons.sort(Comparator.comparingDouble((Choice c)->(c.gear.str+80.0)/Math.max(1,c.gear.entry.ticks)).reversed().thenComparingInt(c->c.gear.entry.id));
        for(var w:weapons){
            check();
            var entry=w.gear.entry;
            var seenStances=new HashSet<String>();
            for(var style:entry.styles){
                if(!obligator(entry)&&!seenStances.add(style.damage.name()+":"+style.stance.name()))continue;
                if(style.stance.share(skill)==0||!shared&&style.stance==Stance.CONTROLLED)continue;
                // Split XP is a third; the same attack with all XP in one skill always beats it.
                if(style.stance==Stance.CONTROLLED&&entry.styles.stream().anyMatch(s->s.damage==style.damage&&s.stance.share(skill)==1))continue;
                if(dominatedEquivalentStance(w,style,weapons))continue;
                boolean moonRelevant=entry.name.toLowerCase(Locale.ROOT).contains("dual macuahuitl");
                boolean obsidianRelevant=obsidianWeapon(entry);
                int dharokRelevant=verac(entry)?2:dharok(entry)&&dharokHp(levels)<levels.hp?1:0;
                var front=new ArrayList<State>();
                for(boolean defence:bulwark(entry)?new boolean[]{false,true}:new boolean[]{false})
                    front.addAll(cache.computeIfAbsent(style.damage+"|"+entry.twoHanded+"|"+moonRelevant+"|"+obsidianRelevant+"|"+dharokRelevant+"|"+defence,
                        k->accessoryFront(by,levels,style.damage,entry.twoHanded,budget,moonRelevant,obsidianRelevant,dharokRelevant,defence)));
                var family=families.computeIfAbsent(entry.name,k->new TreeMap<>());
                ToDoubleFunction<List<Gear>> scorer=kit->CrabOptimizer.score(kit,style,levels,skill,uptime,boost).xp;
                var ceiling=new Ceiling(w.gear,style.damage,scorer);
                for(var s:front){
                    check();if(s.cost>budget-w.price)continue;
                    long cost=s.cost+w.price;
                    // Everything in a family was also offered to the overall result.
                    var incumbent=family.floorEntry(cost);
                    if(incumbent!=null&&ceiling.xp(s)<incumbent.getValue().xp-1e-8)continue;
                    if(++scores>MAX_SCORES)throw new IllegalStateException("Budget search too large at "+entry.name+"; narrow the budget or candidate pool.");
                    var kit=new ArrayList<Gear>();kit.add(w.gear);
                    for(var c:s.kit())kit.add(c.gear);
                    var step=new Step(scorer.applyAsDouble(kit),cost,w,style,s);
                    if(offer(family,step))offer(rates,step);
                }
            }
        }
        var all=new ArrayList<List<Step>>();
        for(var family:families.values())if(!family.isEmpty())all.add(List.copyOf(family.values()));
        return new SearchResult(budget,List.copyOf(rates.values()),all,(kit,style)->CrabOptimizer.score(kit,style,levels,skill,uptime,boost));
    }
    /** Keep a step only if it beats every step that costs no more. */
    private static boolean offer(TreeMap<Long,Step> steps,Step step){
        var old=steps.floorEntry(step.cost);
        if(old!=null&&old.getValue().xp>=step.xp)return false;
        steps.put(step.cost,step);
        for(var later=steps.tailMap(step.cost,false).values().iterator();later.hasNext();)
            if(later.next().xp<=step.xp)later.remove();else break;
        return true;
    }
}
