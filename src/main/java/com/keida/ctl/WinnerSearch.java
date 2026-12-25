package com.keida.ctl;

import java.util.*;

/** Exact bounded search for the four displayed whole-kit winners, shared by
 * combat styles. It is not a frontier: use the economic reference searches
 * when every trade-off is required.
 *
 * For a fixed attack on Gemstone Crab, XP depends on a few accessory totals
 * and effects; capital, prayer and repairs are additive. An Attack fixes
 * everything that is not additive. Each goal keeps only the totals it needs.
 *
 * Styles supply attacks, slot choices and full confirmation. Their model
 * tests compare that projection with the authoritative scorer for every
 * catalog item. A winner that fails confirmation is reported so the caller
 * can use the reference. Single-worker; not reusable.
 * I is a style's item type, W its displayed option type. */
abstract class WinnerSearch<I,W> {
    static final long DEFAULT_LIMIT=1_000_000,EXTENDED_LIMIT=10_000_000;
    static final int DEFAULT_LIVE_KITS=65_536;
    enum Goal { XP,UPKEEP,GP_PER_XP,PRAYER }

    static final class Result<W> {
        final boolean complete,verified;final String limitReason;final long work;
        final Map<Goal,W> winners;
        private Result(boolean complete,boolean verified,String reason,long work,Map<Goal,W> winners){
            this.complete=complete;this.verified=verified;limitReason=reason;this.work=work;this.winners=Collections.unmodifiableMap(winners);
        }
        Optional<W> winner(Goal goal){return Optional.ofNullable(winners.get(goal));}
    }

    /** Flag: larger prayer potion doses. Lower bits are style-specific
     * effects that can only raise XP. */
    static final int RESTORE=1<<16,XP_FLAGS=RESTORE-1;
    /** Repair totals are thousandths of a GP per 45 active hours. */
    static final long UNIT=1000;static final double HOURS=45*UNIT;
    /** Added to repair when the kit's running cost cannot be priced. */
    static final long UNPRICED=1L<<58;

