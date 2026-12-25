package com.keida.ctl;

import java.util.*;
import java.util.function.BiConsumer;
import com.keida.ctl.ProgressionSearch.ChargeUse;
import com.keida.ctl.ProgressionSearch.Quote;
import com.keida.ctl.ProgressionStage.Settled;

/** Physical-resource accounting for one stage: starter obligations, loaded
 * charges, refills, alternate recipes, seed exchange and supply payment.
 * Emits every retained settlement in a stable order. Knows nothing about
 * selling gear, route dominance or which level comes next.
 * Missing quotes exclude a settlement; they never make a resource free. */
final class ProgressionSettlement {
    private static final int[] SEED_IDS={23959,23956,4207,25859};
    private static final int[] SEED_YIELDS={150,250,10,1500};
    private static final String[] SEED_NAMES={"Enhanced crystal teleport seed","Crystal armour seed","Crystal weapon seed","Enhanced crystal weapon seed"};
    private static final int EYE=31113,TEARS=31111,DEATH=560,CHAOS=562;

    private final ProgressionWork work;
    private final Map<Integer,Quote> quotes;
    private final Map<Integer,Long> supplyPrices;
    private final boolean compressStages,seedExchange;
    private final BiConsumer<ProgressionStage,Settled> sink;

    ProgressionSettlement(ProgressionWork work,Map<Integer,Quote> quotes,Map<Integer,Long> supplyPrices,
                          boolean compressStages,boolean seedExchange,BiConsumer<ProgressionStage,Settled> sink){
        this.work=work;this.quotes=quotes;this.supplyPrices=supplyPrices;
        this.compressStages=compressStages;this.seedExchange=seedExchange;this.sink=sink;
    }

    void settle(ProgressionStage stage){
        var draft=new Draft(stage);
        if(!draft.acquire()){work.unknown();return;}
        draft.consume();
        if(draft.eyeRefills>0)splitEyeRefills(draft);
        else exchangeSeeds(draft,draft.resources,"");
    }

    static double wholeCharges(double demand,int batch){
        double batches=Math.max(0,demand)/batch;
        return batch*Math.ceil(Math.max(0,batches-8*Math.ulp(batches)));
    }
    static double afterCredit(double total,double credit){
        double rest=total-credit;
        return rest<=8*Math.ulp(Math.max(total,credit))?0:rest;
    }
    private static double wholeUnits(double deficit){return Math.ceil(Math.max(0,deficit-8*Math.ulp(deficit)));}

    /** Mutable accumulator, private to a single settle() call. */
    private static final class Draft {
        final ProgressionStage stage;
        final Map<Integer,Double> minimum=new HashMap<>(),reserved=new HashMap<>();
        final Map<Integer,Double> starterSurplus=new HashMap<>(),initialPools=new HashMap<>();
        final TreeMap<Integer,Double> resources=new TreeMap<>();
        final Map<Integer,Double> loaded;
        double acquisition,starterGp,spend,eyeRefills;

        Draft(ProgressionStage stage){this.stage=stage;loaded=new HashMap<>(stage.from.loaded);}

        /** Purchase capital and what each recipe obliges the buyer to load. */
        boolean acquire(){
            for(int id:stage.bought){
                var quote=stage.selected.get(id);
                if(quote==null)return false;
                acquisition+=quote.buy;
                if(quote.initialCharges>0){
                    int key=PrepaidCharges.tome(id)&&quote.reservedStock.containsKey(28931)?PrepaidCharges.tomeKey(id,28931):id;
                    initialPools.put(key,quote.initialCharges);
                }
                boolean loadedStarter=starter(id,quote);
                stage.kit.starterByGear.getOrDefault(id,Map.of()).forEach((material,qty)->minimum.merge(material,qty,Double::sum));
                reserve(id,quote);
                if(quote.minimumGp>0&&!loadedStarter){
                    double used=stage.rate.physical.getOrDefault(quote.gpBasis,0.0)*stage.hours;
                    starterGp+=quote.minimumGp*Math.max(0,1-used/quote.minimumStock.get(quote.gpBasis));
                }
            }
            return true;
        }
        /** For fixed-recipe weapons, separate newly loaded charge capacity
         * from every other physical use. True when this stage's own charge
         * use is supplied by the starter batch. */
        private boolean starter(int id,Quote quote){
            var rate=stage.rate;
            double starter=PrepaidCharges.starterCasts(id,quote);
            boolean chargeMatch=rate.charge!=null&&rate.charge.gearId==id
                &&rate.charge.materials.equals(PrepaidCharges.materials(id))
                &&rate.charge.gpPerCharge==PrepaidCharges.gp(id);
            if(starter>0&&chargeMatch){
                double demand=rate.charge.perHour*stage.hours;
                double paid=PrepaidCharges.refillBatch(id)>0?Math.max(starter,wholeCharges(demand,PrepaidCharges.refillBatch(id))):starter;
                double surplus=Math.max(0,paid-demand);
                if(surplus>0){
                    starterSurplus.put(id,surplus);
                    starterGp+=surplus*rate.charge.gpPerCharge;
                }
            }else if(id==34715&&starter>0&&rate.charges.stream().noneMatch(c->c.gearId==id)){
                // A newly charged Obligator can train with Smash without
                // spending its prepaid Thrust charges.
                starterSurplus.put(id,starter);
            }else quote.minimumStock.forEach((material,qty)->minimum.merge(material,qty,Double::sum));
            return starter>0&&chargeMatch;
        }
        /** Activation materials, less shards already paid by corruption progress. */
        private void reserve(int id,Quote quote){
            var had=stage.from.loaded;
            int source=ProgressionAcquisition.corruptionBase(id);
            double credit=source!=0&&quote.requiredComponents.contains(source)?
                Math.min(ProgressionAcquisition.corruptionShards(id),Math.floor((had.getOrDefault(source,0.0)+had.getOrDefault(PrepaidCharges.progressKey(source),0.0))/100)):0;
            quote.reservedStock.forEach((material,qty)->{
                double actual=material==CraftingLedger.SHARDS?Math.max(0,qty-credit):qty;
                if(actual>0)reserved.merge(material,actual,Double::sum);
            });
        }

