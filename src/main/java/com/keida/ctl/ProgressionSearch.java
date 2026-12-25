package com.keida.ctl;

import java.util.*;
import java.math.BigInteger;
import java.util.function.IntFunction;

/** Bounded, level-by-level route search over a supplied set of executable kits.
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
    private Set<Integer> fungibleSales=Set.of();
    private int finalLevel;
    private final long limit;
    private long visited;
    private boolean exhausted,excludedUnknown,hasLoaded;
    private Set<Integer> permanentOwned=Set.of();
    private int nextCount;private String limitReason="work limit";
    private final int stateLimit;
    static final int DEFAULT_STATE_LIMIT=4096;
    private ProgressionSearch(List<Kit> kits,Map<Integer,Quote> quotes,Map<Integer,Long> supplyPrices,boolean allowSales,long limit,boolean compressStages,int stateLimit,boolean seedExchange,boolean fastestOnly){
        this.fastestOnly=fastestOnly;this.stateLimit=stateLimit;this.seedExchange=seedExchange;this.compressStages=compressStages;this.kits=List.copyOf(kits);this.quotes=Map.copyOf(quotes);this.supplyPrices=Map.copyOf(supplyPrices);this.allowSales=allowSales;this.limit=limit;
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
    private boolean visit(){
        OtherStyleOptimizer.checkCancelled();
        if(exhausted||visited==limit){exhausted=true;return false;}
        visited++;return true;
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
            if(!visit())break;
            var rate=kit.rateAt.apply(level);
            if(rate==null)continue;
            if(!rate.known()){excludedUnknown=true;continue;}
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
                if(!visit())return List.of();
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
        finalLevel=target-1;
        if(fastestOnly&&allowSales){
            // Only initially owned gear that can NEVER enter a modeled
            // kit, recipe, or loaded pool can be exchanged by equal
            // resale-value multiplicity. Actual sale IDs are retained.
            var unused=new HashSet<>(initial.owned);
            for(var kit:kits)unused.removeAll(kit.gear);
            for(var q:quotes.values())unused.removeAll(q.allComponentIds());
            for(int key:initial.loaded.keySet())unused.remove(PrepaidCharges.owner(key));
            unused.removeIf(id->!quotes.containsKey(id)||quotes.get(id).netSale<0);
            // All future sold IDs come from this finite quote set. Bound
            // every possible ordered proceeds sum, not just today's
            // inventory: later purchases may introduce larger sale values.
            long allProceeds=0;
            boolean exact=true;
            for(var q:quotes.values())if(q.netSale>=0){
                if(q.netSale>(1L<<53)-allProceeds){exact=false;break;}
                allProceeds+=q.netSale;
            }
            if(exact)fungibleSales=Set.copyOf(unused);
        }
        List<Route> states=List.of(initial);
        for(int level=LevelProjection.levelForXp(xp);level<target;level++){
            var next=new LinkedHashMap<Set<Integer>,List<Route>>();
            nextCount=0;
            double remaining=TrainingMath.xpForLevel(level+1)-Math.max(xp,TrainingMath.xpForLevel(level));
            var offers=offers(level,remaining);
            if(exhausted)return new Result(Status.LIMIT,visited,List.of(),excludedUnknown,limitReason);
            for(var offer:offers){
                var kit=offer.kit;var rate=offer.rate;double hours=offer.hours;
                for(var state:states){
                    if(!visit())break;
                    if(!state.owned.containsAll(kit.requiredOwned))continue;
                    var bought=new TreeSet<>(kit.gear);bought.removeAll(state.owned);
                    chooseRecipes(next,state,kit,rate,level,hours,new ArrayList<>(bought),0,new TreeMap<>(),new HashSet<>());
                    if(exhausted)break;
                }
                if(exhausted)break;
            }
            if(exhausted)return new Result(Status.LIMIT,visited,List.of(),excludedUnknown,limitReason);
            states=new ArrayList<>();for(var group:next.values())states.addAll(group);
            if(states.isEmpty())return new Result(Status.NO_FEASIBLE_ROUTE,visited,List.of(),excludedUnknown);
        }
        return new Result(Status.COMPLETE,visited,states,excludedUnknown);
    }
    private void chooseRecipes(Map<Set<Integer>,List<Route>> next,Route state,Kit kit,Rate rate,int level,double hours,
                               List<Integer> bought,int depth,Map<Integer,Quote> selected,Set<Integer> required){
        if(exhausted)return;
        if(depth==bought.size()){
            transition(next,state,kit,rate,level,hours,new TreeSet<>(bought),selected);return;
        }
        int id=bought.get(depth);var root=quotes.get(id);
        if(root==null){excludedUnknown=true;return;}
        boolean first=true;
        for(var q:root.variants()){
            if(!first&&!visit())return;first=false;
            if(!state.owned.containsAll(q.requiredComponents)||!Collections.disjoint(kit.gear,q.requiredComponents)
                ||!Collections.disjoint(required,q.requiredComponents))continue;
            selected.put(id,q);required.addAll(q.requiredComponents);
            chooseRecipes(next,state,kit,rate,level,hours,bought,depth+1,selected,required);
            required.removeAll(q.requiredComponents);selected.remove(id);
            if(exhausted)return;
        }
    }
    private static double wholeCharges(double demand,int batch){
        double batches=Math.max(0,demand)/batch;
        return batch*Math.ceil(Math.max(0,batches-8*Math.ulp(batches)));
    }
    private void transition(Map<Set<Integer>,List<Route>> next,Route state,Kit kit,Rate rate,int level,double hours,
                            Set<Integer> bought,Map<Integer,Quote> selected){
        double acquisition=0;boolean known=true;
        var minimum=new HashMap<Integer,Double>();var reserved=new HashMap<Integer,Double>();
        double extraStarterGp=0;
        var starterSurplus=new HashMap<Integer,Double>();
        var initialPools=new HashMap<Integer,Double>();
        for(int id:bought){
            var quote=selected.get(id);if(quote==null){known=false;break;}
            acquisition+=quote.buy;
            if(quote.initialCharges>0){
                int key=PrepaidCharges.tome(id)&&quote.reservedStock.containsKey(28931)?PrepaidCharges.tomeKey(id,28931):id;
                initialPools.put(key,quote.initialCharges);
            }
            // For fixed-recipe weapons, separate newly loaded
            // charge capacity from every other physical use.
            double starter=PrepaidCharges.starterCasts(id,quote);
            boolean chargeMatch=rate.charge!=null&&rate.charge.gearId==id
                &&rate.charge.materials.equals(PrepaidCharges.materials(id))
                &&rate.charge.gpPerCharge==PrepaidCharges.gp(id);
            if(starter>0&&chargeMatch){
                double demand=rate.charge.perHour*hours;
                double paid=PrepaidCharges.refillBatch(id)>0?Math.max(starter,wholeCharges(demand,PrepaidCharges.refillBatch(id))):starter;
                double surplus=Math.max(0,paid-demand);
                if(surplus>0){
                    starterSurplus.put(id,surplus);
                    extraStarterGp+=surplus*rate.charge.gpPerCharge;
                }
            }else if(id==34715&&starter>0&&rate.charges.stream().noneMatch(c->c.gearId==id)){
                // A newly charged Obligator can train with Smash without
                // spending its prepaid Thrust charges.
                starterSurplus.put(id,starter);
            }else quote.minimumStock.forEach((material,qty)->minimum.merge(material,qty,Double::sum));
            kit.starterByGear.getOrDefault(id,Map.of()).forEach((material,qty)->minimum.merge(material,qty,Double::sum));
            int source=ProgressionAcquisition.corruptionBase(id);
            double credit=source!=0&&quote.requiredComponents.contains(source)?
                Math.min(ProgressionAcquisition.corruptionShards(id),Math.floor((state.loaded.getOrDefault(source,0.0)+state.loaded.getOrDefault(PrepaidCharges.progressKey(source),0.0))/100)):0;
            quote.reservedStock.forEach((material,qty)->{
                double actual=material==CraftingLedger.SHARDS?Math.max(0,qty-credit):qty;
                if(actual>0)reserved.merge(material,actual,Double::sum);
            });
            if(quote.minimumGp>0&&!(starter>0&&chargeMatch)){
                double used=rate.physical.getOrDefault(quote.gpBasis,0.0)*hours;
                extraStarterGp+=quote.minimumGp*Math.max(0,1-used/quote.minimumStock.get(quote.gpBasis));
            }
        }
        if(!known){excludedUnknown=true;return;}
        var balance=new HashMap<>(state.stock);
        double spend=hours*rate.gpOnly+extraStarterGp;
        var resources=new TreeMap<Integer,Double>();
        rate.physical.forEach((id,qty)->{if(qty>0)resources.put(id,qty*hours);});
        var loaded=new HashMap<>(state.loaded);
        loaded.putAll(initialPools);
        double eyeRefills=0;
        for(var c:rate.charges)if(kit.gear.contains(c.gearId)&&(state.owned.contains(c.gearId)||initialPools.containsKey(c.key))){
            double have=loaded.getOrDefault(c.key,0.0),demand=c.perHour*hours,use=Math.min(have,demand);
            if(c.gearId==31113&&c.key==31113&&c.gpPerCharge==0&&
                (c.materials.equals(Map.of(31111,1.0))||c.materials.equals(Map.of(560,2.0,562,1.0)))){
                // Consume existing charges first, then buy whole casts using
                // either recipe. Sequential depletion permits switching;
                // no refund or simultaneous mixed loaded charges is assumed.
                eyeRefills=wholeCharges(afterCredit(demand,have),1);
                c.materials.forEach((id,q)->resources.compute(id,(k,v)->afterCredit(v==null?0:v,demand*q)));
                loaded.put(c.key,Math.max(0,have+eyeRefills-demand));
                continue;
            }
            if(PrepaidCharges.crystal(c.gearId)&&c.key==c.gearId&&c.materials.equals(Map.of(CraftingLedger.SHARDS,.01))){
                // Each item needs whole shards; one shard cannot
                // be divided between two depleted armour pieces.
                double deficit=afterCredit(demand,have)/100;
                double refill=Math.ceil(Math.max(0,deficit-8*Math.ulp(deficit)));
                resources.compute(CraftingLedger.SHARDS,(k,v)->afterCredit(v==null?0:v,demand/100)+refill);
                loaded.put(c.key,Math.max(0,have+100*refill-demand));
                long progressCap=PrepaidCharges.progressCapacity(c.gearId);
                if(progressCap>0){
                    int progressKey=PrepaidCharges.progressKey(c.gearId);
                    loaded.put(progressKey,Math.min(progressCap,loaded.getOrDefault(progressKey,0.0)+demand));
                }
                continue;
            }
            if(PrepaidCharges.refillBatch(c.gearId)>0&&c.materials.equals(PrepaidCharges.materials(c.gearId))){
                // Refill in whole recipe batches; banked surplus stays
                // in the weapon, not in the physical rune/vial inventory.
                double refill=wholeCharges(afterCredit(demand,have),PrepaidCharges.refillBatch(c.gearId));
                c.materials.forEach((id,amount)->resources.compute(id,(k,v)->afterCredit(v==null?0:v,demand*amount)+refill*amount));
                loaded.put(c.key,Math.max(0,have+refill-demand));
                continue;
            }
            if(PrepaidCharges.tome(c.gearId)&&c.materials.size()==1){
                int page=c.materials.keySet().iterator().next();
                // Only one page type can be loaded. Switching discards the
                // old modeled balance; no refund for partially used pages.
                loaded.keySet().removeIf(k->k!=c.key&&PrepaidCharges.owner(k)==c.gearId);
                // A partially used page cannot be split into supply stock.
                double deficit=afterCredit(demand,have)/20;
                double refill=Math.ceil(Math.max(0,deficit-8*Math.ulp(deficit)));
                resources.compute(page,(k,v)->afterCredit(v==null?0:v,demand/20)+refill);
                loaded.put(c.key,Math.max(0,have+20*refill-demand));
                continue;
            }
            if(use>0){
                // Equal arithmetic quantities may differ at the last
                // floating-point bit. Do not require a market quote
                // for a rounding residual after full prepayment.
                c.materials.forEach((id,q)->resources.compute(id,(k,v)->afterCredit(v==null?0:v,q*use)));
                spend=afterCredit(spend,c.gpPerCharge*use);
                loaded.put(c.key,Math.max(0,have-use));
            }
        }
        // A charged tome used only for infinite runes still needs a
        // positive loaded balance. An unobserved balance gets no free credit.
        for(int id:kit.gear)if(PrepaidCharges.tome(id)&&rate.charges.stream().noneMatch(c->c.gearId==id)){
            boolean ready=loaded.entrySet().stream().anyMatch(e->PrepaidCharges.owner(e.getKey())==id&&e.getValue()>0);
            if(!ready){
                int page=OtherStyleOptimizer.tomePage(id);
                resources.merge(page,1.0,Double::sum);loaded.put(id,20.0);
            }
        }
        // Newly prepaid capacity is not free material stock. Only
        // the actual surplus of the paid recipe is carried forward.
        starterSurplus.forEach((id,qty)->{
            PrepaidCharges.materials(id).forEach((material,amount)->resources.merge(material,amount*qty,Double::sum));
            loaded.put(id,qty);
        });
        for(var c:rate.charges)if(bought.contains(c.gearId)&&c.key<0&&PrepaidCharges.pipe(c.gearId)){
            int material=PrepaidCharges.material(c.key);
            double min=minimum.getOrDefault(material,0.0);
            if(min>0&&c.materials.equals(Map.of(material,1.0))){
                double surplus=Math.max(0,min-c.perHour*hours);
                if(surplus>0){resources.merge(material,surplus,Double::sum);loaded.put(c.key,surplus);}
                minimum.remove(material);
            }
        }
        minimum.forEach((id,qty)->resources.merge(id,qty,Math::max));
        reserved.forEach((id,qty)->resources.merge(id,qty,Double::sum));
        if(eyeRefills>0){
            // Every integer split may retain different future crafting or
            // casting materials. When no stock can be retained, only the
            // cheaper fully quoted recipe matters.
            long count=(long)eyeRefills;
            if(eyeRefills>Long.MAX_VALUE||count<0){exhausted=true;return;}
            long low=0,high=count;
            if(!supplyPrices.containsKey(31111))high=Math.min(high,(long)Math.floor(Math.max(0,balance.getOrDefault(31111,0.0)-resources.getOrDefault(31111,0.0))));
            for(int rune:new int[]{560,562})if(!supplyPrices.containsKey(rune)){
                double available=Math.max(0,balance.getOrDefault(rune,0.0)-resources.getOrDefault(rune,0.0));
                low=Math.max(low,count-(long)Math.floor(available/(rune==560?2:1)));
            }
            if(low>high){excludedUnknown=true;return;}
            if(compressStages&&List.of(31111,560,562).stream().noneMatch(id->balance.getOrDefault(id,0.0)>resources.getOrDefault(id,0.0))){
                double tear=supplyPrices.getOrDefault(31111,Long.MAX_VALUE);
                double rune=2.0*supplyPrices.getOrDefault(560,Long.MAX_VALUE)+supplyPrices.getOrDefault(562,Long.MAX_VALUE);
                low=high=tear<=rune?high:low;
            }
            for(long tears=low;tears<=high;tears++){
                if(!visit())return;
                var choice=new TreeMap<>(resources);
                if(tears>0)choice.merge(31111,(double)tears,Double::sum);
                long runeCasts=count-tears;
                if(runeCasts>0){choice.merge(560,2.0*runeCasts,Double::sum);choice.merge(562,(double)runeCasts,Double::sum);}
                exchangeSeeds(next,state,kit,level,hours,bought,selected,acquisition,spend,balance,choice,loaded,
                    "Eye refills: "+tears+" tear casts, "+runeCasts+" rune casts (sequential)");
                if(exhausted||tears==Long.MAX_VALUE)return;
            }
        }else exchangeSeeds(next,state,kit,level,hours,bought,selected,acquisition,spend,balance,resources,loaded,"");
    }
    private static final int[] SEED_IDS={23959,23956,4207,25859};
    private static final int[] SEED_YIELDS={150,250,10,1500};
    private static final String[] SEED_NAMES={"Enhanced crystal teleport seed","Crystal armour seed","Crystal weapon seed","Enhanced crystal weapon seed"};
    private void exchangeSeeds(Map<Set<Integer>,List<Route>> next,Route state,Kit kit,int level,double hours,
            Set<Integer> bought,Map<Integer,Quote> selected,double acquisition,double spend,Map<Integer,Double> balance,
            Map<Integer,Double> resources,Map<Integer,Double> loaded,String recipe){
        double deficit=resources.getOrDefault(CraftingLedger.SHARDS,0.0)-balance.getOrDefault(CraftingLedger.SHARDS,0.0);
        if(!seedExchange||deficit<=0){
            settleResources(next,state,kit,level,hours,bought,selected,acquisition,spend,new HashMap<>(balance),resources,loaded,recipe);return;
        }
        // Only whole seeds. Do not exchange extra seeds beyond a minimal
        // cover of this stage's deficit; future exchanges can be deferred.
        double available=0;
        for(int i=0;i<SEED_IDS.length;i++){
            int id=SEED_IDS[i];
            if(supplyPrices.containsKey(id)){available=Double.POSITIVE_INFINITY;break;}
            available+=Math.floor(Math.max(0,balance.getOrDefault(id,0.0)-resources.getOrDefault(id,0.0)))*SEED_YIELDS[i];
        }
        if(available<deficit){excludedUnknown=true;return;}
        seedChoices(next,state,kit,level,hours,bought,selected,acquisition,spend,balance,resources,loaded,recipe,deficit,0,0,Integer.MAX_VALUE,new int[SEED_IDS.length]);
    }
    private void seedChoices(Map<Set<Integer>,List<Route>> next,Route state,Kit kit,int level,double hours,
            Set<Integer> bought,Map<Integer,Quote> selected,double acquisition,double spend,Map<Integer,Double> balance,
            Map<Integer,Double> resources,Map<Integer,Double> loaded,String recipe,double deficit,int depth,double produced,int smallest,int[] counts){
        if(exhausted)return;
        if(produced>=deficit){
            if(produced-smallest>=deficit)return;
            var stock=new HashMap<>(balance);var demand=new TreeMap<>(resources);
            stock.merge(CraftingLedger.SHARDS,produced,Double::sum);
            var notes=new StringJoiner(", ");
            for(int i=0;i<counts.length;i++)if(counts[i]>0){demand.merge(SEED_IDS[i],(double)counts[i],Double::sum);notes.add(counts[i]+" × "+SEED_NAMES[i]+" (seed "+SEED_IDS[i]+")");}
            settleResources(next,state,kit,level,hours,bought,selected,acquisition,spend,stock,demand,loaded,
                (recipe.isEmpty()?"":recipe+"; ")+"Exchange "+notes+" for "+(long)produced+" shards");
            return;
        }
        if(depth==SEED_IDS.length)return;
        int id=SEED_IDS[depth],yield=SEED_YIELDS[depth];
        double max=Math.ceil((deficit-produced)/yield);
        if(!supplyPrices.containsKey(id))max=Math.min(max,Math.floor(Math.max(0,balance.getOrDefault(id,0.0)-resources.getOrDefault(id,0.0))));
        // Last seed type needs only one possible count.
        double min=depth==SEED_IDS.length-1?Math.ceil((deficit-produced)/yield):0;
        if(max>Integer.MAX_VALUE){exhausted=true;return;}
        for(int n=(int)min;n<=max;n++){
            if(!visit())return;
            counts[depth]=n;
            seedChoices(next,state,kit,level,hours,bought,selected,acquisition,spend,balance,resources,loaded,recipe,deficit,depth+1,produced+(double)n*yield,n>0?Math.min(smallest,yield):smallest,counts);
            counts[depth]=0;
            if(exhausted||n==Integer.MAX_VALUE)return;
        }
    }
    private void settleResources(Map<Set<Integer>,List<Route>> next,Route state,Kit kit,int level,double hours,
            Set<Integer> bought,Map<Integer,Quote> selected,double acquisition,double spend,Map<Integer,Double> balance,
            Map<Integer,Double> resources,Map<Integer,Double> loaded,String recipe){
        boolean known=true;
        for(var entry:resources.entrySet()){
            int id=entry.getKey();double used=entry.getValue(),have=balance.getOrDefault(id,0.0);
            // Gear and supply identities must not share a balance (e.g. thrown weapons).
            if(used==0)continue;
            if(!Double.isFinite(used)||kit.gear.contains(id)||state.owned.contains(id)||quotes.containsKey(id)){known=false;break;}
            double left=Math.max(0,used-have);
            if(left>0){Long price=supplyPrices.get(id);if(price==null||id==CraftingLedger.SHARDS){known=false;break;}spend+=left*price;}
            if(have>0)balance.put(id,Math.max(0,have-used));
        }
        if(!known||!Double.isFinite(spend)){excludedUnknown=true;return;}
        var transforms=new ArrayList<Map.Entry<Integer,Integer>>();
        for(int id:bought){
            var q=selected.get(id);
            for(int component:new TreeSet<>(q.componentCredits.keySet()))
                if(state.owned.contains(component)&&!kit.gear.contains(component))transforms.add(Map.entry(id,component));
        }
        // Each owned component may be consumed or retained, but
        // never both or used twice to construct two outputs.
        for(BigInteger mask=BigInteger.ZERO;mask.bitLength()<=transforms.size();mask=mask.add(BigInteger.ONE)){
            if(mask.signum()!=0&&!visit())break;
            var consumed=new HashSet<Integer>();var transformed=new TreeMap<Integer,Set<Integer>>();
            for(var e:selected.entrySet())if(!e.getValue().requiredComponents.isEmpty()){
                consumed.addAll(e.getValue().requiredComponents);
                transformed.put(e.getKey(),new TreeSet<>(e.getValue().requiredComponents));
            }
            double actual=acquisition;boolean valid=true;
            for(int j=0;j<transforms.size();j++)if(mask.testBit(j)){
                int id=transforms.get(j).getKey(),component=transforms.get(j).getValue();
                var q=selected.get(id);
                if(!consumed.add(component)){valid=false;break;}
                actual-=q.componentCredits.get(component);
                transformed.computeIfAbsent(id,k->new TreeSet<>()).add(component);
            }
            if(!valid)continue;
            var sellable=new ArrayList<Integer>();
            if(allowSales)for(int id:new TreeSet<>(state.owned)){
                var q=quotes.get(id);
                if(!kit.gear.contains(id)&&!consumed.contains(id)&&q!=null&&q.netSale>=0&&
                    !(q.netSale==0&&fungibleSales.contains(id)))sellable.add(id);
            }
            // Match settlement's addition order. Adding each sale to cash
            // individually can round away small proceeds at a large balance.
            double maximumProceeds=0;
            for(int id:sellable)maximumProceeds+=quotes.get(id).netSale;
            if(state.cash+maximumProceeds-actual-spend<0)continue;
            sales(next,state,kit,level,bought,balance,hours,spend,actual,sellable,consumed,transformed,loaded,selected,recipe);
            if(exhausted)break;
        }
    }
    /** Stable mixed-radix enumeration of equal-value, permanently
     * unused sale items. Each digit selects a prefix of actual sorted IDs.
     * Remaining IDs are never acquired or used by any future action.
     * Guard integer proceeds <= 2^53 so different summation orders
     * cannot create floating-point distinctions. */
    private final class SaleSpace {
        final List<List<Integer>> groups;
        final BigInteger count;
        final boolean grouped;
        SaleSpace(List<Integer> ids){
            var out=new ArrayList<List<Integer>>();
            var equal=new LinkedHashMap<Long,List<Integer>>();
            for(int id:ids){
                if(fungibleSales.contains(id)){
                    long value=quotes.get(id).netSale;
                    var group=equal.get(value);
                    if(group==null){group=new ArrayList<>();equal.put(value,group);out.add(group);}
                    group.add(id);
                }else out.add(List.of(id));
            }
            groups=List.copyOf(out);
            grouped=groups.size()!=ids.size();
            var size=BigInteger.ONE;
            for(var group:groups)size=size.multiply(BigInteger.valueOf(group.size()+1L));
            count=size;
        }
        Set<Integer> sold(BigInteger ordinal){
            var sold=new TreeSet<Integer>();
            for(var group:groups){
                if(ordinal.signum()==0)break;
                var digits=ordinal.divideAndRemainder(BigInteger.valueOf(group.size()+1L));
                sold.addAll(group.subList(0,digits[1].intValue()));ordinal=digits[0];
            }
            return sold;
        }
        // At aligned block boundaries, prove that even taking every
        // lower digit cannot fund the stage. Skip only that block.
        BigInteger skip(BigInteger ordinal,double cash,double acquisition,double spend){
            var stride=BigInteger.ONE;BigInteger skip=BigInteger.ZERO;
            for(var group:groups){
                if(ordinal.mod(stride).signum()!=0)break;
                if(stride.compareTo(BigInteger.ONE)>0){
                    var maximum=ordinal.add(stride).subtract(BigInteger.ONE);
                    double proceeds=0;
                    for(int id:sold(maximum))proceeds+=quotes.get(id).netSale;
                    if(cash+proceeds-acquisition-spend<0)skip=stride;
                }
                stride=stride.multiply(BigInteger.valueOf(group.size()+1L));
            }
            return skip;
        }
    }
    // Enumerate explicitly quoted sale subsets before purchase. Keeping an
    // item may avoid a later reacquisition; never force liquidation.
    private void sales(Map<Set<Integer>,List<Route>> next,Route state,Kit kit,int level,Set<Integer> bought,
                       Map<Integer,Double> stock,double hours,double spend,double acquisition,List<Integer> sellable,Set<Integer> consumed,Map<Integer,Set<Integer>> transformed,Map<Integer,Double> loaded,Map<Integer,Quote> selected,String recipe){
        // Descend from the most expensive bit in the original mask order.
        // If even selling every undecided item cannot pay this stage,
        // skip the entire contiguous block of masks. Use the same ordered
        // double addition as settlement at the boundary; no rounded-up
        // required-cash approximation. Exhaustive mode remains the oracle.
        boolean terminal=fastestOnly&&level==finalLevel;
        // On the final stage, the route objective has no future inventory
        // constraint. Maximum finite net proceeds is optimal for fixed
        // hours/cost. Zero-value sales need not be made.
        var terminalSales=new TreeSet<Integer>();double terminalProceeds=0;
        if(terminal)for(int id:sellable)if(quotes.get(id).netSale>0){terminalSales.add(id);terminalProceeds+=quotes.get(id).netSale;}
        boolean terminalCollapse=terminal&&Double.isFinite(state.cash+terminalProceeds-acquisition-spend);
        var space=!terminalCollapse&&!fungibleSales.isEmpty()?new SaleSpace(sellable):null;
        boolean grouped=space!=null&&space.grouped;
        var count=terminalCollapse?BigInteger.ONE:grouped?space.count:BigInteger.ONE.shiftLeft(sellable.size());
        // Prove an inevitable resident limit from a feasible subcube of
        // sale choices. Fix enough high-value sales to fund the stage,
        // then let the remaining bits vary independently. Every subset
        // gives a distinct retained inventory key: bought and consumed
        // gear are disjoint from sellable. Same-key dominance cannot
        // remove the last route in any group. Never force liquidation or
        // publish partial winners. Use exact settlement addition order.
        if(compressStages&&!terminal&&!grouped&&count.compareTo(BigInteger.valueOf(stateLimit))>0&&limit-visited>stateLimit){
            int freeBits=Integer.SIZE-Integer.numberOfLeadingZeros(stateLimit);
            int fixed=sellable.size()-freeBits;
            var richest=new ArrayList<>(sellable);
            richest.sort(Comparator.comparingLong((Integer id)->quotes.get(id).netSale).reversed().thenComparingInt(Integer::intValue));
            var mandatory=new HashSet<>(richest.subList(0,fixed));
            double minimum=0,maximum=0;
            for(int id:sellable){
                long proceeds=quotes.get(id).netSale;
                maximum+=proceeds;if(mandatory.contains(id))minimum+=proceeds;
            }
            double least=state.cash+minimum-acquisition-spend,most=state.cash+maximum-acquisition-spend;
            if(least>=0&&Double.isFinite(least)&&Double.isFinite(most)){
                if(!visit())return;
                exhausted=true;limitReason="resident route-state limit";return;
            }
        }
        // These fields cannot vary between resale subsets for this
        // particular transition. Construct the history only for a route
        // that survives exact same-inventory dominance.
        var retained=new HashSet<>(state.owned);retained.removeAll(consumed);retained.addAll(bought);
        var labels=new TreeMap<Integer,String>();
        for(int id:bought){var q=selected.get(id);if(transformed.containsKey(id))labels.put(id,q.baseId!=0?
            "Transform owned base ("+q.baseId+"); load starter materials; base consumed":
            "Consume owned components "+transformed.get(id)+"; purchase missing components; "+q.acquisitionLabel);else if(!q.acquisitionLabel.isEmpty())labels.put(id,q.acquisitionLabel);}
        double totalHours=state.hours+hours;
        for(BigInteger mask=BigInteger.ZERO;mask.compareTo(count)<0;){
            if(!visit())return;
            if(compressStages&&!terminalCollapse&&grouped&&state.cash-acquisition-spend<0){
                var skip=space.skip(mask,state.cash,acquisition,spend);
                if(skip.signum()>0){mask=mask.add(skip);continue;}
            }
            if(compressStages&&!terminalCollapse&&!grouped&&!sellable.isEmpty()&&state.cash-acquisition-spend<0){
                int skip=0;
                for(int bit=sellable.size()-1;bit>=0;bit--){
                    if(mask.testBit(bit))continue;
                    var block=BigInteger.ONE.shiftLeft(bit+1).subtract(BigInteger.ONE);
                    // Only skip when no low bits have been visited in this block.
                    if(mask.and(block).signum()!=0)continue;
                    var maximum=mask.or(block.clearBit(bit));
                    double upper=0;
                    for(int i=0;i<sellable.size();i++)if(maximum.testBit(i))upper+=quotes.get(sellable.get(i)).netSale;
                    if(state.cash+upper-acquisition-spend<0){skip=bit+1;break;}
                }
                if(skip>0){mask=mask.add(BigInteger.ONE.shiftLeft(skip-1));continue;}
            }
            Set<Integer> sold;double proceeds=0;
            if(terminalCollapse){sold=terminalSales;proceeds=terminalProceeds;}
            else if(grouped){sold=space.sold(mask);for(int id:sold)proceeds+=quotes.get(id).netSale;}
            else {
                sold=new TreeSet<Integer>();
                for(int i=0;i<sellable.size();i++)if(mask.testBit(i)){
                    int id=sellable.get(i);sold.add(id);proceeds+=quotes.get(id).netSale;
                }
            }
            mask=mask.add(BigInteger.ONE);
            double cash=state.cash+proceeds-acquisition-spend;
            if(!Double.isFinite(cash)||cash<0)continue;
            var owned=new HashSet<>(retained);owned.removeAll(sold);
            Map<Integer,Double> remainingCharges;
            if(loaded.isEmpty())remainingCharges=Map.of();
            else {remainingCharges=new HashMap<>(loaded);remainingCharges.keySet().removeIf(key->!owned.contains(PrepaidCharges.owner(key)));}
            if(terminal&&!next.isEmpty()){
                var incumbent=next.values().iterator().next().get(0);
                if(incumbent.hours<totalHours||incumbent.hours==totalHours&&incumbent.cash>=cash)continue;
                next.clear();nextCount=0;
            }
            var group=next.get(owned);
            if(group!=null){
                boolean dominated=false;
                for(var prior:group)if(dominates(prior.cash,prior.hours,prior.stock,prior.loaded,cash,totalHours,stock,remainingCharges)){dominated=true;break;}
                if(dominated)continue;
                int before=group.size();
                group.removeIf(prior->dominates(cash,totalHours,stock,remainingCharges,prior.cash,prior.hours,prior.stock,prior.loaded));
                nextCount-=before-group.size();
            }
            if(nextCount>=stateLimit){exhausted=true;limitReason="resident route-state limit";return;}
            var steps=new ArrayList<>(state.steps);steps.add(new Step(level,kit.id,bought,sold,hours,spend,acquisition,proceeds,cash,labels,recipe));
            var candidate=new Route(owned,stock,cash,totalHours,steps,remainingCharges);
            if(group==null){group=new ArrayList<>();next.put(candidate.owned,group);}
            group.add(candidate);nextCount++;
        }
    }
    // Same retained inventory, at least as much of each stock resource and
    // cash, no more elapsed time: every future action remains affordable.
    private static double afterCredit(double total,double credit){
        double rest=total-credit;
        return rest<=8*Math.ulp(Math.max(total,credit))?0:rest;
    }
    private static boolean dominates(double cashA,double hoursA,Map<Integer,Double> stockA,Map<Integer,Double> loadedA,
                                     double cashB,double hoursB,Map<Integer,Double> stockB,Map<Integer,Double> loadedB){
        if(cashA<cashB||hoursA>hoursB)return false;
        for(var e:stockB.entrySet())if(stockA.getOrDefault(e.getKey(),0.0)<e.getValue())return false;
        for(var e:loadedB.entrySet())if(loadedA.getOrDefault(e.getKey(),0.0)<e.getValue())return false;
        return true;
    }
}