    /** Which totals can still matter; fewer totals means stronger pruning. */
    private enum Totals {
        XP(false,false),PRAYER(true,false),ALL(true,true);
        final boolean prayer,upkeep;
        Totals(boolean prayer,boolean upkeep){this.prayer=prayer;this.upkeep=upkeep;}
        /** exact: running cost can rise with offence, so more is not better. */
        boolean covers(Sum a,Sum b,boolean exact){
            if(exact&&upkeep&&(a.accuracy!=b.accuracy||a.damage!=b.damage||a.guard!=b.guard||((a.flags^b.flags)&XP_FLAGS)!=0))return false;
            int flags=upkeep?XP_FLAGS|RESTORE:XP_FLAGS;
            return a.cost<=b.cost&&a.accuracy>=b.accuracy&&a.damage>=b.damage&&a.guard>=b.guard&&(b.flags&~a.flags&flags)==0
                &&(!prayer||a.prayer>=b.prayer)&&(!upkeep||a.repair<=b.repair);
        }
    }
    /** Accessory totals. guard is any extra stat an attack turns into damage. */
    static class Sum {
        final long cost,repair;final int accuracy,damage,guard,prayer,flags;
        Sum(long cost,int accuracy,int damage,int guard,int prayer,long repair,int flags){
            this.cost=cost;this.accuracy=accuracy;this.damage=damage;this.guard=guard;this.prayer=prayer;this.repair=repair;this.flags=flags;
        }
    }
    /** One slot choice; second is set only for slots that are priced together. */
    static final class Choice<I> extends Sum {
        final I first,second;
        Choice(I first,I second,long cost,int accuracy,int damage,int guard,int prayer,long repair,int flags){
            super(cost,accuracy,damage,guard,prayer,repair,flags);this.first=first;this.second=second;
        }
    }
    static final class Partial<I> extends Sum {
        private final Partial<I> previous;private final Choice<I> choice;private double[] bound;
        private Partial(Partial<I> previous,Choice<I> choice,long cost,int accuracy,int damage,int guard,int prayer,long repair,int flags){
            super(cost,accuracy,damage,guard,prayer,repair,flags);this.previous=previous;this.choice=choice;
        }
        static <I> Partial<I> empty(){return new Partial<>(null,null,0,0,0,0,0,0,0);}
        Partial<I> with(Choice<I> c){
            return new Partial<>(this,c,CraftingLedger.add(cost,c.cost),accuracy+c.accuracy,damage+c.damage,guard+c.guard,prayer+c.prayer,repair+c.repair,flags|c.flags);
        }
        private void into(List<I> kit){
            for(var p=this;p.choice!=null;p=p.previous){
                if(p.choice.first!=null)kit.add(p.choice.first);
                if(p.choice.second!=null)kit.add(p.choice.second);
            }
        }
    }
    /** Remaining slots, and what the slots from each depth onward can add. */
    private static final class Slots<I> {
        List<List<Choice<I>>> choices;
        Partial<I>[][] offence;     // best offensive completions, ignoring budget
        Prayer[] prayer,restoring;  // any completion; only those with a restore boost
        long[] leastRepair;int[] leastAccuracy,leastDamage,mostAccuracy,mostDamage,mostGuard,effects;
    }
    /** Most prayer bonus obtainable for at most a given capital. */
    private static final class Prayer {
        final long[] cost;final int[] most;
        Prayer(long[] cost,int[] most){this.cost=cost;this.most=most;}
        static Prayer of(TreeMap<Long,Integer> options,long budget){
            var costs=new ArrayList<Long>();var most=new ArrayList<Integer>();int high=Integer.MIN_VALUE;
            for(var e:options.entrySet())if(e.getKey()<=budget&&e.getValue()>high){high=e.getValue();costs.add(e.getKey());most.add(high);}
            return new Prayer(costs.stream().mapToLong(Long::longValue).toArray(),most.stream().mapToInt(Integer::intValue).toArray());
        }
        void extend(TreeMap<Long,Integer> into,Choice<?> c){
            for(int i=0;i<cost.length;i++)into.merge(CraftingLedger.add(c.cost,cost[i]),c.prayer+most[i],Math::max);
        }
        /** Integer.MIN_VALUE when nothing is affordable. */
        int within(long left){
            int i=Arrays.binarySearch(cost,left);if(i<0)i=-i-2;
            return i<0?Integer.MIN_VALUE:most[i];
        }
    }
    /** A fixed way to attack. Everything here except accessories is decided. */
    abstract class Attack {
        final long cost;
        /** True when running cost rises with accuracy or damage. */
        final boolean offenceCosts;
        private Slots<I> slots;private double[] bound;
        Attack(long cost,boolean offenceCosts){this.cost=cost;this.offenceCosts=offenceCosts;}
        /** Everything that can change choices() or their flags. */
        abstract List<Object> slotKey();
        /** Legal choices per slot, unpruned. An empty row means no legal kit. */
        abstract List<List<Choice<I>>> choices();
        /** XP/hr for accessory totals; NaN or nonpositive if it awards none. */
        abstract double xp(int flags,int accuracy,int damage,int guard);
        /** GP/hr, or infinity when any part cannot be priced. Offence and XP
         * flags matter only when offenceCosts; more must never cost less. */
        abstract double upkeep(long repair,int prayer,int flags,int accuracy,int damage);
        abstract double minutes(int prayer);
        /** True when every effect flag can be scored at once, so one score of
         * the best separate totals safely overstates any completion. */
        boolean flagsCombine(){return false;}
    }
    static final class Best<I> {
        double[] key;WinnerSearch<I,?>.Attack attack;
        /** Accessories only; the attack holds its own weapon and ammunition. */
        List<I> accessories;
        private boolean improvedBy(double[] k){return key==null||compare(k,key)<0;}
        private void set(double[] k,WinnerSearch<I,?>.Attack a,Partial<I> head,Partial<I> tail){
            key=k;attack=a;accessories=new ArrayList<>();
            head.into(accessories);if(tail!=null)tail.into(accessories);
        }
    }
    private static int compare(double[] a,double[] b){
        for(int i=0;i<a.length;i++){int c=Double.compare(a[i]+0.0,b[i]+0.0);if(c!=0)return c;}
        return 0;
    }
    private static final class Stopped extends RuntimeException {
        Stopped(String reason){super(reason,null,false,false);}
    }

    final long budget;
    private final long limit;
    private final int liveKits;
    private final Map<List<Object>,Optional<Slots<I>>> slotCache=new HashMap<>();
    private long work;
    WinnerSearch(long budget,long limit,int liveKits){
        if(limit<=0||liveKits<=0||budget<0)throw new IllegalArgumentException("invalid search limits");
        this.budget=budget;this.limit=limit;this.liveKits=liveKits;
    }
    abstract List<? extends Attack> attacks();
    /** Full scoring and settlement; null when it disagrees with best.key. */
    abstract W confirm(Goal goal,Best<I> best);