        /** Training demand after loaded charges, then unavoidable obligations. */
        void consume(){
            double hours=stage.hours;
            spend=hours*stage.rate.gpOnly+starterGp;
            stage.rate.physical.forEach((id,qty)->{if(qty>0)resources.put(id,qty*hours);});
            loaded.putAll(initialPools);
            for(var c:stage.rate.charges)
                if(stage.kit.gear.contains(c.gearId)&&(stage.from.owned.contains(c.gearId)||initialPools.containsKey(c.key)))charge(c);
            readyTomes();
            // Newly prepaid capacity is not free material stock. Only
            // the actual surplus of the paid recipe is carried forward.
            starterSurplus.forEach((id,qty)->{
                PrepaidCharges.materials(id).forEach((material,amount)->resources.merge(material,amount*qty,Double::sum));
                loaded.put(id,qty);
            });
            pipeSurplus();
            minimum.forEach((id,qty)->resources.merge(id,qty,Math::max));
            reserved.forEach((id,qty)->resources.merge(id,qty,Double::sum));
        }
        private void charge(ChargeUse c){
            double have=loaded.getOrDefault(c.key,0.0),demand=c.perHour*stage.hours;
            if(c.gearId==EYE&&c.key==EYE&&c.gpPerCharge==0&&
                (c.materials.equals(Map.of(TEARS,1.0))||c.materials.equals(Map.of(DEATH,2.0,CHAOS,1.0))))eye(c,have,demand);
            else if(PrepaidCharges.crystal(c.gearId)&&c.key==c.gearId&&c.materials.equals(Map.of(CraftingLedger.SHARDS,.01)))crystal(c,have,demand);
            else if(PrepaidCharges.refillBatch(c.gearId)>0&&c.materials.equals(PrepaidCharges.materials(c.gearId)))batch(c,have,demand);
            else if(PrepaidCharges.tome(c.gearId)&&c.materials.size()==1)tome(c,have,demand);
            else fixed(c,have,demand);
        }
        private void eye(ChargeUse c,double have,double demand){
            // Consume existing charges first, then buy whole casts using
            // either recipe. Sequential depletion permits switching;
            // no refund or simultaneous mixed loaded charges is assumed.
            eyeRefills=wholeCharges(afterCredit(demand,have),1);
            c.materials.forEach((id,q)->resources.compute(id,(k,v)->afterCredit(v==null?0:v,demand*q)));
            loaded.put(c.key,Math.max(0,have+eyeRefills-demand));
        }
        private void crystal(ChargeUse c,double have,double demand){
            // Each item needs whole shards; one shard cannot
            // be divided between two depleted armour pieces.
            double refill=wholeUnits(afterCredit(demand,have)/100);
            resources.compute(CraftingLedger.SHARDS,(k,v)->afterCredit(v==null?0:v,demand/100)+refill);
            loaded.put(c.key,Math.max(0,have+100*refill-demand));
            long progressCap=PrepaidCharges.progressCapacity(c.gearId);
            if(progressCap>0){
                int progressKey=PrepaidCharges.progressKey(c.gearId);
                loaded.put(progressKey,Math.min(progressCap,loaded.getOrDefault(progressKey,0.0)+demand));
            }
        }
        private void batch(ChargeUse c,double have,double demand){
            // Refill in whole recipe batches; banked surplus stays
            // in the weapon, not in the physical rune/vial inventory.
            double refill=wholeCharges(afterCredit(demand,have),PrepaidCharges.refillBatch(c.gearId));
            c.materials.forEach((id,amount)->resources.compute(id,(k,v)->afterCredit(v==null?0:v,demand*amount)+refill*amount));
            loaded.put(c.key,Math.max(0,have+refill-demand));
        }
        private void tome(ChargeUse c,double have,double demand){
            int page=c.materials.keySet().iterator().next();
            // Only one page type can be loaded. Switching discards the
            // old modeled balance; no refund for partially used pages.
            loaded.keySet().removeIf(k->k!=c.key&&PrepaidCharges.owner(k)==c.gearId);
            // A partially used page cannot be split into supply stock.
            double refill=wholeUnits(afterCredit(demand,have)/20);
            resources.compute(page,(k,v)->afterCredit(v==null?0:v,demand/20)+refill);
            loaded.put(c.key,Math.max(0,have+20*refill-demand));
        }
        private void fixed(ChargeUse c,double have,double demand){
            double use=Math.min(have,demand);
            if(use<=0)return;
            // Equal arithmetic quantities may differ at the last
            // floating-point bit. Do not require a market quote
            // for a rounding residual after full prepayment.
            c.materials.forEach((id,q)->resources.compute(id,(k,v)->afterCredit(v==null?0:v,q*use)));
            spend=afterCredit(spend,c.gpPerCharge*use);
            loaded.put(c.key,Math.max(0,have-use));
        }
        /** A charged tome used only for infinite runes still needs a
         * positive loaded balance. An unobserved balance gets no free credit. */
        private void readyTomes(){
            for(int id:stage.kit.gear)if(PrepaidCharges.tome(id)&&stage.rate.charges.stream().noneMatch(c->c.gearId==id)){
                boolean ready=loaded.entrySet().stream().anyMatch(e->PrepaidCharges.owner(e.getKey())==id&&e.getValue()>0);
                if(!ready){
                    resources.merge(OtherStyleOptimizer.tomePage(id),1.0,Double::sum);loaded.put(id,20.0);
                }
            }
        }
        private void pipeSurplus(){
            for(var c:stage.rate.charges)if(stage.bought.contains(c.gearId)&&c.key<0&&PrepaidCharges.pipe(c.gearId)){
                int material=PrepaidCharges.material(c.key);
                double min=minimum.getOrDefault(material,0.0);
                if(min>0&&c.materials.equals(Map.of(material,1.0))){
                    double surplus=Math.max(0,min-c.perHour*stage.hours);
                    if(surplus>0){resources.merge(material,surplus,Double::sum);loaded.put(c.key,surplus);}
                    minimum.remove(material);
                }
            }
        }
    }

