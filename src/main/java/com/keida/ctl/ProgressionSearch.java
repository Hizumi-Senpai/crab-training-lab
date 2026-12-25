package com.keida.ctl;

import java.util.*;
import java.util.function.IntFunction;

/** Bounded, level-by-level route search over a supplied set of executable kits.
 * Owns route inputs/results, stage and recipe enumeration. Resource accounting
 * is ProgressionSettlement, gear identity is ProgressionInventory, retained
 * route dominance is ProgressionFrontier; all share one ProgressionWork.
 * A route state retains actual equipment IDs, cash and prepaid physical stock.
 * No single-level Pareto frontier is a sufficient route candidate generator.
 * Expected quantities/costs are fractional, not guaranteed purchases or AFK.
 */
final class ProgressionSearch {
    static final class Quote {
        final long buy,netSale;
        final Map<Integer,Double> minimumStock,reservedStock;
        final String acquisitionLabel;
        final double minimumGp;
        final int gpBasis,baseId;
        final Map<Integer,Long> componentCredits;
        final Set<Integer> requiredComponents;
        final List<Quote> alternatives;
        final double initialCharges;

        // netSale is an explicit after-fee quote; -1 means unavailable.
        Quote(long buy,long netSale){
            this(buy,netSale,Map.of(),"",0,0);
        }
        Quote(long buy,long netSale,Map<Integer,Double> minimumStock,String label,double minimumGp,int gpBasis){
            this(buy,netSale,minimumStock,Map.of(),label,minimumGp,gpBasis);
        }
        Quote(long buy,long netSale,Map<Integer,Double> minimumStock,Map<Integer,Double> reservedStock,String label,double minimumGp,int gpBasis){
            this(buy,netSale,minimumStock,reservedStock,label,minimumGp,gpBasis,0);
        }
        Quote(long buy,long netSale,Map<Integer,Double> minimumStock,Map<Integer,Double> reservedStock,String label,double minimumGp,int gpBasis,int baseId){
            this(buy,netSale,minimumStock,reservedStock,label,minimumGp,gpBasis,baseId,
                baseId==0?Map.of():Map.of(baseId,buy));
        }
        Quote(long buy,long netSale,Map<Integer,Double> minimumStock,Map<Integer,Double> reservedStock,String label,
              double minimumGp,int gpBasis,Map<Integer,Long> components){
            this(buy,netSale,minimumStock,reservedStock,label,minimumGp,gpBasis,0,components);
        }
        private Quote(long buy,long netSale,Map<Integer,Double> minimumStock,Map<Integer,Double> reservedStock,String label,
                      double minimumGp,int gpBasis,int baseId,Map<Integer,Long> components){
            this(buy,netSale,minimumStock,reservedStock,label,minimumGp,gpBasis,baseId,components,Set.of());
        }
        static Quote assembly(long buy,Map<Integer,Long> credits,Set<Integer> required,Map<Integer,Double> materials,String label){
            return new Quote(buy,-1,Map.of(),materials,label,0,0,0,credits,required);
        }
        private Quote(long buy,long netSale,Map<Integer,Double> minimumStock,Map<Integer,Double> reservedStock,String label,
              double minimumGp,int gpBasis,int baseId,Map<Integer,Long> components,Set<Integer> required){
            if(required.stream().anyMatch(i->i<=0)||!Collections.disjoint(required,components.keySet())||!required.isEmpty()&&netSale>=0)
                throw new IllegalArgumentException("invalid required components");
            if(baseId<0||!components.isEmpty()&&netSale>=0)throw new IllegalArgumentException("invalid transformation");
            long sum=0;
            for(var e:components.entrySet()){
                if(e.getKey()<=0||e.getValue()<=0||e.getValue()>buy-sum)throw new IllegalArgumentException("invalid component credit");
                sum+=e.getValue();
            }
            this.componentCredits=Map.copyOf(components);
            this.requiredComponents=Set.copyOf(required);this.alternatives=List.of();this.initialCharges=0;
            if(buy<0||buy==0&&((reservedStock.isEmpty()&&minimumStock.isEmpty()&&required.isEmpty())||netSale>=0)||netSale< -1||netSale>buy||!Double.isFinite(minimumGp)||minimumGp<0||
                minimumGp>0&&!minimumStock.containsKey(gpBasis))throw new IllegalArgumentException("invalid quote");
            minimumStock.forEach((id,qty)->{if(id<=0||!Double.isFinite(qty)||qty<=0)throw new IllegalArgumentException("invalid starter stock");});
            reservedStock.forEach((id,qty)->{if(id<=0||!Double.isFinite(qty)||qty<=0)throw new IllegalArgumentException("invalid activation stock");});
            if(!reservedStock.isEmpty()&&netSale>=0)throw new IllegalArgumentException("activation state resale unsupported");
            this.buy=buy;this.netSale=netSale;this.minimumStock=Map.copyOf(minimumStock);this.reservedStock=Map.copyOf(reservedStock);
            this.acquisitionLabel=Objects.requireNonNull(label);this.minimumGp=minimumGp;this.gpBasis=gpBasis;this.baseId=baseId;

        }
        private Quote(Quote q,Set<Integer> required,List<Quote> alternatives,double initialCharges){
            buy=q.buy;netSale=q.netSale;minimumStock=q.minimumStock;reservedStock=q.reservedStock;
            acquisitionLabel=q.acquisitionLabel;minimumGp=q.minimumGp;gpBasis=q.gpBasis;baseId=q.baseId;
            componentCredits=q.componentCredits;requiredComponents=Set.copyOf(required);this.alternatives=List.copyOf(alternatives);this.initialCharges=initialCharges;
            if(required.stream().anyMatch(i->i<=0)||!Collections.disjoint(required,componentCredits.keySet()))
                throw new IllegalArgumentException("invalid required components");
        }
        Quote requiring(int id){var required=new HashSet<>(requiredComponents);required.add(id);return new Quote(this,required,alternatives,initialCharges);}
        Quote withAlternative(Quote q){
            var options=new ArrayList<>(alternatives);options.addAll(q.variants());
            return new Quote(this,requiredComponents,options,initialCharges);
        }
        Quote initialCharges(double n){
            if(!Double.isFinite(n)||n<0||n!=Math.floor(n))throw new IllegalArgumentException("invalid initial charges");
            return new Quote(this,requiredComponents,alternatives,n);
        }
        List<Quote> variants(){
            var out=new ArrayList<Quote>();out.add(this);out.addAll(alternatives);return out;
        }
        Set<Integer> allComponentIds(){
            var ids=new HashSet<Integer>();
            for(var q:variants()){ids.addAll(q.componentCredits.keySet());ids.addAll(q.requiredComponents);}
            return ids;
        }
        long minimumCapital(Set<Integer> owned){return minimumCapital(owned,Set.of());}
        long minimumCapital(Set<Integer> owned,Set<Integer> possible){
            long best=Long.MAX_VALUE;
            for(var q:variants()){
                if(q.requiredComponents.stream().anyMatch(id->!owned.contains(id)&&!possible.contains(id)))continue;
                long cost=q.buy;
                for(var e:q.componentCredits.entrySet())if(owned.contains(e.getKey())||possible.contains(e.getKey()))cost-=e.getValue();
                // A required component may be obtained earlier in a route.
                // This is only a lower bound; stage transitions verify ownership.
                best=Math.min(best,cost);
            }
            return best;
        }
    }
    static final class ChargeUse {
        final int gearId,key;final double perHour,gpPerCharge;
        final Map<Integer,Double> materials;
        ChargeUse(int gearId,double perHour,Map<Integer,Double> materials,double gpPerCharge){
            this(gearId,gearId,perHour,materials,gpPerCharge);
        }
        ChargeUse(int gearId,int key,double perHour,Map<Integer,Double> materials,double gpPerCharge){
            if(gearId<=0||PrepaidCharges.owner(key)!=gearId||!Double.isFinite(perHour)||perHour<=0||!Double.isFinite(gpPerCharge)||gpPerCharge<0)
                throw new IllegalArgumentException("invalid charge use");
            materials.forEach((id,q)->{if(id<=0||!Double.isFinite(q)||q<=0)throw new IllegalArgumentException("invalid charge recipe");});
            this.gearId=gearId;this.key=key;this.perHour=perHour;this.materials=Map.copyOf(materials);this.gpPerCharge=gpPerCharge;
        }
    }
    static final class Rate {
        final double xp,gpOnly;
        final Map<Integer,Double> physical;
        final ChargeUse charge;
        final List<ChargeUse> charges;
        Rate(double xp,double gpOnly,Map<Integer,Double> physical){this(xp,gpOnly,physical,null);}
        Rate(double xp,double gpOnly,Map<Integer,Double> physical,ChargeUse charge){this(xp,gpOnly,physical,charge,List.of());}
        Rate(double xp,double gpOnly,Map<Integer,Double> physical,ChargeUse charge,List<ChargeUse> extra){
            this.xp=xp;this.gpOnly=gpOnly;this.physical=Map.copyOf(physical);this.charge=charge;
            var uses=new ArrayList<ChargeUse>();if(charge!=null)uses.add(charge);uses.addAll(extra);
            this.charges=List.copyOf(uses);
            physical.forEach((id,q)->{if(id<=0||!Double.isFinite(q)||q<0)throw new IllegalArgumentException("invalid resource rate");});
            var demand=new HashMap<Integer,Double>();var keys=new HashSet<Integer>();double gp=0;
            for(var c:uses){
                if(!keys.add(c.key))throw new IllegalArgumentException("duplicate charge pool");
                c.materials.forEach((id,q)->demand.merge(id,q*c.perHour,Double::sum));gp+=c.gpPerCharge*c.perHour;
            }
            for(var e:demand.entrySet())if(physical.getOrDefault(e.getKey(),0.0)+1e-8<e.getValue())
                throw new IllegalArgumentException("charge recipe exceeds physical rate");
            if(Double.isFinite(gpOnly)&&gpOnly+1e-8<gp)throw new IllegalArgumentException("charge recipe exceeds gp rate");
        }
        boolean known(){return Double.isFinite(xp)&&xp>0&&Double.isFinite(gpOnly)&&gpOnly>=0;}
    }
    static final class Kit {
        final String id;
        final Set<Integer> gear,requiredOwned;
        final IntFunction<Rate> rateAt;
        final Map<Integer,Map<Integer,Double>> starterByGear;
        // Caller must supply actual executable gear and return null if locked.
        Kit(String id,Set<Integer> gear,IntFunction<Rate> rateAt){
            this(id,gear,Set.of(),rateAt);
        }
        Kit(String id,Set<Integer> gear,Set<Integer> requiredOwned,IntFunction<Rate> rateAt){
            this(id,gear,requiredOwned,rateAt,Map.of());
        }
        Kit(String id,Set<Integer> gear,Set<Integer> requiredOwned,IntFunction<Rate> rateAt,Map<Integer,Map<Integer,Double>> starterByGear){
            this.id=Objects.requireNonNull(id);this.gear=Set.copyOf(gear);this.requiredOwned=Set.copyOf(requiredOwned);this.rateAt=Objects.requireNonNull(rateAt);
            var copy=new HashMap<Integer,Map<Integer,Double>>();
            starterByGear.forEach((g,materials)->{
                if(!gear.contains(g))throw new IllegalArgumentException("starter gear not in kit");
                materials.forEach((material,n)->{if(material<=0||!Double.isFinite(n)||n<=0)throw new IllegalArgumentException("invalid kit starter");});
                copy.put(g,Map.copyOf(materials));
            });this.starterByGear=Map.copyOf(copy);
            if(!gear.containsAll(requiredOwned))throw new IllegalArgumentException("required gear not in kit");
            if(id.isBlank()||gear.isEmpty()||gear.stream().anyMatch(i->i<=0))throw new IllegalArgumentException("invalid kit");
        }
    }
    static final class Step {
        final int fromLevel;
        final String kit;
        final Set<Integer> bought,sold;
        final Map<Integer,String> acquisitions;
        final String supplyRecipe;
        final double hours,spend,acquisition,proceeds,cashAfter;
        Step(int l,String kit,Set<Integer> bought,Set<Integer> sold,double hours,double spend,double acquisition,double proceeds,double cash){
            this(l,kit,bought,sold,hours,spend,acquisition,proceeds,cash,Map.of());
        }
        Step(int l,String kit,Set<Integer> bought,Set<Integer> sold,double hours,double spend,double acquisition,double proceeds,double cash,Map<Integer,String> acquisitions){
            this(l,kit,bought,sold,hours,spend,acquisition,proceeds,cash,acquisitions,"");
        }
        Step(int l,String kit,Set<Integer> bought,Set<Integer> sold,double hours,double spend,double acquisition,double proceeds,double cash,Map<Integer,String> acquisitions,String supplyRecipe){
            this.acquisitions=Map.copyOf(acquisitions);this.supplyRecipe=supplyRecipe;
            fromLevel=l;this.kit=kit;this.bought=Set.copyOf(bought);this.sold=Set.copyOf(sold);
            this.hours=hours;this.spend=spend;this.acquisition=acquisition;this.proceeds=proceeds;cashAfter=cash;
        }
    }
    static final class Route {
        final Set<Integer> owned;
        final Map<Integer,Double> stock,loaded;
        final double cash,hours;
        final List<Step> steps;
        Route(Set<Integer> owned,Map<Integer,Double> stock,double cash,double hours,List<Step> steps){
            this(owned,stock,cash,hours,steps,Map.of());
        }
        Route(Set<Integer> owned,Map<Integer,Double> stock,double cash,double hours,List<Step> steps,Map<Integer,Double> loaded){
            this.owned=Set.copyOf(owned);this.stock=Map.copyOf(stock);this.cash=cash;this.hours=hours;this.steps=List.copyOf(steps);this.loaded=Map.copyOf(loaded);
        }
    }
    enum Status { COMPLETE, NO_FEASIBLE_ROUTE, LIMIT }
    static final class Result {
        final Status status;
        final long visited;
        final boolean excludedUnknown,fastestOnly;
        final String limitReason;
        final List<Route> options;
        Result(Status status,long visited,List<Route> options,boolean excludedUnknown){this(status,visited,options,excludedUnknown,status==Status.LIMIT?"work limit":"");}
        Result(Status status,long visited,List<Route> options,boolean excludedUnknown,String reason){this(status,visited,options,excludedUnknown,reason,false);}
        private Result(Status status,long visited,List<Route> options,boolean excludedUnknown,String reason,boolean fastestOnly){
            this.status=status;this.visited=visited;this.options=List.copyOf(options);this.excludedUnknown=excludedUnknown;this.limitReason=reason;this.fastestOnly=fastestOnly;
        }
        Optional<Route> fastest(){return options.stream().min(Comparator.comparingDouble((Route r)->r.hours).thenComparingDouble(r->-r.cash));}
    }
    private final List<Kit> kits;
    private final Map<Integer,Quote> quotes;
    private final Map<Integer,Long> supplyPrices;
    private final boolean allowSales,compressStages,seedExchange,fastestOnly;
    private final ProgressionWork work;
    private final int stateLimit;
    private boolean hasLoaded;
    private Set<Integer> permanentOwned=Set.of();
    static final int DEFAULT_STATE_LIMIT=4096;
    private ProgressionSearch(List<Kit> kits,Map<Integer,Quote> quotes,Map<Integer,Long> supplyPrices,boolean allowSales,long limit,boolean compressStages,int stateLimit,boolean seedExchange,boolean fastestOnly){
        this.fastestOnly=fastestOnly;this.stateLimit=stateLimit;this.seedExchange=seedExchange;this.compressStages=compressStages;this.kits=List.copyOf(kits);this.quotes=Map.copyOf(quotes);this.supplyPrices=Map.copyOf(supplyPrices);this.allowSales=allowSales;work=new ProgressionWork(limit);
    }
    static Result search(int xp,int target,List<Kit> kits,Set<Integer> owned,double cash,Map<Integer,Quote> quotes,
                         Map<Integer,Double> stock,Map<Integer,Long> supplyPrices,boolean allowSales,long limit){
        return search(xp,target,kits,owned,cash,quotes,stock,supplyPrices,allowSales,limit,true);
    }
    static Result search(int xp,int target,List<Kit> kits,Set<Integer> owned,double cash,Map<Integer,Quote> quotes,
                         Map<Integer,Double> stock,Map<Integer,Long> supplyPrices,boolean allowSales,long limit,boolean compressStages){
        return search(xp,target,kits,owned,cash,quotes,stock,supplyPrices,allowSales,limit,compressStages,Map.of());
    }
    static Result search(int xp,int target,List<Kit> kits,Set<Integer> owned,double cash,Map<Integer,Quote> quotes,
                         Map<Integer,Double> stock,Map<Integer,Long> supplyPrices,boolean allowSales,long limit,boolean compressStages,Map<Integer,Double> loaded){
        return search(xp,target,kits,owned,cash,quotes,stock,supplyPrices,allowSales,limit,compressStages,loaded,DEFAULT_STATE_LIMIT);
    }
    static Result search(int xp,int target,List<Kit> kits,Set<Integer> owned,double cash,Map<Integer,Quote> quotes,
                         Map<Integer,Double> stock,Map<Integer,Long> supplyPrices,boolean allowSales,long limit,boolean compressStages,Map<Integer,Double> loaded,int stateLimit){
        return search(xp,target,kits,owned,cash,quotes,stock,supplyPrices,allowSales,limit,compressStages,loaded,stateLimit,false);
    }
    static Result search(int xp,int target,List<Kit> kits,Set<Integer> owned,double cash,Map<Integer,Quote> quotes,
                         Map<Integer,Double> stock,Map<Integer,Long> supplyPrices,boolean allowSales,long limit,boolean compressStages,Map<Integer,Double> loaded,int stateLimit,boolean seedExchange){
        return solve(xp,target,kits,owned,cash,quotes,stock,supplyPrices,allowSales,limit,compressStages,loaded,stateLimit,seedExchange,false);
    }
    /** The dialog requests the fastest executable route, then greatest
     * remaining cash. Unlike search(), this need not return every distinct
     * final inventory. Keep exhaustive search as the full-state oracle. */
    static Result searchFastest(int xp,int target,List<Kit> kits,Set<Integer> owned,double cash,Map<Integer,Quote> quotes,
                         Map<Integer,Double> stock,Map<Integer,Long> supplyPrices,boolean allowSales,long limit,
                         Map<Integer,Double> loaded,int stateLimit,boolean seedExchange){
        return solve(xp,target,kits,owned,cash,quotes,stock,supplyPrices,allowSales,limit,true,loaded,stateLimit,seedExchange,true);
    }
    private static Result solve(int xp,int target,List<Kit> kits,Set<Integer> owned,double cash,Map<Integer,Quote> quotes,
                         Map<Integer,Double> stock,Map<Integer,Long> supplyPrices,boolean allowSales,long limit,boolean compressStages,
                         Map<Integer,Double> loaded,int stateLimit,boolean seedExchange,boolean fastestOnly){
        TrainingMath.remaining(xp,target);
        if(stateLimit<1)throw new IllegalArgumentException("invalid state limit");
        loaded.forEach((id,q)->{if(id<0&&PrepaidCharges.key(PrepaidCharges.owner(id),PrepaidCharges.material(id))!=id)
            throw new IllegalArgumentException("invalid scoped pool");
            if(!owned.contains(PrepaidCharges.owner(id))||!Double.isFinite(q)||q<0||q!=Math.floor(q)||PrepaidCharges.progress(id)&&q>PrepaidCharges.progressCapacity(PrepaidCharges.owner(id)))
            throw new IllegalArgumentException("initial loaded charges require retained gear and whole quantities");});
        if(!Double.isFinite(cash)||cash<0||limit<=0||owned.stream().anyMatch(i->i<=0)||
            kits.stream().map(k->k.id).distinct().count()!=kits.size())throw new IllegalArgumentException("invalid route inputs");
        var gearIds=new HashSet<>(owned);gearIds.addAll(quotes.keySet());quotes.values().forEach(q->gearIds.addAll(q.allComponentIds()));kits.forEach(k->gearIds.addAll(k.gear));
        if(stock.keySet().stream().anyMatch(gearIds::contains)||supplyPrices.keySet().stream().anyMatch(gearIds::contains))
            throw new IllegalArgumentException("gear and supply identities overlap");
        stock.forEach((id,q)->{if(id<=0||!Double.isFinite(q)||q<0)throw new IllegalArgumentException("invalid stock");});
        supplyPrices.forEach((id,q)->{if(id<=0||q<=0)throw new IllegalArgumentException("invalid supply quote");});
        var result=new ProgressionSearch(kits,quotes,supplyPrices,allowSales,limit,compressStages,stateLimit,seedExchange,fastestOnly).run(xp,target,new Route(owned,stock,cash,0,List.of(),loaded));
        return fastestOnly?new Result(result.status,result.visited,result.options,result.excludedUnknown,result.limitReason,true):result;
    }
    private static final class Offer {
        final Kit kit;final Rate rate;final double hours,gp;
        final Map<Integer,Double> consumption;
        Offer(Kit kit,Rate rate,double hours){
            this.kit=kit;this.rate=rate;this.hours=hours;gp=hours*rate.gpOnly;
            var quantities=new TreeMap<Integer,Double>();
            rate.physical.forEach((id,q)->quantities.put(id,q*hours));consumption=Map.copyOf(quantities);
        }
        boolean dominates(Offer b){
            if(hours>b.hours||gp>b.gp)return false;
            for(var e:consumption.entrySet())
                if(e.getValue()>b.consumption.getOrDefault(e.getKey(),0.0))return false;
            return true;
        }
    }
    /** Same retained identity and acquisition obligations, at one specific
     * level. Compare total consumption, not hourly rate. No cross-gear
     * merging. Minimum GP offsets can depend on the chosen consumption
     * recipe; keep those alternatives distinct. */
    private List<Offer> offers(int level,double remaining){
        var groups=new LinkedHashMap<List<Set<Integer>>,List<Offer>>();
        var distinct=new ArrayList<Offer>();
        for(var kit:kits){
            if(!work.visit())break;
            var rate=kit.rateAt.apply(level);
            if(rate==null)continue;
            if(!rate.known()){work.unknown();continue;}
            double hours=remaining/rate.xp;
            if(!Double.isFinite(hours)||!Double.isFinite(hours*rate.gpOnly))continue;
            var offer=new Offer(kit,rate,hours);
            if(!compressStages||hasLoaded&&!rate.charges.isEmpty()||!kit.starterByGear.isEmpty()||kit.gear.stream().anyMatch(id->quotes.containsKey(id)&&quotes.get(id).variants().stream().anyMatch(q->!q.minimumStock.isEmpty()||!q.reservedStock.isEmpty()))||
                offer.consumption.values().stream().anyMatch(q->!Double.isFinite(q))||
                seedExchange&&offer.consumption.getOrDefault(CraftingLedger.SHARDS,0.0)>0){
                distinct.add(offer);continue;
            }
            // Permanently retained gear is neither bought, sold nor consumed
            // by any route. Omitting only those identities preserves every
            // future inventory, sale subset and acquisition obligation.
            // Tome readiness can mutate loaded state even without a charge
            // rate, so keep tome identities in the key.
            var group=groups.computeIfAbsent(List.of(variableGear(kit.gear),variableGear(kit.requiredOwned)),k->new ArrayList<>());
            boolean dominated=false;
            var removed=new ArrayList<Offer>();
            for(var prior:group){
                if(!work.visit())return List.of();
                if(prior.dominates(offer)){dominated=true;break;}
                if(offer.dominates(prior))removed.add(prior);
            }
            if(dominated)continue;
            group.removeAll(removed);group.add(offer);
        }
        for(var group:groups.values())distinct.addAll(group);
        return distinct;
    }
    private Set<Integer> variableGear(Set<Integer> gear){
        if(permanentOwned.isEmpty()||Collections.disjoint(gear,permanentOwned))return gear;
        var result=new HashSet<>(gear);result.removeAll(permanentOwned);return Set.copyOf(result);
    }
    private Result run(int xp,int target,Route initial){
        hasLoaded=!initial.loaded.isEmpty()||initial.owned.stream().anyMatch(id->PrepaidCharges.crystal(id)||PrepaidCharges.tome(id)||PrepaidCharges.refillBatch(id)>0||id==31113)||quotes.entrySet().stream().anyMatch(e->e.getValue().variants().stream().anyMatch(q->PrepaidCharges.starterCasts(e.getKey(),q)>0||q.initialCharges>0||PrepaidCharges.pipe(e.getKey())));
        var permanent=new HashSet<>(initial.owned);
        if(allowSales)permanent.removeIf(id->quotes.containsKey(id)&&quotes.get(id).netSale>=0);
        for(var q:quotes.values())permanent.removeAll(q.allComponentIds());
        permanent.removeIf(PrepaidCharges::tome);
        permanentOwned=Set.copyOf(permanent);
        int finalLevel=target-1;
        var frontier=new ProgressionFrontier(work,stateLimit);
        var inventory=new ProgressionInventory(work,quotes,
            fastestOnly&&allowSales?ProgressionInventory.fungibleSales(kits,quotes,initial):Set.of(),
            allowSales,compressStages,fastestOnly?finalLevel:-1,stateLimit,frontier::offer);
        var settlement=new ProgressionSettlement(work,quotes,supplyPrices,compressStages,seedExchange,inventory::expand);
        List<Route> states=List.of(initial);
        for(int level=LevelProjection.levelForXp(xp);level<target;level++){
            frontier.begin(fastestOnly&&level==finalLevel);
            double remaining=TrainingMath.xpForLevel(level+1)-Math.max(xp,TrainingMath.xpForLevel(level));
            for(var offer:offers(level,remaining)){
                for(var state:states){
                    if(!work.visit())break;
                    if(!state.owned.containsAll(offer.kit.requiredOwned))continue;
                    new RecipeChoice(settlement,state,offer,level).choose(0);
                    if(work.exhausted())break;
                }
                if(work.exhausted())break;
            }
            if(work.exhausted())return result(Status.LIMIT,List.of(),work.limitReason());
            states=frontier.routes();
            if(states.isEmpty())return result(Status.NO_FEASIBLE_ROUTE,List.of(),"");
        }
        return result(Status.COMPLETE,states,"");
    }
    private Result result(Status status,List<Route> options,String reason){
        return new Result(status,work.visited(),options,work.excludedUnknown(),reason);
    }
    /** Every compatible acquisition variant for the kit's missing gear.
     * A required component can support only one purchase per stage. */
    private final class RecipeChoice {
        final ProgressionSettlement settlement;final Route state;final Offer offer;final int level;
        final List<Integer> bought;
        final Map<Integer,Quote> selected=new TreeMap<>();
        final Set<Integer> required=new HashSet<>();
        RecipeChoice(ProgressionSettlement settlement,Route state,Offer offer,int level){
            this.settlement=settlement;this.state=state;this.offer=offer;this.level=level;
            var missing=new TreeSet<>(offer.kit.gear);missing.removeAll(state.owned);bought=List.copyOf(missing);
        }
        void choose(int depth){
            if(work.exhausted())return;
            if(depth==bought.size()){
                settlement.settle(new ProgressionStage(state,offer.kit,offer.rate,level,offer.hours,bought,selected));return;
            }
            int id=bought.get(depth);var root=quotes.get(id);
            if(root==null){work.unknown();return;}
            boolean first=true;
            for(var q:root.variants()){
                if(!first&&!work.visit())return;first=false;
                if(!state.owned.containsAll(q.requiredComponents)||!Collections.disjoint(offer.kit.gear,q.requiredComponents)
                    ||!Collections.disjoint(required,q.requiredComponents))continue;
                selected.put(id,q);required.addAll(q.requiredComponents);
                choose(depth+1);
                required.removeAll(q.requiredComponents);selected.remove(id);
                if(work.exhausted())return;
            }
        }
    }
}