    final Result<W> run(){
        try{
            var attacks=attacks();
            var winners=new EnumMap<Goal,W>(Goal.class);
            for(var goal:Goal.values()){
                var best=solve(attacks,goal);
                if(best.key==null)continue;
                var option=confirm(goal,best);
                if(option==null)return new Result<>(false,false,"winner verification failed",work,Map.of());
                winners.put(goal,option);
            }
            return new Result<>(true,true,"",work,winners);
        }catch(Stopped stop){
            // Never expose a partial winner as optimal.
            return new Result<>(false,true,stop.getMessage(),work,Map.of());
        }
    }
    final void work(long units){
        OtherStyleOptimizer.checkCancelled();
        work+=units;if(work>limit){work=limit;throw new Stopped("work limit");}
    }

    private Slots<I> slots(Attack attack,Totals totals){
        var key=new ArrayList<>(attack.slotKey());key.add(totals);key.add(attack.offenceCosts);
        var known=slotCache.get(key);
        if(known==null){known=Optional.ofNullable(build(attack,totals));slotCache.put(key,known);}
        return known.orElse(null);
    }
    private Slots<I> build(Attack attack,Totals totals){
        var s=new Slots<I>();s.choices=new ArrayList<>();
        for(var row:attack.choices()){
            work(row.size());
            var kept=undominated(row,totals,attack.offenceCosts);
            if(kept.isEmpty())return null;
            s.choices.add(kept);
        }
        s.choices.sort(Comparator.comparingInt((List<Choice<I>> row)->row.size()).reversed());
        int n=s.choices.size();
        s.offence=array(n+1);s.offence[n]=row(List.of(Partial.<I>empty()));
        s.prayer=new Prayer[n+1];s.prayer[n]=new Prayer(new long[]{0},new int[]{0});
        s.restoring=new Prayer[n+1];s.restoring[n]=new Prayer(new long[0],new int[0]);
        s.leastRepair=new long[n+1];s.leastAccuracy=new int[n+1];s.leastDamage=new int[n+1];
        s.mostAccuracy=new int[n+1];s.mostDamage=new int[n+1];s.mostGuard=new int[n+1];s.effects=new int[n+1];
        for(int depth=n-1;depth>=0;depth--){
            var next=new ArrayList<Partial<I>>();var prayer=new TreeMap<Long,Integer>();var restoring=new TreeMap<Long,Integer>();
            long repair=Long.MAX_VALUE;int accuracy=Integer.MAX_VALUE,damage=Integer.MAX_VALUE;
            for(var c:s.choices.get(depth)){
                work(1+s.offence[depth+1].length);
                for(var tail:s.offence[depth+1])next.add(tail.with(c));
                s.prayer[depth+1].extend(prayer,c);
                ((c.flags&RESTORE)!=0?s.prayer:s.restoring)[depth+1].extend(restoring,c);
                repair=Math.min(repair,c.repair);accuracy=Math.min(accuracy,c.accuracy);damage=Math.min(damage,c.damage);
            }
            s.leastRepair[depth]=Math.min(UNPRICED,repair+s.leastRepair[depth+1]);
            s.leastAccuracy[depth]=accuracy+s.leastAccuracy[depth+1];s.leastDamage[depth]=damage+s.leastDamage[depth+1];
            next.sort(Comparator.comparingInt((Partial<I> p)->-p.accuracy).thenComparingInt(p->-p.damage).thenComparingInt(p->-p.guard)
                .thenComparingInt(p->-Integer.bitCount(p.flags&XP_FLAGS)).thenComparingLong(p->p.cost));
            var kept=new ArrayList<Partial<I>>();
            next:for(var p:next){
                OtherStyleOptimizer.checkCancelled();
                for(var q:kept)if(q.damage>=p.damage&&q.guard>=p.guard&&(p.flags&~q.flags&XP_FLAGS)==0)continue next;
                kept.add(p);
            }
            s.offence[depth]=row(kept);
            s.mostAccuracy[depth]=s.mostDamage[depth]=s.mostGuard[depth]=Integer.MIN_VALUE;
            for(var p:kept){
                s.mostAccuracy[depth]=Math.max(s.mostAccuracy[depth],p.accuracy);s.mostDamage[depth]=Math.max(s.mostDamage[depth],p.damage);
                s.mostGuard[depth]=Math.max(s.mostGuard[depth],p.guard);s.effects[depth]|=p.flags&XP_FLAGS;
            }
            s.prayer[depth]=Prayer.of(prayer,budget);s.restoring[depth]=Prayer.of(restoring,budget);
        }
        return s;
    }
    @SuppressWarnings("unchecked") private static <I> Partial<I>[][] array(int n){return (Partial<I>[][])new Partial<?>[n][];}
    @SuppressWarnings("unchecked") private static <I> Partial<I>[] row(List<Partial<I>> kits){return (Partial<I>[])kits.toArray(new Partial<?>[0]);}
    private static final Comparator<Sum> CHEAPEST=Comparator.comparingLong((Sum s)->s.cost).thenComparingInt(s->-s.accuracy).thenComparingInt(s->-s.damage);
    private static <T extends Sum> List<T> undominated(List<T> rows,Totals totals,boolean exact){
        rows=new ArrayList<>(rows);rows.sort(CHEAPEST);var kept=new ArrayList<T>();
        next:for(var row:rows){
            OtherStyleOptimizer.checkCancelled();
            for(var better:kept)if(totals.covers(better,row,exact))continue next;
            kept.add(row);
        }
        return kept;
    }

