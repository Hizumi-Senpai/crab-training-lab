package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryType;
import java.util.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;

/** Deterministic developer fixtures. No live account, network, or stored bank inputs. */
public final class XpBenchmark {
    static final GearCatalog.Levels MAX=new GearCatalog.Levels(99,99,99,99,99,99,
        Map.of("leviathan",1,"duke",1,"prayer",99));
    static Map<Integer,Long> quotes(){
        Map<Integer,Long> quotes=new HashMap<>();
        for(int id:ITEMS.keySet())quotes.put(id,1_000_000L+(id%100)*50_000L);
        for(int id:SUPPLIES)quotes.put(id,100L);
        return quotes;
    }
    static long gc(){return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(b->b.getCollectionCount()).sum();}
    static String witness(Plan p){
        var ids=new TreeMap<String,Integer>();
        p.kit.forEach((slot,item)->ids.put(slot.name(),item.gear.getId()));
        return ids+" "+p.spell+" "+p.xp+" "+p.cost+" "+p.upkeep+" "+p.result.getAccuracy()+" "+
            p.result.getMaxHit()+" "+p.result.getAttackSpeed()+" "+p.result.getDps();
    }
    static void wornBench() throws Exception {
        var prices=quotes();
        for(boolean range:new boolean[]{true,false}){
            var snap=EquipmentSnapshot.empty().containers(range?Set.of(12926,27235,27238,27241,22109):Set.of(1381,12002),Set.of());
            long[] samples=new long[200];
            for(int n=-30;n<samples.length;n++){
                long start=System.nanoTime();
                var result=WornEvaluator.evaluate(snap,range,MAX,false,PrayerBonuses.NONE,.9,0,null,prices);
                if(result.plan==null)throw new AssertionError(result.description);
                if(n>=0)samples[n]=System.nanoTime()-start;
            }
            Arrays.sort(samples);
            System.out.printf("Worn %s p50/p95/p99_ms %.4f %.4f %.4f%n",range?"R":"M",samples[99]/1e6,samples[189]/1e6,samples[197]/1e6);
        }
        var panel=new OtherStylePanel[1];
        long[] samples=new long[30];
        for(int n=-3;n<samples.length;n++){
            var ready=new java.util.concurrent.CompletableFuture<Long>();
            long start=System.nanoTime();
            javax.swing.SwingUtilities.invokeAndWait(()->{
                var p=new OtherStylePanel(null);panel[0]=p;
                p.mode(true);
                field(p,"Style view 0",javax.swing.JToggleButton.class).doClick(0);
                var label=field(p,"Style estimated XP",javax.swing.JLabel.class);
                label.addPropertyChangeListener("text",e->{if(label.getText().contains("XP/hr"))ready.complete(System.nanoTime());});
                p.snapshot(MAX,EquipmentSnapshot.empty().containers(Set.of(861,882,10499),Set.of()),Map.of());
            });
            long end=ready.get(5,java.util.concurrent.TimeUnit.SECONDS);
            if(n>=0)samples[n]=end-start;
            javax.swing.SwingUtilities.invokeAndWait(()->panel[0].cancel());
        }
        Arrays.sort(samples);
        System.out.printf("EDT incl panel creation p50/p95_ms %.3f %.3f%n",samples[14]/1e6,samples[28]/1e6);
    }
    static <T> T field(java.awt.Container root,String name,Class<T> type){
        for(var child:root.getComponents()){
            if(name.equals(child.getName()))return type.cast(child);
            if(child instanceof java.awt.Container){
                T result=field((java.awt.Container)child,name,type);
                if(result!=null)return result;
            }
        }
        return null;
    }
    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        String fixture=args[0];
        if(fixture.equals("unlocks")){
            var ex=new HashMap<String,Integer>();
            for(var i:ITEMS.values())ex.putAll(i.extra);
            ex.replaceAll((k,v)->99);
            ex.put(CraftingLedger.ACTIVE,1);ex.put("ancient",1);ex.put("kingdom",1);ex.put("slayer",99);
            var unlocked=new GearCatalog.Levels(99,99,99,99,99,99,ex);
            for(int n=0;n<Integer.parseInt(args[1]);n++)for(boolean r:new boolean[]{true,false})
                measure(n,r,unlocked,Set.of(),quotes(),Long.MAX_VALUE,true);
            return;
        }
        if(fixture.equals("ready-candidate-bank")){
            for(int n=0;n<Integer.parseInt(args[1]);n++)for(boolean range:new boolean[]{true,false}){
                var owned=range?Set.of(861,882,10499,1065,2487,2489,2491,1099,2493,2495,2497,
                    1135,2499,2501,2503,1167,1169,2581,1718,1731,6585,2577,4129,22234,6733,11771):
                    Set.of(1387,20714,4089,4091,4093,4095,4097,4099,4101,4103,4105,4107,
                    4109,4111,4113,4115,4117,6916,6918,6924,1718,1731,6585,777,22975,3393);
                var supplies=new HashMap<Integer,Long>();for(int id:SUPPLIES)supplies.put(id,100L);supplies.put(882,100L);
                var ready=new AfkTraining.Inputs(10,99,10,true,Map.of("item:882",2000L,"item:556",2000L,"item:558",2000L,"item:554",2000L,"pool:tome:20714",2000L));
                var lv=new GearCatalog.Levels(99,99,99,80,80,99,Map.of("prayer",99));
                var spell=range?null:Spell.FIRE_STRIKE;
                for(boolean compact:new boolean[]{false,true}){
                    long start=System.nanoTime();
                    var a=AfkGearSearch.style(owned,lv,range,false,PrayerBonuses.NONE,supplies,range?882:0,spell,ready,5,1_000_000,Map.of(),0,compact);
                    System.out.printf("ready-bank AFK %s run=%d compact=%s ms=%.3f complete=%s visited=%d scored=%d best=%.12f longest=%.12f%n",
                        range?"R":"M",n,compact,(System.nanoTime()-start)/1e6,a.complete,a.visited,a.scored,
                        a.fastest==null?0:a.fastest.profile.xp,a.longest==null?0:a.longest.minutes);
                    start=System.nanoTime();
                    var g=ProgressionCatalog.style(lv,range,82,owned,Map.of(),Set.of(),0,1_000_000,false,PrayerBonuses.NONE,1,supplies,range?882:0,spell,0,
                        ProgressionCandidates.PrayerScenario.NONE,compact);
                    long gen=System.nanoTime()-start;
                    var retained=new HashSet<>(owned);retained.removeAll(supplies.keySet());
                    var r=ProgressionSearchCalls.search(TrainingMath.xpForLevel(80),82,g.kits,retained,10_000_000,Map.of(),Map.of(),supplies,false,1_000_000,true);
                    System.out.printf("ready-bank route %s run=%d compact=%s gen_ms=%.3f complete=%s visited=%d kits=%d route=%s routeVisits=%d hours=%.12f cash=%.12f%n",
                        range?"R":"M",n,compact,gen/1e6,g.complete,g.visited,g.kits.size(),r.status,r.visited,
                        r.fastest().map(x->x.hours).orElse(-1.0),r.fastest().map(x->x.cash).orElse(-1.0));
                }
            }
            return;
        }
        if(fixture.equals("economic-all-attacks")){
            var ex=new HashMap<>(MAX.extra);ex.put(CraftingLedger.ACTIVE,1);ex.put("ancient",1);ex.put("kingdom",1);ex.put("slayer",99);
            var lv=new GearCatalog.Levels(99,99,99,99,99,99,ex);
            for(int n=0;n<Integer.parseInt(args[1]);n++)for(boolean r:new boolean[]{true,false})for(long budget:new long[]{0,5_000_000,10_000_000}){
                var owned=r?Set.of(861,10499,11212,892):Set.of(1381,1387,4675,11905);
                long start=System.nanoTime();
                var result=EconomicSearch.search(r,lv,owned,quotes(),budget,false,PrayerBonuses.NONE,.9,0,null,false,99,12,EconomicSearch.EXTENDED_LIMIT,true,true,false);
                System.out.printf("all-attacks %s run=%d gp=%d ms=%.3f complete=%s visited=%d scored=%d frontier=%d peak=%d compactRejected=%d reason=%s%n",
                    r?"R":"M",n,budget,(System.nanoTime()-start)/1e6,result.complete,result.visited,result.scored,result.options.size(),result.peakPrefixes,result.compactRejected,result.limitReason);
            }
            return;
        }
        if(fixture.equals("economic-melee-bank")){
            var pool=new ArrayList<CrabOptimizer.Gear>();var offers=new ArrayList<UpgradePlanner.Quote>();var owned=new HashSet<Integer>();
            int[] weapons={4151,4587,12006,28810,19553,22325,34715,34717,21015,11802};
            for(int id:weapons){
                var e=GearCatalog.ITEMS.get(id);if(e==null||!MAX.permits(e)||e.slot!=GearCatalog.Slot.WEAPON)continue;
                var g=new CrabOptimizer.Gear(e,50+id%80,50+id%80,50+id%80,50+id%80);
                pool.add(g);owned.add(id);
            }
            int[] accessories={1127,2615,2623,1079,2617,2625,11832,11834,1718,1731,6585,19553,7462,7461,13202,6737,11840,6570,12954,22322,22326,22327,22328};
            for(int id:accessories){
                var e=GearCatalog.ITEMS.get(id);if(e==null||!MAX.permits(e)||e.slot==GearCatalog.Slot.WEAPON||owned.contains(id))continue;
                var g=new CrabOptimizer.Gear(e,id%15,id%15,id%15,id%9,30,30,30,30,id%6);
                if(id%2==0){pool.add(g);owned.add(id);}else offers.add(new UpgradePlanner.Quote(g,100L+id%300));
            }
            var prices=new TrainingUpkeep.Prices(0,0,8000,0,0,1000000);
            for(int n=0;n<Integer.parseInt(args[1]);n++){
                long start=System.nanoTime();
                var r=MeleeEconomicSearch.search(pool,owned,offers,MAX,TrainingMath.Skill.ATTACK,false,.9,CrabOptimizer.Boost.PIETY,1500,false,prices,0,100000,true,true,false);
                System.out.printf("melee-bank run=%d ms=%.3f complete=%s visited=%d scored=%d frontier=%d%n",n,(System.nanoTime()-start)/1e6,r.complete,r.visited,r.scored,r.options.size());
            }
            return;
        }
        if(fixture.equals("factored-resale-route")){
            var owned=new TreeSet<Integer>();var quotes=new HashMap<Integer,ProgressionSearch.Quote>();
            for(int id=1;id<=24;id++){owned.add(id);quotes.put(id,new ProgressionSearch.Quote(10,10));}
            owned.add(101);owned.add(102);quotes.put(102,new ProgressionSearch.Quote(1000,50));
            quotes.put(103,new ProgressionSearch.Quote(200,-1));
            var kits=List.of(new ProgressionSearch.Kit("early",Set.of(101),l->new ProgressionSearch.Rate(100,0,Map.of())),
                new ProgressionSearch.Kit("late",Set.of(102,103),l->l>=3?new ProgressionSearch.Rate(1000,0,Map.of()):null));
            for(int n=0;n<Integer.parseInt(args[1]);n++)for(boolean fastest:new boolean[]{false,true}){
                long start=System.nanoTime();
                var r=fastest?ProgressionSearch.searchFastest(0,5,kits,owned,0,quotes,Map.of(),Map.of(),true,100000,Map.of(),4096,false):
                    ProgressionSearchCalls.search(0,5,kits,owned,0,quotes,Map.of(),Map.of(),true,100000,true);
                System.out.printf("factored-route run=%d fastestOnly=%s ms=%.3f status=%s visits=%d options=%d fastest=%.12f cash=%.12f retained=%s reason=%s%n",
                    n,r.fastestOnly,(System.nanoTime()-start)/1e6,r.status,r.visited,r.options.size(),r.fastest().map(p->p.hours).orElse(-1.0),
                    r.fastest().map(p->p.cash).orElse(-1.0),r.fastest().map(p->new TreeSet<>(p.owned)).orElseGet(TreeSet::new),r.limitReason);
            }
            return;
        }
        if(fixture.equals("mixed-retained-route")){
            var owned=new HashSet<Integer>();var kits=new ArrayList<ProgressionSearch.Kit>();
            for(int i=1;i<=60;i++){
                final int n=i;owned.add(i);
                kits.add(new ProgressionSearch.Kit("owned"+i,Set.of(i,90),l->new ProgressionSearch.Rate(100+n,0,Map.of(101,40.0))));
                kits.add(new ProgressionSearch.Kit("upgrade"+i,Set.of(i,91),l->new ProgressionSearch.Rate(200+n,0,Map.of(102,40.0))));
            }
            owned.add(90);owned.add(92);
            var q=Map.of(90,new ProgressionSearch.Quote(30,20),91,new ProgressionSearch.Quote(40,25),92,new ProgressionSearch.Quote(20,10));
            for(int n=0;n<Integer.parseInt(args[1]);n++){
                long start=System.nanoTime();
                var r=ProgressionSearchCalls.search(0,6,kits,owned,150,q,Map.of(101,30.0,102,20.0),Map.of(101,1L,102,2L),true,1_000_000,true);
                var witnesses=new TreeSet<String>();
                for(var p:r.options)witnesses.add(new TreeSet<>(p.owned)+"/"+new TreeMap<>(p.stock)+"/"+new TreeMap<>(p.loaded)+"/"+p.cash+"/"+p.hours);
                System.out.printf("mixed-route run=%d ms=%.3f status=%s visits=%d frontier=%d objectiveHash=%08x fastest=%.12f reason=%s%n",
                    n,(System.nanoTime()-start)/1e6,r.status,r.visited,r.options.size(),witnesses.hashCode(),r.fastest().map(p->p.hours).orElse(-1.0),r.limitReason);
            }
            return;
        }
        if(fixture.equals("economic-range-capacity")){
            var ex=new HashMap<>(MAX.extra);ex.put(CraftingLedger.ACTIVE,1);ex.put("ancient",1);ex.put("kingdom",1);ex.put("slayer",99);
            var lv=new GearCatalog.Levels(99,99,99,99,99,99,ex);
            for(int n=0;n<Integer.parseInt(args[1]);n++)for(boolean all:new boolean[]{false,true}){
                for(long cap:new long[]{all?5_000_000:20_000_000,all?10_000_000:Long.MAX_VALUE}){
                    long start=System.nanoTime();
                    var result=EconomicSearch.search(true,all?lv:MAX,all?Set.of(861,10499,11212,892):Set.of(861),quotes(),cap,false,PrayerBonuses.NONE,.9,all?0:882,null,false,99,12,EconomicSearch.EXTENDED_LIMIT,true,true,false,0);
                    var objectives=new TreeSet<String>();
                    for(var o:result.options)objectives.add(String.format(Locale.US,"%.9f/%d/%.9f/%.9f",o.plan.xp,o.plan.cost,o.upkeep,o.prayerMinutes));
                    System.out.printf("range-capacity all=%s run=%d gp=%d ms=%.3f complete=%s visited=%d scored=%d frontier=%d objectiveHash=%08x peak=%d reason=%s%n",
                        all,n,cap,(System.nanoTime()-start)/1e6,result.complete,result.visited,result.scored,result.options.size(),objectives.hashCode(),result.peakPrefixes,result.limitReason);
                }
            }
            return;
        }
        if(fixture.equals("economic-magic-capacity")){
            var ex=new HashMap<>(MAX.extra);ex.put(CraftingLedger.ACTIVE,1);ex.put("ancient",1);ex.put("kingdom",1);ex.put("slayer",99);
            var levels=new GearCatalog.Levels(99,99,99,99,99,99,ex);
            for(int n=0;n<Integer.parseInt(args[1]);n++)for(boolean all:new boolean[]{false,true}){
                for(long cap:new long[]{all?5_000_000:10_000_000,all?10_000_000:20_000_000,Long.MAX_VALUE}){
                    long start=System.nanoTime();
                    var result=EconomicSearch.search(false,all?levels:MAX,all?Set.of(1381,1387,4675,11905):Set.of(1387),quotes(),cap,false,PrayerBonuses.NONE,.9,0,all?null:Spell.FIRE_STRIKE,false,99,12,
                        5_000_000,true,true,false,0);
                    var objectives=new TreeSet<String>();
                    for(var o:result.options)objectives.add(String.format(Locale.US,"%.9f/%d/%.9f/%.9f",o.plan.xp,o.plan.cost,o.upkeep,o.prayerMinutes));
                    System.out.printf("magic-capacity all=%s run=%d gp=%d ms=%.3f complete=%s visited=%d scored=%d frontier=%d objectiveHash=%08x peak=%d branchRejected=%d reason=%s%n",
                        all,n,cap,(System.nanoTime()-start)/1e6,result.complete,result.visited,result.scored,result.options.size(),objectives.hashCode(),result.peakPrefixes,result.branchRejected,result.limitReason);
                }
            }
            return;
        }
        if(fixture.equals("economic-magic-extended")){
            for(int n=0;n<Integer.parseInt(args[1]);n++)for(long cap:new long[]{10_000_000,20_000_000})for(int scope:new int[]{0,1387}){
                long start=System.nanoTime();
                var result=EconomicSearch.search(false,MAX,Set.of(1387),quotes(),cap,false,PrayerBonuses.NONE,.9,0,Spell.FIRE_STRIKE,false,99,12,
                    EconomicSearch.EXTENDED_LIMIT,true,true,false,scope);
                var objectives=new TreeSet<String>();
                for(var o:result.options)objectives.add(String.format(Locale.US,"%.9f/%d/%.9f/%.9f",o.plan.xp,o.plan.cost,o.upkeep,o.prayerMinutes));
                System.out.printf("magic-extended run=%d gp=%d weapon=%d ms=%.3f complete=%s visited=%d scored=%d frontier=%d objectiveHash=%08x peak=%d reason=%s%n",
                    n,cap,scope,(System.nanoTime()-start)/1e6,result.complete,result.visited,result.scored,result.options.size(),objectives.hashCode(),result.peakPrefixes,result.limitReason);
            }
            return;
        }
        if(fixture.equals("economic-deep")||fixture.equals("economic-ledger-deep")){
            var levels=MAX;
            if(fixture.equals("economic-ledger-deep")){var ex=new HashMap<>(MAX.extra);ex.put(CraftingLedger.ACTIVE,1);levels=new GearCatalog.Levels(99,99,99,99,99,99,ex);}
            for(boolean r:new boolean[]{true,false})for(long cap:new long[]{20_000_000,Long.MAX_VALUE}){
                long start=System.nanoTime();
                var result=EconomicSearch.search(r,levels,Set.of(r?861:1387),quotes(),cap,false,PrayerBonuses.NONE,.9,r?882:0,r?null:Spell.FIRE_STRIKE,false,99,12,1_000_000,true,true,false);
                System.out.printf("deep %s budget=%d ms=%.3f complete=%s visited=%d scored=%d frontier=%d peak=%d builds=%d reuse=%d compactRejected=%d reason=%s%n",r?"R":"M",cap,(System.nanoTime()-start)/1e6,result.complete,result.visited,result.scored,result.options.size(),result.peakPrefixes,result.frontierBuilds,result.sharedWeapons,result.compactRejected,result.limitReason);
            }
            return;
        }
        if(fixture.equals("economic-budget")||fixture.equals("economic-ledger-budget")){
            var levels=MAX;
            if(fixture.equals("economic-ledger-budget")){var ex=new HashMap<>(MAX.extra);ex.put(CraftingLedger.ACTIVE,1);levels=new GearCatalog.Levels(99,99,99,99,99,99,ex);}
            for(int n=0;n<Integer.parseInt(args[1]);n++)for(boolean r:new boolean[]{true,false}){
                int weapon=r?861:1387;
                for(long budget:new long[]{5_000_000,10_000_000,20_000_000})for(int scope:new int[]{0,weapon}){
                    long start=System.nanoTime();
                    var result=EconomicSearch.search(r,levels,Set.of(weapon),quotes(),budget,false,PrayerBonuses.NONE,.9,
                        r?882:0,r?null:Spell.FIRE_STRIKE,false,99,12,EconomicSearch.DEFAULT_LIMIT,true,true,false,scope);
                    System.out.printf("budget %s run=%d gp=%d weapon=%d ms=%.3f complete=%s visited=%d scored=%d frontier=%d%n",
                        r?"R":"M",n,budget,scope,(System.nanoTime()-start)/1e6,result.complete,result.visited,result.scored,result.options.size());
                }
            }
            return;
        }
        if(fixture.equals("economic-scaling")){
            for(int n=0;n<Integer.parseInt(args[1]);n++)for(boolean r:new boolean[]{true,false}){
                var owned=EconomicScalingTest.ordinaryBank(r);
                var limitedQuotes=new HashMap<Integer,Long>();
                var prices=quotes();
                for(int id:owned)limitedQuotes.put(id,prices.get(id));
                for(int id:SUPPLIES)limitedQuotes.put(id,prices.get(id));
                limitedQuotes.put(882,100L);
                for(String scope:new String[]{"ordinary-owned","ordinary-priced","full-priced"}){
                    var stock=scope.equals("ordinary-owned")?owned:Set.of(r?861:1381);
                    long budget=scope.equals("ordinary-owned")?0:Long.MAX_VALUE;
                    var q=scope.equals("full-priced")?prices:limitedQuotes;
                    long start=System.nanoTime();
                    var result=EconomicSearch.search(r,MAX,stock,q,budget,false,PrayerBonuses.NONE,.9,r?882:0,
                        r?null:Spell.FIRE_STRIKE,false,99,12,EconomicSearch.DEFAULT_LIMIT,true,true,false);
                    System.out.printf("scaling %s %s run=%d wall_ms=%.3f complete=%s visited=%d scored=%d frontier=%d%n",
                        r?"R":"M",scope,n,(System.nanoTime()-start)/1e6,result.complete,result.visited,result.scored,result.options.size());
                    if(!scope.equals("full-priced")&&!result.complete)throw new AssertionError("ordinary fixture incomplete");
                    if(!result.complete&&!result.options.isEmpty())throw new AssertionError("partial winners exposed");
                }
            }
            return;
        }
        if(fixture.equals("economics")){
            for(int n=0;n<Integer.parseInt(args[1]);n++)for(boolean r:new boolean[]{true,false}){
                var owned=r?Set.of(861,10499,1718,19547,27235,27238,27241):Set.of(1381,1387,12002,1718,21018,21021,21024);
                long start=System.nanoTime();
                var result=EconomicSearch.search(r,MAX,owned,quotes(),0,false,PrayerBonuses.NONE,.9,0,
                    r?null:Spell.FIRE_STRIKE,false,99,12,EconomicSearch.DEFAULT_LIMIT);
                System.out.printf("economics %s run=%d wall_ms=%.3f complete=%s visited=%d scored=%d frontier=%d%n",r?"R":"M",n,
                    (System.nanoTime()-start)/1e6,result.complete,result.visited,result.scored,result.options.size());
                if(!result.complete||result.best(TrainingEconomics.Order.XP).isEmpty())throw new AssertionError("fixture incomplete");
            }
            var melee=new ArrayList<CrabOptimizer.Gear>();
            melee.add(new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4151),0,82,0,82));
            melee.add(new CrabOptimizer.Gear(GearCatalog.ITEMS.get(12006),0,90,0,86));
            melee.add(new CrabOptimizer.Gear(GearCatalog.ITEMS.get(1718),0,0,0,0,0,0,0,0,8));
            melee.add(new CrabOptimizer.Gear(GearCatalog.ITEMS.get(6585),10,10,10,8,0,0,0,0,5));
            for(int id:new int[]{1127,2615,2623,1079,2617,2625})melee.add(new CrabOptimizer.Gear(GearCatalog.ITEMS.get(id),0,0,0,0,50,50,50,50,0));
            var ids=new HashSet<Integer>();melee.forEach(g->ids.add(g.entry.id));
            for(int n=0;n<Integer.parseInt(args[1]);n++){
                long start=System.nanoTime();
                var result=MeleeEconomicSearch.search(melee,ids,List.of(),MAX,TrainingMath.Skill.ATTACK,false,.9,CrabOptimizer.Boost.PIETY,0,false,
                    new TrainingUpkeep.Prices(0,0,0,0,0,1_000_000),0,EconomicSearch.DEFAULT_LIMIT);
                System.out.printf("economics MELEE run=%d wall_ms=%.3f complete=%s visited=%d scored=%d frontier=%d%n",n,
                    (System.nanoTime()-start)/1e6,result.complete,result.visited,result.scored,result.options.size());
                if(!result.complete||result.best(TrainingEconomics.Order.XP).isEmpty())throw new AssertionError("melee fixture incomplete");
            }
            return;
        }
        if(fixture.equals("cache")){CacheBench.run();return;}
        if(fixture.equals("index")){IndexBench.main(args);return;}
        if(fixture.equals("worn")){wornBench();return;}
        if(fixture.equals("melee")){new BudgetOptimizerTest().syntheticCatalogBudgetSearch();return;}
        long init=System.nanoTime();
        var prices=quotes();
        System.out.println("init_ms="+(System.nanoTime()-init)/1e6+" java="+System.getProperty("java.version")+
            " heap="+Runtime.getRuntime().maxMemory()+" fixture="+fixture);
        var lv=MAX;
        long limit=Long.MAX_VALUE;
        Set<Integer> owned=Set.of();
        switch(fixture){
            case "low":lv=new GearCatalog.Levels(20,20,20,20,20,20);limit=4_000_000;break;
            case "none":prices.clear();limit=0;break;
            case "owned":owned=Set.of(12926,27235,27238,27241,22109,19547,31097,1381,4675,12002,11905,22323);limit=0;break;
            case "bank":owned=Set.copyOf(ITEMS.keySet());limit=0;break;
            case "recipe":lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of(CraftingLedger.ACTIVE,1,
                "smithing",99,"crafting",99,"runecraft",99,CraftingLedger.key(31111),4000));
                owned=Set.of(31109,31115,31088,13239);limit=5_000_000;break;
            case "limited":limit=6_000_000;break;
            case "defence":lv=defenceTraining(lv,true);break;
            case "guarded-full":
            case "full":break;
            default:throw new IllegalArgumentException(fixture);
        }
        for(int n=0;n<Integer.parseInt(args[1]);n++)for(boolean r:new boolean[]{true,false}){
            measure(n,r,lv,owned,prices,limit,false,fixture.equals("guarded-full")?new XpSearchGuard():null);
        }
    }
    static List<Plan> measure(int n,boolean r,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long limit){
        return measure(n,r,lv,owned,prices,limit,false);
    }
    static List<Plan> measure(int n,boolean r,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long limit,boolean preview){
        return measure(n,r,lv,owned,prices,limit,preview,null);
    }
    static List<Plan> measure(int n,boolean r,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long limit,boolean preview,XpSearchGuard guard){
        var bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        var pools=ManagementFactory.getMemoryPoolMXBeans();
        var stats=new SearchStats();
        pools.forEach(b->b.resetPeakUsage());
        long gc=gc(),cpu=bean.getCurrentThreadCpuTime(),alloc=bean.getThreadAllocatedBytes(Thread.currentThread().getId()),start=System.nanoTime();
        var plans=frontier(r,lv,owned,prices,limit,false,PrayerBonuses.NONE,.9,0,null,preview,stats,true,guard).at(limit);
        long ns=System.nanoTime()-start,bytes=bean.getThreadAllocatedBytes(Thread.currentThread().getId())-alloc;
        cpu=bean.getCurrentThreadCpuTime()-cpu;
        long peak=pools.stream().filter(b->b.getType()==MemoryType.HEAP).mapToLong(b->b.getPeakUsage().getUsed()).sum();
        System.out.printf("run=%d %s wall_ms=%.3f cpu_ms=%.3f alloc=%d pool_peak_sum=%d gc=%d plans=%d %s%n",
            n,r?"R":"M",ns/1e6,cpu/1e6,bytes,peak,gc()-gc,plans.size(),stats);
        if(n==0)for(var p:plans)System.out.println("witness "+(r?"R":"M")+" "+witness(p));
        return plans;
    }
}