    /** Every integer split may retain different future crafting or
     * casting materials. When no stock can be retained, only the
     * cheaper fully quoted recipe matters. */
    private void splitEyeRefills(Draft draft){
        var balance=draft.stage.from.stock;var resources=draft.resources;
        long count=(long)draft.eyeRefills;
        if(draft.eyeRefills>Long.MAX_VALUE||count<0){work.stop();return;}
        long low=0,high=count;
        if(!supplyPrices.containsKey(TEARS))high=Math.min(high,(long)Math.floor(spare(balance,resources,TEARS)));
        for(int rune:new int[]{DEATH,CHAOS})if(!supplyPrices.containsKey(rune))
            low=Math.max(low,count-(long)Math.floor(spare(balance,resources,rune)/(rune==DEATH?2:1)));
        if(low>high){work.unknown();return;}
        if(compressStages&&List.of(TEARS,DEATH,CHAOS).stream().noneMatch(id->balance.getOrDefault(id,0.0)>resources.getOrDefault(id,0.0))){
            double tear=supplyPrices.getOrDefault(TEARS,Long.MAX_VALUE);
            double rune=2.0*supplyPrices.getOrDefault(DEATH,Long.MAX_VALUE)+supplyPrices.getOrDefault(CHAOS,Long.MAX_VALUE);
            low=high=tear<=rune?high:low;
        }
        for(long tears=low;tears<=high;tears++){
            if(!work.visit())return;
            var choice=new TreeMap<>(resources);
            if(tears>0)choice.merge(TEARS,(double)tears,Double::sum);
            long runeCasts=count-tears;
            if(runeCasts>0){choice.merge(DEATH,2.0*runeCasts,Double::sum);choice.merge(CHAOS,(double)runeCasts,Double::sum);}
            exchangeSeeds(draft,choice,"Eye refills: "+tears+" tear casts, "+runeCasts+" rune casts (sequential)");
            if(work.exhausted()||tears==Long.MAX_VALUE)return;
        }
    }
    private static double spare(Map<Integer,Double> balance,Map<Integer,Double> demand,int id){
        return Math.max(0,balance.getOrDefault(id,0.0)-demand.getOrDefault(id,0.0));
    }

