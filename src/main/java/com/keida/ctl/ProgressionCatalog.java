package com.keida.ctl;

import com.keida.ctl.TrainingMath.Skill;
import com.keida.ctl.ProgressionSearch.*;
import com.keida.ctl.ProgressionCandidates.PrayerScenario;
import com.keida.ctl.GearCatalog.*;
import com.keida.ctl.CrabOptimizer.*;
import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;

/** Route-safe enumeration of the explicitly supported direct/owned pool.
 * Never collapse different gear identities using a single-level XP frontier.
 * Bounded generation is separate from bounded route search; no partial
 * candidate list is returned after exhaustion. Non-direct recipes remain
 * excluded rather than silently treating their cost as a direct GE quote.
 */
final class ProgressionCatalog extends KitWalk {
    static final class Result {
        final boolean complete;
        final long visited;
        final List<Kit> kits;
        Result(boolean complete,long visited,List<Kit> kits){
            this.complete=complete;this.visited=visited;this.kits=List.copyOf(kits);
        }
    }
    private final Set<Integer> owned;
    private final Map<Integer,Quote> quotes;
    private final Set<Integer> direct;
    private final Set<Integer> protectedComponents;
    private final boolean irreversible;
    private final List<Kit> kits=new ArrayList<>();
    private PrayerScenario restoration=PrayerScenario.NONE;
    private ProgressionCatalog(Set<Integer> owned,Map<Integer,Quote> quotes,
                               Set<Integer> direct,long capital,long limit){
        super(limit,capital);
        this.owned=Set.copyOf(owned);this.quotes=Map.copyOf(quotes);this.direct=Set.copyOf(direct);
        var components=new HashSet<Integer>();
        for(var q:quotes.values())components.addAll(q.allComponentIds());
        protectedComponents=Set.copyOf(components);
        irreversible=quotes.values().stream().allMatch(q->q.variants().stream().allMatch(v->v.netSale<0));
    }
    /** With no resale, replacing an ordinary same-slot purchase with an
     * earlier/equal, no-costlier choice is valid across the whole route.
     * The replacement can be retained forever. Neither side may be a
     * recipe input or output, charge pool, or other identity-sensitive item.
     * Quoted resale routes remain completely uncompressed here. */
    private int[] routeStats(int id,int[] stats){
        if(stats==null||protectedComponents.contains(id))return null;
        var q=quotes.get(id);
        if(q!=null&&(q.variants().size()!=1||q.initialCharges>0||!q.minimumStock.isEmpty()
            ||!q.reservedStock.isEmpty()||q.minimumGp>0||!q.allComponentIds().isEmpty()||q.netSale>=0))return null;
        return stats;
    }
    private int[] routeStyleStats(Item i,Item w,boolean range){
        var stats=ReadyCandidateFront.style(i,w,range,false);
        // A purchased item may be reused with a different weapon later.
        // Compare all relevant ranged/strength dimensions and never
        // substitute a weapon-restricted accessory in a priced route.
        if(stats!=null&&!quotes.isEmpty()&&range){
            if(i.mode.equals("A")||i.mode.equals("AM"))return null;
            stats=EconomicCompression.styleStats(i,true);
        }
        return routeStats(i.id,stats);
    }
    private Result result(){return new Result(!exhausted,visited,exhausted?List.of():kits);}
    private long price(Item i){return price(i.id,ProgressionCandidates.acquirableStyle(i,direct));}
    private long price(Gear g){return price(g.entry.id,ProgressionCandidates.acquirableMelee(g.entry,direct));}
    private long price(int id,boolean allowed){
        if(owned.contains(id))return 0;
        var q=quotes.get(id);
        return allowed&&q!=null?q.minimumCapital(owned,quotes.keySet()):Long.MAX_VALUE;
    }
    // Upper bound: initial liquid cash plus explicitly allowed net sales.
    // Static capital never grows by buying and selling at a loss.
    static long capital(long cash,Set<Integer> owned,Map<Integer,Quote> quotes,boolean sell){
        if(cash<0)throw new IllegalArgumentException("negative cash");
        long total=cash;
        if(sell)for(int id:owned){
            var q=quotes.get(id);if(q!=null&&q.netSale>=0)total=CraftingLedger.add(total,q.netSale);
        }
        return total;
    }
    static Result style(Levels base,boolean range,int target,Set<Integer> owned,
                        Map<Integer,Quote> quotes,Set<Integer> direct,long capital,long limit,
                        boolean potion,PrayerBonuses prayers,double uptime,Map<Integer,Long> prices,
                        int selectedAmmo,Spell selectedSpell,double extraGp,PrayerScenario restoration,boolean compress){
        var s=new ProgressionCatalog(owned,quotes,direct,capital,limit);
        s.restoration=Objects.requireNonNull(restoration);
        var skill=defenceTraining(base)?Skill.DEFENCE:range?Skill.RANGED:Skill.MAGIC;
        if(target<1||target>99)throw new IllegalArgumentException("target");
        if(target<=LevelProjection.level(base,skill))return s.result();
        var end=LevelProjection.at(base,skill,target-1);
        var index=StyleIndex.of(range);
        var slots=new EnumMap<GearSlot,List<Item>>(GearSlot.class);
        for(var i:index.ordered){
            if(!i.eligible(end,range)||i.thrown())continue;
            int id=i.id;
            if(i.slot==GearSlot.AMMO){
                if(OWNED_QUEST_PROJECTILES.contains(id)&&!owned.contains(id))continue;
                // Supply prices may be unknown or stock may be prepaid.
            }else if(s.price(i)==Long.MAX_VALUE||s.price(i)>capital)continue;
            slots.computeIfAbsent(i.slot,k->new ArrayList<>()).add(i);
        }
        boolean prune=compress&&s.irreversible;
        var first=new HashMap<Item,Integer>();
        if(prune)for(var slot:slots.entrySet())if(slot.getKey()!=GearSlot.WEAPON&&slot.getKey()!=GearSlot.AMMO)
            for(var i:slot.getValue()){
                checkCancelled();
                first.put(i,ReadyCandidateFront.first(base,skill,target,l->i.eligible(l,range)));
            }
        int start=LevelProjection.level(base,skill);
        s.style(slots,range,end,selectedAmmo,selectedSpell,(w,a)->slots.getOrDefault(GearSlot.AMMO,List.of()).contains(a),
            (w,rows)->ReadyCandidateFront.choices(rows,i->s.routeStyleStats(i,w,range),first::get,start,s::price,i->i.id,prune),
            s::price,(kit,spell,cost)->s.styleLeaf(base,range,potion,prayers,uptime,prices,extraGp,end,kit,spell));
        return s.result();
    }
    private void styleLeaf(Levels base,boolean range,boolean potion,PrayerBonuses prayers,double uptime,
            Map<Integer,Long> prices,double extraGp,Levels end,Map<GearSlot,Item> kit,Spell spell){
        var stances=range&&!defenceTraining(base)?kit.get(GearSlot.WEAPON).salamander()?
            List.of(RangedStance.RAPID):List.of(RangedStance.RAPID,RangedStance.ACCURATE):List.of(RangedStance.AUTO);
        for(var stance:stances){
            if(!visit())return;
            // Eligibility at the last training level is monotone for the
            // selected skill with all other unlocks held fixed. Validate the
            // actual combination without dropping unknown upkeep.
            var p=score(kit,range,end,potion,prayers,uptime,spell,0,prices,false,stance);
            if(p==null)continue;
            var ids=new TreeMap<String,Integer>();kit.forEach((slot,i)->ids.put(slot.name(),i.id));
            kits.add(ProgressionCandidates.style(ids+" "+spell+" "+stance,kit,spell,stance,base,range,potion,prayers,uptime,prices,direct,extraGp,restoration));
        }
    }
    static Result melee(Levels base,Skill skill,int target,List<Gear> pool,
                         Set<Integer> owned,Map<Integer,Quote> quotes,Set<Integer> direct,long capital,long limit,
                         boolean shared,double uptime,Boost boost,boolean divine,double potionDoses,double extraGp,
                         PrayerScenario restoration,boolean compress){
        var s=new ProgressionCatalog(owned,quotes,direct,capital,limit);
        s.restoration=Objects.requireNonNull(restoration);
        if(target<1||target>99)throw new IllegalArgumentException("target");
        if(target<=LevelProjection.level(base,skill))return s.result();
        var end=LevelProjection.at(base,skill,target-1);
        var slots=new EnumMap<Slot,List<Gear>>(Slot.class);
        var seen=new HashSet<Integer>();
        for(var g:pool){
            var e=g.entry;
            if(!seen.add(e.id))throw new IllegalArgumentException("duplicate gear profile");
            if(!end.permits(e))continue;
            long cost=s.price(g);
            if(cost==Long.MAX_VALUE||cost>capital)continue;
            slots.computeIfAbsent(e.slot,k->new ArrayList<>()).add(g);
        }
        slots.values().forEach(rows->rows.sort(Comparator.comparingInt(g->g.entry.id)));
        int start=LevelProjection.level(base,skill);
        boolean damageDependent=slots.getOrDefault(Slot.WEAPON,List.of()).stream().anyMatch(g->GearCatalog.chargedScythe(g.entry));
        slots.replaceAll((slot,rows)->{
            if(slot==Slot.WEAPON)return rows;
            return ReadyCandidateFront.choices(rows,g->s.routeStats(g.entry.id,damageDependent?EconomicCompression.chargeSensitiveMelee(ReadyCandidateFront.melee(g)):ReadyCandidateFront.melee(g)),
                g->ReadyCandidateFront.first(base,skill,target,l->l.permits(g.entry)),start,
                s::price,g->g.entry.id,compress&&s.irreversible);
        });
        s.melee(slots,s::price,(kit,cost)->{
            for(var stance:kit.get(0).entry.styles){
                if(stance.stance.share(skill)==0||!shared&&stance.stance==TrainingMath.Stance.CONTROLLED)continue;
                if(!s.visit())return;
                var ids=new TreeMap<String,Integer>();kit.forEach(g->ids.put(g.entry.slot.name(),g.entry.id));
                s.kits.add(ProgressionCandidates.melee(ids+" "+stance.name,kit,stance,base,skill,uptime,boost,direct,divine,potionDoses,extraGp,restoration));
            }
        });
        return s.result();
    }
}
