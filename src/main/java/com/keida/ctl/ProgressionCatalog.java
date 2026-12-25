package com.keida.ctl;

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
final class ProgressionCatalog {
    static final class Result {
        final boolean complete;
        final long visited;
        final List<ProgressionSearch.Kit> kits;
        Result(boolean complete,long visited,List<ProgressionSearch.Kit> kits){
            this.complete=complete;this.visited=visited;this.kits=List.copyOf(kits);
        }
    }
    private final long limit;
    private final Set<Integer> owned;
    private final Map<Integer,ProgressionSearch.Quote> quotes;
    private final Set<Integer> direct;
    private final long capital;
    private final Set<Integer> protectedComponents;
    private final boolean irreversible;
    private final List<ProgressionSearch.Kit> kits=new ArrayList<>();
    private ProgressionCandidates.PrayerScenario restoration=ProgressionCandidates.PrayerScenario.NONE;
    private long visited;
    private boolean exhausted;
    private ProgressionCatalog(Set<Integer> owned,Map<Integer,ProgressionSearch.Quote> quotes,
                               Set<Integer> direct,long capital,long limit){
        if(limit<=0||capital<0)throw new IllegalArgumentException("invalid generation bounds");
        this.owned=Set.copyOf(owned);this.quotes=Map.copyOf(quotes);this.direct=Set.copyOf(direct);
        this.capital=capital;this.limit=limit;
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
        return routeStats(i.gear.getId(),stats);
    }
    private boolean visit(){
        checkCancelled();
        if(visited>=limit){exhausted=true;return false;}
        visited++;return true;
    }
    private Result result(){return new Result(!exhausted,visited,exhausted?List.of():kits);}
    private long price(int id,boolean allowed){
        if(owned.contains(id))return 0;
        var q=quotes.get(id);
        return allowed&&q!=null?q.minimumCapital(owned,quotes.keySet()):Long.MAX_VALUE;
    }
    // Upper bound: initial liquid cash plus explicitly allowed net sales.
    // Static capital never grows by buying and selling at a loss.
    static long capital(long cash,Set<Integer> owned,Map<Integer,ProgressionSearch.Quote> quotes,boolean sell){
        if(cash<0)throw new IllegalArgumentException("negative cash");
        long total=cash;
        if(sell)for(int id:owned){
            var q=quotes.get(id);if(q!=null&&q.netSale>=0)total=CraftingLedger.add(total,q.netSale);
        }
        return total;
    }
    static Result style(GearCatalog.Levels base,boolean range,int target,Set<Integer> owned,
                        Map<Integer,ProgressionSearch.Quote> quotes,Set<Integer> direct,long capital,long limit,
                        boolean potion,PrayerBonuses prayers,double uptime,Map<Integer,Long> prices,
                        int selectedAmmo,Spell selectedSpell,double extraGp){
        return style(base,range,target,owned,quotes,direct,capital,limit,potion,prayers,uptime,prices,selectedAmmo,selectedSpell,
            extraGp,ProgressionCandidates.PrayerScenario.NONE);
    }
    static Result style(GearCatalog.Levels base,boolean range,int target,Set<Integer> owned,
                        Map<Integer,ProgressionSearch.Quote> quotes,Set<Integer> direct,long capital,long limit,
                        boolean potion,PrayerBonuses prayers,double uptime,Map<Integer,Long> prices,
                        int selectedAmmo,Spell selectedSpell,double extraGp,ProgressionCandidates.PrayerScenario restoration){
        return style(base,range,target,owned,quotes,direct,capital,limit,potion,prayers,uptime,prices,selectedAmmo,selectedSpell,extraGp,restoration,true);
    }
    static Result style(GearCatalog.Levels base,boolean range,int target,Set<Integer> owned,
                        Map<Integer,ProgressionSearch.Quote> quotes,Set<Integer> direct,long capital,long limit,
                        boolean potion,PrayerBonuses prayers,double uptime,Map<Integer,Long> prices,
                        int selectedAmmo,Spell selectedSpell,double extraGp,ProgressionCandidates.PrayerScenario restoration,boolean compress){
        var s=new ProgressionCatalog(owned,quotes,direct,capital,limit);
        s.restoration=Objects.requireNonNull(restoration);
        var skill=defenceTraining(base)?TrainingMath.Skill.DEFENCE:range?TrainingMath.Skill.RANGED:TrainingMath.Skill.MAGIC;
        if(target<1||target>99)throw new IllegalArgumentException("target");
        if(target<=LevelProjection.level(base,skill))return s.result();
        var end=LevelProjection.at(base,skill,target-1);
        var index=StyleIndex.of(range);
        var slots=new EnumMap<GearSlot,List<Item>>(GearSlot.class);
        for(var i:index.ordered){
            if(!i.eligible(end,range)||i.thrown())continue;
            int id=i.gear.getId();
            if(i.gear.getSlot()==GearSlot.AMMO){
                if(OWNED_QUEST_PROJECTILES.contains(id)&&!owned.contains(id))continue;
                // Supply prices may be unknown or stock may be prepaid.
            }else if(s.price(id,ProgressionCandidates.acquirableStyle(i,s.direct))==Long.MAX_VALUE||
                s.price(id,ProgressionCandidates.acquirableStyle(i,s.direct))>capital)continue;
            slots.computeIfAbsent(i.gear.getSlot(),k->new ArrayList<>()).add(i);
        }
        boolean prune=compress&&s.irreversible;
        var first=new HashMap<Item,Integer>();
        if(prune)for(var slot:slots.entrySet())if(slot.getKey()!=GearSlot.WEAPON&&slot.getKey()!=GearSlot.AMMO)
            for(var i:slot.getValue()){
                checkCancelled();
                first.put(i,ReadyCandidateFront.first(base,skill,target,l->i.eligible(l,range)));
            }
        for(var w:slots.getOrDefault(GearSlot.WEAPON,List.of())){
            if(!s.visit())break;
            if(defenceTraining(base)&&w.salamander())continue;
            if(range&&w.selfAmmo()&&selectedAmmo!=0)continue;
            var ammo=new ArrayList<Item>();
            if(range&&!w.selfAmmo()||w.salamander()){
                for(var a:index.projectiles(w))if(slots.getOrDefault(GearSlot.AMMO,List.of()).contains(a)&&
                    (!range||selectedAmmo==0||selectedAmmo==a.gear.getId()))ammo.add(a);
                if(ammo.isEmpty())continue;
            }
            var spells=range?List.<Spell>of():StyleIndex.casts(w,end,selectedSpell);
            if(!range&&(w.powered()?selectedSpell!=null:spells.isEmpty()))continue;
            var order=new ArrayList<GearSlot>();
            for(var slot:GearSlot.values())if(slot!=GearSlot.WEAPON&&slot!=GearSlot.AMMO&&
                !(slot==GearSlot.SHIELD&&w.gear.isTwoHanded())&&slots.containsKey(slot))order.add(slot);
            var kit=new EnumMap<GearSlot,Item>(GearSlot.class);kit.put(GearSlot.WEAPON,w);
            var local=new EnumMap<GearSlot,List<Item>>(GearSlot.class);
            int start=LevelProjection.level(base,skill);
            for(var slot:order){
                var rows=new ArrayList<Item>();
                for(var i:slots.get(slot))if(supportsWeapon(i,w,range))rows.add(i);
                local.put(slot,ReadyCandidateFront.choices(rows,i->s.routeStyleStats(i,w,range),
                    first::get,start,i->s.price(i.gear.getId(),ProgressionCandidates.acquirableStyle(i,s.direct)),i->i.gear.getId(),prune));
            }
            s.styleWalk(base,range,potion,prayers,uptime,prices,extraGp,end,w,local,order,0,kit,
                s.price(w.gear.getId(),ProgressionCandidates.acquirableStyle(w,s.direct)),ammo,spells);
            if(s.exhausted)break;
        }
        return s.result();
    }
    private void styleWalk(GearCatalog.Levels base,boolean range,boolean potion,PrayerBonuses prayers,double uptime,
            Map<Integer,Long> prices,double extraGp,GearCatalog.Levels end,Item w,Map<GearSlot,List<Item>> slots,
            List<GearSlot> order,int depth,EnumMap<GearSlot,Item> kit,long cost,List<Item> ammo,List<Spell> spells){
        if(!visit())return;
        if(depth==order.size()){
            if(!ammo.isEmpty()){
                for(var a:ammo){kit.put(GearSlot.AMMO,a);styleLeaf(base,range,potion,prayers,uptime,prices,extraGp,end,kit,null);if(exhausted)break;}
                kit.remove(GearSlot.AMMO);
            }else if(spells.isEmpty())styleLeaf(base,range,potion,prayers,uptime,prices,extraGp,end,kit,null);
            else for(var spell:spells){styleLeaf(base,range,potion,prayers,uptime,prices,extraGp,end,kit,spell);if(exhausted)break;}
            return;
        }
        var slot=order.get(depth);
        for(var i:slots.get(slot)){
            if(exhausted)break;
            if(i==null){kit.remove(slot);styleWalk(base,range,potion,prayers,uptime,prices,extraGp,end,w,slots,order,depth+1,kit,cost,ammo,spells);continue;}
            long next=CraftingLedger.add(cost,price(i.gear.getId(),ProgressionCandidates.acquirableStyle(i,direct)));
            if(next==Long.MAX_VALUE||next>capital)continue;
            kit.put(slot,i);
            styleWalk(base,range,potion,prayers,uptime,prices,extraGp,end,w,slots,order,depth+1,kit,next,ammo,spells);
        }
        kit.remove(slot);
    }
    private void styleLeaf(GearCatalog.Levels base,boolean range,boolean potion,PrayerBonuses prayers,double uptime,
            Map<Integer,Long> prices,double extraGp,GearCatalog.Levels end,Map<GearSlot,Item> kit,Spell spell){
        var stances=range&&!defenceTraining(base)?kit.get(GearSlot.WEAPON).salamander()?
            List.of(RangedStance.RAPID):List.of(RangedStance.RAPID,RangedStance.ACCURATE):List.of(RangedStance.AUTO);
        for(var stance:stances){
            if(!visit())return;
            // Eligibility at the last training level is monotone for the
            // selected skill with all other unlocks held fixed. Validate the
            // actual combination without dropping unknown upkeep.
            var p=score(kit,range,end,potion,prayers,uptime,spell,0,prices,false,stance);
            if(p==null)continue;
            var ids=new TreeMap<String,Integer>();kit.forEach((slot,i)->ids.put(slot.name(),i.gear.getId()));
            kits.add(ProgressionCandidates.style(ids+" "+spell+" "+stance,kit,spell,stance,base,range,potion,prayers,uptime,prices,direct,extraGp,restoration));
        }
    }
    static Result melee(GearCatalog.Levels base,TrainingMath.Skill skill,int target,List<CrabOptimizer.Gear> pool,
                         Set<Integer> owned,Map<Integer,ProgressionSearch.Quote> quotes,Set<Integer> direct,long capital,long limit,
                         boolean shared,double uptime,CrabOptimizer.Boost boost,boolean divine,double potionDoses,double extraGp){
        return melee(base,skill,target,pool,owned,quotes,direct,capital,limit,shared,uptime,boost,divine,potionDoses,extraGp,ProgressionCandidates.PrayerScenario.NONE);
    }
    static Result melee(GearCatalog.Levels base,TrainingMath.Skill skill,int target,List<CrabOptimizer.Gear> pool,
                         Set<Integer> owned,Map<Integer,ProgressionSearch.Quote> quotes,Set<Integer> direct,long capital,long limit,
                         boolean shared,double uptime,CrabOptimizer.Boost boost,boolean divine,double potionDoses,double extraGp,
                         ProgressionCandidates.PrayerScenario restoration){
        return melee(base,skill,target,pool,owned,quotes,direct,capital,limit,shared,uptime,boost,divine,potionDoses,extraGp,restoration,true);
    }
    static Result melee(GearCatalog.Levels base,TrainingMath.Skill skill,int target,List<CrabOptimizer.Gear> pool,
                         Set<Integer> owned,Map<Integer,ProgressionSearch.Quote> quotes,Set<Integer> direct,long capital,long limit,
                         boolean shared,double uptime,CrabOptimizer.Boost boost,boolean divine,double potionDoses,double extraGp,
                         ProgressionCandidates.PrayerScenario restoration,boolean compress){
        var s=new ProgressionCatalog(owned,quotes,direct,capital,limit);
        s.restoration=Objects.requireNonNull(restoration);
        if(target<1||target>99)throw new IllegalArgumentException("target");
        if(target<=LevelProjection.level(base,skill))return s.result();
        var end=LevelProjection.at(base,skill,target-1);
        var slots=new EnumMap<GearCatalog.Slot,List<CrabOptimizer.Gear>>(GearCatalog.Slot.class);
        var seen=new HashSet<Integer>();
        for(var g:pool){
            var e=g.entry;
            if(!seen.add(e.id))throw new IllegalArgumentException("duplicate gear profile");
            if(!end.permits(e))continue;
            long cost=s.price(e.id,ProgressionCandidates.acquirableMelee(e,s.direct));
            if(cost==Long.MAX_VALUE||cost>capital)continue;
            slots.computeIfAbsent(e.slot,k->new ArrayList<>()).add(g);
        }
        slots.values().forEach(rows->rows.sort(Comparator.comparingInt(g->g.entry.id)));
        int start=LevelProjection.level(base,skill);
        boolean damageDependent=slots.getOrDefault(GearCatalog.Slot.WEAPON,List.of()).stream().anyMatch(g->GearCatalog.chargedScythe(g.entry));
        slots.replaceAll((slot,rows)->{
            if(slot==GearCatalog.Slot.WEAPON)return rows;
            return ReadyCandidateFront.choices(rows,g->s.routeStats(g.entry.id,damageDependent?EconomicCompression.chargeSensitiveMelee(ReadyCandidateFront.melee(g)):ReadyCandidateFront.melee(g)),
                g->ReadyCandidateFront.first(base,skill,target,l->l.permits(g.entry)),start,
                g->s.price(g.entry.id,ProgressionCandidates.acquirableMelee(g.entry,s.direct)),g->g.entry.id,compress&&s.irreversible);
        });
        for(var w:slots.getOrDefault(GearCatalog.Slot.WEAPON,List.of())){
            if(!s.visit())break;
            var order=new ArrayList<GearCatalog.Slot>();
            for(var slot:GearCatalog.Slot.values())if(slot!=GearCatalog.Slot.WEAPON&&
                !(slot==GearCatalog.Slot.SHIELD&&w.entry.twoHanded)&&slots.containsKey(slot))order.add(slot);
            var kit=new ArrayList<CrabOptimizer.Gear>();kit.add(w);
            s.meleeWalk(base,skill,shared,uptime,boost,divine,potionDoses,extraGp,slots,order,0,kit,
                s.price(w.entry.id,ProgressionCandidates.acquirableMelee(w.entry,s.direct)));
            if(s.exhausted)break;
        }
        return s.result();
    }
    private void meleeWalk(GearCatalog.Levels base,TrainingMath.Skill skill,boolean shared,double uptime,
            CrabOptimizer.Boost boost,boolean divine,double potionDoses,double extraGp,
            Map<GearCatalog.Slot,List<CrabOptimizer.Gear>> slots,List<GearCatalog.Slot> order,int depth,
            List<CrabOptimizer.Gear> kit,long cost){
        if(!visit())return;
        if(depth==order.size()){
            for(var stance:kit.get(0).entry.styles){
                if(stance.stance.share(skill)==0||!shared&&stance.stance==TrainingMath.Stance.CONTROLLED)continue;
                if(!visit())return;
                var ids=new TreeMap<String,Integer>();kit.forEach(g->ids.put(g.entry.slot.name(),g.entry.id));
                kits.add(ProgressionCandidates.melee(ids+" "+stance.name,kit,stance,base,skill,uptime,boost,direct,divine,potionDoses,extraGp,restoration));
            }
            return;
        }
        for(var g:slots.get(order.get(depth))){
            if(exhausted)break;
            if(g==null){meleeWalk(base,skill,shared,uptime,boost,divine,potionDoses,extraGp,slots,order,depth+1,kit,cost);continue;}
            long next=CraftingLedger.add(cost,price(g.entry.id,ProgressionCandidates.acquirableMelee(g.entry,direct)));
            if(next==Long.MAX_VALUE||next>capital)continue;
            kit.add(g);meleeWalk(base,skill,shared,uptime,boost,divine,potionDoses,extraGp,slots,order,depth+1,kit,next);
            kit.remove(kit.size()-1);
        }
    }
}
