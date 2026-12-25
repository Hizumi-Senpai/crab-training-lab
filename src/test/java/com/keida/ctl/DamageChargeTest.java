package com.keida.ctl;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.ProgressionSearch.*;
import static com.keida.ctl.ProgressionSearchCalls.*;

public class DamageChargeTest {
    static final GearCatalog.Levels LV=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("prayer",99));
    static final TrainingUpkeep.Prices PRICES=new TrainingUpkeep.Prices(0,0,8000,300,5000,0);
    static CrabOptimizer.Gear g(int id,int a,int s){
        return new CrabOptimizer.Gear(GearCatalog.ITEMS.get(id),a,a,a,s);
    }
    @Test public void independentRollEnumerationMatchesProbability(){
        for(int base=0;base<=60;base++)for(double accuracy:new double[]{0,.01,.15,.5,.9,.99,1}){
            double charged=0;
            for(int mask=0;mask<8;mask++){
                double p=1;boolean damage=false;
                for(int i=0;i<3;i++){
                    boolean hit=(mask&(1<<i))!=0;
                    p*=hit?accuracy:1-accuracy;
                    damage|=hit&&(base>>i)>0;
                }
                if(damage)charged+=p;
            }
            assertEquals(charged,CrabOptimizer.scytheChargeProbability(accuracy,base+base/2+base/4),1e-14);
        }
    }
    @Test public void expectedLedgerAndUpkeepMatchWhileReadyRemainsConservative(){
        for(int id:new int[]{22325,25736,25739}){
            var w=g(id,75,75);
            var r=CrabOptimizerCalls.score(List.of(w),w.entry.styles.get(1),LV,TrainingMath.Skill.STRENGTH,.8);
            var l=TrainingResources.melee(r,.8,false,false,0);
            double attacks=TrainingUpkeep.attacks(r.ticks,.8),expected=attacks*(1-Math.pow(1-r.accuracy,3));
            assertEquals(expected,l.lines().stream().filter(x->x.key.equals("pool:weapon")).findFirst().orElseThrow().rate,1e-9);
            assertEquals(attacks,l.readyLines().get(0).rate,0);
            assertEquals(expected*650,TrainingUpkeep.melee(r,PRICES,.8).weapon,1e-7);
            assertEquals(TrainingUpkeep.melee(r,PRICES,.8).weapon,l.modeledCost(PRICES.weaponPrices()),1e-7);
        }
    }
    @Test public void economicSearchPreservesLowAccuracyLowCostAlternatives(){
        var pool=List.of(g(22325,70,75),g(1127,3,0),g(1079,7,0),g(7462,12,12),g(7461,8,8),g(1718,0,0));
        var ids=new HashSet<Integer>();pool.forEach(x->ids.add(x.entry.id));
        var a=MeleeEconomicSearch.search(pool,ids,List.of(),LV,TrainingMath.Skill.STRENGTH,false,1,CrabOptimizer.Boost.NONE,0,false,PRICES,0,100000,true);
        var b=MeleeEconomicSearch.search(pool,ids,List.of(),LV,TrainingMath.Skill.STRENGTH,false,1,CrabOptimizer.Boost.NONE,0,false,PRICES,0,100000,false);
        assertTrue(a.complete);assertTrue(b.complete);
        assertEquals(b.options.size(),a.options.size());
        for(var y:b.options)assertTrue(a.options.stream().anyMatch(x->x.plan.result.xp+1e-8>=y.plan.result.xp&&x.plan.cost<=y.plan.cost&&x.upkeep<=y.upkeep+1e-7&&x.prayerMinutes+1e-8>=y.prayerMinutes));
        assertTrue(a.options.size()>1);
        assertTrue(a.best(TrainingEconomics.Order.UPKEEP).orElseThrow().upkeep<a.best(TrainingEconomics.Order.XP).orElseThrow().upkeep);
        System.out.printf("damage charge frontier optimized %d / exhaustive %d; points %d%n",a.visited,b.visited,a.options.size());
    }
    @Test public void mixedWeaponGroupsMatchOracleAcrossRandomizedAccessoryPrices(){
        var rng=new Random(719);
        for(int n=0;n<12;n++){
            var pool=List.of(g(22325,70,75),g(4151,80,82),g(22486,45,50),g(1127,2,0),g(1718,0,0));
            var ids=new HashSet<Integer>();pool.forEach(x->ids.add(x.entry.id));
            var quotes=new ArrayList<UpgradePlanner.Quote>();
            for(int id:new int[]{2615,1079,2617,7462,7461,6585})
                quotes.add(new UpgradePlanner.Quote(g(id,rng.nextInt(12),rng.nextInt(10)),100+rng.nextInt(500)));
            var a=MeleeEconomicSearch.search(pool,ids,quotes,LV,TrainingMath.Skill.STRENGTH,false,.9,CrabOptimizer.Boost.PIETY,800,false,PRICES,0,100000,true,true,false);
            var b=MeleeEconomicSearch.search(pool,ids,quotes,LV,TrainingMath.Skill.STRENGTH,false,.9,CrabOptimizer.Boost.PIETY,800,false,PRICES,0,100000,false,true,false);
            assertTrue(a.complete);assertTrue(b.complete);
            for(var y:b.options)assertTrue(a.options.stream().anyMatch(x->x.plan.result.xp+1e-8>=y.plan.result.xp&&x.plan.cost<=y.plan.cost&&x.upkeep<=y.upkeep+1e-7&&x.prayerMinutes+1e-8>=y.prayerMinutes));
        }
    }
    @Test public void progressionRetainsOffensiveAlternativesAndChargeFreeSmash(){
        var lv=new GearCatalog.Levels(99,90,99,99,99,99);
        var pool=List.of(g(22325,75,75),g(1127,3,0),g(1079,7,0),g(7462,12,12),g(7461,8,8));
        var ids=new HashSet<Integer>();pool.forEach(x->ids.add(x.entry.id));
        var a=ProgressionCatalog.melee(lv,TrainingMath.Skill.STRENGTH,91,pool,ids,Map.of(),Set.of(),0,10000,false,1,CrabOptimizer.Boost.NONE,false,0,0,ProgressionCandidates.PrayerScenario.NONE,true);
        var b=ProgressionCatalog.melee(lv,TrainingMath.Skill.STRENGTH,91,pool,ids,Map.of(),Set.of(),0,10000,false,1,CrabOptimizer.Boost.NONE,false,0,0,ProgressionCandidates.PrayerScenario.NONE,false);
        assertTrue(a.complete);assertTrue(b.complete);assertEquals(b.kits.size(),a.kits.size());
        var x=search(TrainingMath.xpForLevel(91)-100,91,a.kits,ids,100000,Map.of(),Map.of(),Map.of(565,300L,22446,5000L),false,100000);
        var y=search(TrainingMath.xpForLevel(91)-100,91,b.kits,ids,100000,Map.of(),Map.of(),Map.of(565,300L,22446,5000L),false,100000,false);
        assertEquals(Status.COMPLETE,x.status);assertEquals(y.fastest().orElseThrow().hours,x.fastest().orElseThrow().hours,1e-9);
        int id=34715;
        var q=ProgressionAcquisition.melee(new UpgradePlanner.Quote(g(id,100,100),100,false,0),Set.of(34717));
        var kit=new Kit("smash then thrust",Set.of(id),l->l==1?new Rate(830,0,Map.of()):
            new Rate(910,0,Map.of(34669,1.0/30,561,2.0,560,2.0),new ChargeUse(id,1,PrepaidCharges.materials(id),0)));
        var r=search(0,3,List.of(kit),Set.of(34717),0,Map.of(id,q),q.minimumStock,Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(29.9,r.loaded.get(id),1e-8);assertEquals(0,r.stock.get(34669),1e-8);
    }
    @Test public void obligatorWholeBatchRefillAndNoFractionalShard(){
        int id=34715;
        var kit=new Kit("thrust",Set.of(id),l->new Rate(830,0,Map.of(34669,310.0/30,561,620.0,560,620.0),new ChargeUse(id,310,PrepaidCharges.materials(id),0)));
        var insufficient=Map.of(34669,1.5,561,120.0,560,120.0);
        assertEquals(Status.NO_FEASIBLE_ROUTE,search(0,2,List.of(kit),Set.of(id),0,Map.of(),insufficient,Map.of(),false,1000).status);
        var stock=Map.of(34669,2.0,561,120.0,560,120.0);
        var r=search(0,2,List.of(kit),Set.of(id),0,Map.of(),stock,Map.of(),false,1000).fastest().orElseThrow();
        assertEquals(29,r.loaded.get(id),1e-8);assertEquals(0,r.stock.get(34669),1e-8);
    }
}
