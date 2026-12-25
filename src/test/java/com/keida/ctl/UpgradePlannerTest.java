package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.GearCatalog.*;
import static com.keida.ctl.TrainingMath.Skill.*;

public class UpgradePlannerTest {
    static final Levels MAX=new Levels(99,99,99,99,99,99);
    static final CrabOptimizer.Boost NONE=CrabOptimizer.Boost.NONE;
    static CrabOptimizer.Gear g(int id,int atk,int str) {
        return new CrabOptimizer.Gear(Objects.requireNonNull(ITEMS.get(id)),atk,atk,atk,str);
    }
    static final CrabOptimizer.Gear SCIM=g(4587,67,66), WHIP=g(4151,82,82), AXE=g(28810,105,107),
        TORTURE=g(19553,15,10), RANCOUR=g(29801,25,12), CAPE=g(6570,1,4);
    static CrabOptimizer.Result best(List<CrabOptimizer.Gear> owned) {
        return CrabOptimizerCalls.best(owned,MAX,STRENGTH,false,1).orElseThrow();
    }
    @Test public void wornDoesNotInventMissingOrIllegalEquipment() {
        var pool=List.of(SCIM,WHIP,AXE,TORTURE,CAPE);
        var worn=UpgradePlanner.worn(pool,Set.of(4587,19553),MAX,STRENGTH,false,1,NONE).orElseThrow();
        assertEquals(2,worn.gear.size());
        assertTrue(best(pool).xp>worn.xp);
        assertFalse(UpgradePlanner.worn(pool,Set.of(4587,12345678),MAX,STRENGTH,false,1,NONE).isPresent());
        assertFalse(UpgradePlanner.worn(pool,Set.of(4151),MAX,STRENGTH,false,1,NONE).isPresent());
        assertTrue(UpgradePlanner.worn(pool,Set.of(4151),MAX,STRENGTH,true,1,NONE).isPresent());
        assertFalse(UpgradePlanner.worn(pool,Set.of(4587,28810),MAX,STRENGTH,false,1,NONE).isPresent());
    }
    @Test public void purchaseBudgetOwnershipAndZeroQuote() {
        var owned=List.of(SCIM,TORTURE,CAPE);
        var baseline=best(owned);
        var q=List.of(new UpgradePlanner.Quote(AXE,2_000_000),new UpgradePlanner.Quote(RANCOUR,80_000_000),
            new UpgradePlanner.Quote(CAPE,100),new UpgradePlanner.Quote(g(13263,102,85),0));
        var options=UpgradePlanner.purchases(owned,Set.of(4587,19553,6570),q,MAX,STRENGTH,false,1,NONE,20_000_000,baseline);
        assertEquals(1,options.size());
        var o=options.get(0);assertEquals(28810,o.quote.gear.entry.id);assertTrue(o.gain>0);
        assertEquals(o.gain/2,o.xpPerMillion(),1e-9);
        assertTrue(o.hoursSaved(5_000_000,baseline.xp)>0);
        assertTrue(o.gpPerHourSaved(5_000_000,baseline.xp)>0);
        assertTrue(UpgradePlanner.purchases(owned,Set.of(4587,19553,6570),q,MAX,STRENGTH,false,1,NONE,0,baseline).isEmpty());
    }
    @Test public void comparesToFreeOwnedOptimumAndFiltersLockedLevels() {
        var owned=List.of(SCIM,AXE,TORTURE,CAPE);
        var baseline=best(owned);
        assertTrue(UpgradePlanner.purchases(owned,Set.of(4587,28810,19553,6570),
            List.of(new UpgradePlanner.Quote(AXE,1),new UpgradePlanner.Quote(g(13265,2,2),1)),
            MAX,STRENGTH,false,1,NONE,1_000_000,baseline).isEmpty());
        var low=new Levels(70,80,80,80,80,80);
        var lowBase=CrabOptimizerCalls.best(owned,low,STRENGTH,false,1).orElseThrow();
        assertTrue(UpgradePlanner.purchases(owned,Set.of(4587,28810,19553,6570),
            List.of(new UpgradePlanner.Quote(g(24417,100,100),1),new UpgradePlanner.Quote(RANCOUR,1)),
            low,STRENGTH,false,1,NONE,1_000_000,lowBase).isEmpty());
    }
    @Test public void efficiencyRankingAndReoptimization() {
        var owned=List.of(SCIM,TORTURE,CAPE);
        var base=best(owned);
        var cheap=g(28307,0,12);
        var costly=g(24417,150,150);
        var opts=UpgradePlanner.purchases(owned,Set.of(4587,19553,6570),List.of(
            new UpgradePlanner.Quote(costly,100_000_000),new UpgradePlanner.Quote(cheap,100_000)),
            MAX,STRENGTH,false,1,NONE,100_000_000,base);
        assertEquals(2,opts.size());assertEquals(28307,opts.get(0).quote.gear.entry.id);
        assertTrue(opts.get(1).result.xp>opts.get(0).result.xp);
        for(var o:opts)assertTrue(o.result.gear.stream().anyMatch(g->g.entry.id==o.quote.gear.entry.id));
        assertTrue(Double.isNaN(opts.get(0).gpPerHourSaved(0,base.xp)));
    }
    @Test public void ownedAliasIsNotRecommendedAsPurchase() {
        var owned=List.of(SCIM,g(28031,67,66));
        var baseline=best(owned);
        // Deliberately exaggerated stats to prove ownership equivalence, not simply no gain.
        var quote=new UpgradePlanner.Quote(g(28031,200,200),100);
        assertTrue(UpgradePlanner.purchases(List.of(SCIM),Set.of(4587),List.of(quote),MAX,STRENGTH,false,1,NONE,1000,baseline).isEmpty());
    }
}