    private void exchangeSeeds(Draft draft,Map<Integer,Double> demand,String recipe){
        var balance=draft.stage.from.stock;
        double deficit=demand.getOrDefault(CraftingLedger.SHARDS,0.0)-balance.getOrDefault(CraftingLedger.SHARDS,0.0);
        if(!seedExchange||deficit<=0){pay(draft,new HashMap<>(balance),demand,recipe);return;}
        // Only whole seeds. Do not exchange extra seeds beyond a minimal
        // cover of this stage's deficit; future exchanges can be deferred.
        double available=0;
        for(int i=0;i<SEED_IDS.length;i++){
            if(supplyPrices.containsKey(SEED_IDS[i])){available=Double.POSITIVE_INFINITY;break;}
            available+=Math.floor(spare(balance,demand,SEED_IDS[i]))*SEED_YIELDS[i];
        }
        if(available<deficit){work.unknown();return;}
        new SeedChoices(draft,demand,recipe,deficit).choose(0,0,Integer.MAX_VALUE);
    }
    private final class SeedChoices {
        final Draft draft;final Map<Integer,Double> demand;final String recipe;final double deficit;
        final int[] counts=new int[SEED_IDS.length];
        SeedChoices(Draft draft,Map<Integer,Double> demand,String recipe,double deficit){
            this.draft=draft;this.demand=demand;this.recipe=recipe;this.deficit=deficit;
        }
        void choose(int depth,double produced,int smallest){
            if(work.exhausted())return;
            if(produced>=deficit){
                if(produced-smallest<deficit)exchange(produced);
                return;
            }
            if(depth==SEED_IDS.length)return;
            int id=SEED_IDS[depth],yield=SEED_YIELDS[depth];
            double max=Math.ceil((deficit-produced)/yield);
            if(!supplyPrices.containsKey(id))max=Math.min(max,Math.floor(spare(draft.stage.from.stock,demand,id)));
            // Last seed type needs only one possible count.
            double min=depth==SEED_IDS.length-1?Math.ceil((deficit-produced)/yield):0;
            if(max>Integer.MAX_VALUE){work.stop();return;}
            for(int n=(int)min;n<=max;n++){
                if(!work.visit())return;
                counts[depth]=n;
                choose(depth+1,produced+(double)n*yield,n>0?Math.min(smallest,yield):smallest);
                counts[depth]=0;
                if(work.exhausted()||n==Integer.MAX_VALUE)return;
            }
        }
        private void exchange(double produced){
            var stock=new HashMap<>(draft.stage.from.stock);var needed=new TreeMap<>(demand);
            stock.merge(CraftingLedger.SHARDS,produced,Double::sum);
            var notes=new StringJoiner(", ");
            for(int i=0;i<counts.length;i++)if(counts[i]>0){
                needed.merge(SEED_IDS[i],(double)counts[i],Double::sum);
                notes.add(counts[i]+" × "+SEED_NAMES[i]+" (seed "+SEED_IDS[i]+")");
            }
            pay(draft,stock,needed,(recipe.isEmpty()?"":recipe+"; ")+"Exchange "+notes+" for "+(long)produced+" shards");
        }
    }

    /** Use retained stock first, then buy the shortfall at known prices.
     * Takes ownership of stock. */
    private void pay(Draft draft,Map<Integer,Double> stock,Map<Integer,Double> demand,String recipe){
        var stage=draft.stage;double spend=draft.spend;
        for(var entry:demand.entrySet()){
            int id=entry.getKey();double used=entry.getValue(),have=stock.getOrDefault(id,0.0);
            if(used==0)continue;
            // Gear and supply identities must not share a balance (e.g. thrown weapons).
            if(!Double.isFinite(used)||stage.kit.gear.contains(id)||stage.from.owned.contains(id)||quotes.containsKey(id)){work.unknown();return;}
            double left=Math.max(0,used-have);
            if(left>0){
                Long price=supplyPrices.get(id);
                if(price==null||id==CraftingLedger.SHARDS){work.unknown();return;}
                spend+=left*price;
            }
            if(have>0)stock.put(id,Math.max(0,have-used));
        }
        if(!Double.isFinite(spend)){work.unknown();return;}
        sink.accept(stage,new Settled(draft.acquisition,spend,stock,draft.loaded,recipe));
    }
}