    /** Lexicographic goal, smaller is better. Every goal ends with running
     * cost, so equal winners prefer the cheaper kit to train with. */
    static double[] key(Goal goal,double xp,double cost,double upkeep,double minutes){
        xp=steady(xp);upkeep=steady(upkeep);minutes=steady(minutes);
        switch(goal){
            case XP:return new double[]{-xp,cost,upkeep};
            case UPKEEP:return new double[]{upkeep,-xp,cost};
            case GP_PER_XP:return new double[]{steady(TrainingEconomics.costPerMillion(xp,upkeep)),-xp,cost};
            default:return new double[]{-minutes,-xp,cost,upkeep};
        }
    }
    /** Drop rounding noise, so equal values tie instead of letting a
     * difference of 1e-12 GP outrank a real difference in XP. Rounding is
     * monotonic, so a bound still never excludes a better kit. */
    private static double steady(double v){return Double.isInfinite(v)?v:Math.rint(v*1e6)/1e6;}
    static boolean near(double a,double b){return a==b||Math.abs(a-b)<=1e-9*Math.max(1,Math.max(Math.abs(a),Math.abs(b)));}
    /** Compare a fully scored kit with the projected winner. */
    static boolean confirms(Goal goal,Best<?> best,double xp,long cost,double upkeep,double minutes){
        var actual=key(goal,xp,cost,Double.isFinite(upkeep)?upkeep:Double.POSITIVE_INFINITY,minutes);
        for(int i=0;i<actual.length;i++)if(!near(actual[i],best.key[i])&&!(Math.abs(actual[i]-best.key[i])<=2.5e-6))return false;
        return true;
    }
    private static Totals totals(Goal goal){
        return goal==Goal.XP?Totals.XP:goal==Goal.PRAYER?Totals.PRAYER:Totals.ALL;
    }
    private Best<I> solve(List<? extends Attack> attacks,Goal goal){
        var best=new Best<I>();
        pass(attacks,goal,totals(goal),false,best);
        // Break exact XP/capital or prayer ties by running cost. Only kits
        // equal to the winner survive the bound, so this pass is small.
        if(best.key!=null&&totals(goal)!=Totals.ALL)pass(attacks,goal,Totals.ALL,true,best);
        return best;
    }
    private void pass(List<? extends Attack> attacks,Goal goal,Totals totals,boolean ties,Best<I> best){
        var open=new ArrayList<Attack>();
        for(var attack:attacks){
            Attack a=attack;
            a.slots=slots(a,totals);
            if(a.slots==null)continue;
            a.bound=bound(a,Partial.empty(),0,goal,ties,best,true);
            if(a.bound!=null)open.add(a);
        }
        open.sort((a,b)->compare(a.bound,b.bound));
        if(!ties){
            // A narrow first look finds a strong winner that lets the
            // exact pass skip most attacks. It never decides the result.
            int tried=0;
            for(var attack:open)if(best.improvedBy(attack.bound)){extend(attack,goal,false,best,40);if(++tried==12)break;}
        }
        for(var attack:open)if(best.improvedBy(attack.bound)&&bound(attack,Partial.empty(),0,goal,ties,best,false)!=null)extend(attack,goal,ties,best,0);
    }
    /** Best conceivable key for any completion of this partial kit, or null
     * when none can improve on the current winner. quick settles for a
     * looser one-score bound where the attack supports it. */
    private double[] bound(Attack attack,Partial<I> kit,int depth,Goal goal,boolean ties,Best<I> best,boolean quick){
        var s=attack.slots;long left=budget-attack.cost-kit.cost;
        int more=s.prayer[depth].within(left);
        if(more==Integer.MIN_VALUE)return null;
        // Unpriced until the tie pass, so any known running cost improves on it.
        double minutes=0,upkeep=Double.POSITIVE_INFINITY;
        if(goal==Goal.PRAYER){minutes=steady(attack.minutes(kit.prayer+more));if(Double.isNaN(minutes))return null;}
        if(ties||totals(goal)==Totals.ALL){
            // The most prayer and a restore boost may need the same slot, so
            // price completions with and without the boost separately.
            long repair=Math.min(UNPRICED,kit.repair+s.leastRepair[depth]);int accuracy=kit.accuracy+s.leastAccuracy[depth],damage=kit.damage+s.leastDamage[depth];
            double cheapest=attack.upkeep(repair,kit.prayer+more,kit.flags,accuracy,damage);
            int boosted=s.restoring[depth].within(left);
            if((kit.flags&RESTORE)==0&&boosted!=Integer.MIN_VALUE)
                cheapest=Math.min(cheapest,attack.upkeep(repair,kit.prayer+boosted,kit.flags|RESTORE,accuracy,damage));
            upkeep=steady(cheapest);
            if(!ties&&upkeep==Double.POSITIVE_INFINITY)return null;
        }
        if(best.key!=null&&(goal==Goal.PRAYER&&-minutes>best.key[0]||goal==Goal.UPKEEP&&upkeep>best.key[0]))return null;
        if(attack.flagsCombine()&&s.offence[depth].length>1){
            work(1);
            double most=attack.xp(kit.flags|s.effects[depth],kit.accuracy+s.mostAccuracy[depth],kit.damage+s.mostDamage[depth],kit.guard+s.mostGuard[depth]);
            if(!(most>0))return null;
            var loose=key(goal,most,attack.cost+kit.cost,upkeep,minutes);
            if(!best.improvedBy(loose))return null;
            if(quick)return loose;
        }
        work(1+s.offence[depth].length);
        double xp=Double.NEGATIVE_INFINITY;
        for(var tail:s.offence[depth]){
            double value=attack.xp(kit.flags|tail.flags,kit.accuracy+tail.accuracy,kit.damage+tail.damage,kit.guard+tail.guard);
            if(value>xp)xp=value;
            // Each completion is a real kit. When affordable, it is a result.
            if(goal==Goal.XP&&!ties&&value>0&&tail.cost<=left){
                var k=key(goal,value,attack.cost+kit.cost+tail.cost,Double.POSITIVE_INFINITY,0);
                if(best.improvedBy(k))best.set(k,attack,kit,tail);
            }
        }
        if(!(xp>0))return null;
        var k=key(goal,xp,attack.cost+kit.cost,upkeep,minutes);
        return best.improvedBy(k)?k:null;
    }
    private void extend(Attack attack,Goal goal,boolean ties,Best<I> best,int width){
        var totals=ties?Totals.ALL:totals(goal);var s=attack.slots;int slots=s.choices.size();
        List<Partial<I>> layer=List.of(Partial.empty());
        for(int depth=0;depth<slots;depth++){
            var next=new ArrayList<Partial<I>>();
            for(var kit:layer){
                if(kit.bound!=null&&!best.improvedBy(kit.bound))continue;
                for(var c:s.choices.get(depth)){
                    if(c.cost>budget-attack.cost-kit.cost)break; // cheapest first
                    var made=kit.with(c);made.bound=bound(attack,made,depth+1,goal,ties,best,false);
                    if(made.bound==null)continue;
                    next.add(made);if(next.size()>liveKits)throw new Stopped("partial-kit memory limit");
                }
            }
            if(width>0){
                next.sort((a,b)->compare(a.bound,b.bound));
                layer=next.size()>width?new ArrayList<>(next.subList(0,width)):next;
            }else{
                next.removeIf(kit->!best.improvedBy(kit.bound));
                layer=undominated(next,totals,attack.offenceCosts);
            }
        }
        // With no slots left the bound is the kit's own exact value.
        for(var kit:layer)if(best.improvedBy(kit.bound))best.set(kit.bound,attack,kit,null);
    }
}
