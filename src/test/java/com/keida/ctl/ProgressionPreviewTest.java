package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;

public class ProgressionPreviewTest {
    @Test public void frozenPreviewSeparatesOwnedSuppliesAndGearAndRendersRoute(){
        var lv=new GearCatalog.Levels(99,99,99,50,99,99,Map.of("prayer",99));
        var snap=EquipmentSnapshot.empty().containers(Set.of(861,882),Set.of(2434))
            .withCarriedSupplies(Map.of(882,100000L,2434,100L,861,1L),true).withPrayerDoses(400);
        var prices=Map.of(882,10L,2434,10000L,861,100L);
        int xp=TrainingMath.xpForLevel(50);
        var r=ProgressionPreviewCalls.style(xp,51,lv,true,snap,prices,prices,0,false,true,false,PrayerBonuses.NONE,1,882,null,99,false,1000,1000);
        assertTrue(r.catalog.complete);assertEquals(ProgressionSearch.Status.COMPLETE,r.route.status);
        var best=r.route.fastest().orElseThrow();
        assertEquals(Set.of(861),best.owned);
        assertEquals(0,best.cash,0);
        assertTrue(best.stock.get(882)<100000);
        assertTrue(ProgressionDialog.describe(r).contains("Magic shortbow"));
        assertTrue(ProgressionDialog.describe(r).contains("Level 50"));
    }
    @Test public void previewUsesOnlyDirectQuotesAndRespectsBudget(){
        var lv=new GearCatalog.Levels(99,99,99,50,99,99,Map.of());
        var snap=EquipmentSnapshot.empty().containers(Set.of(839),Set.of());
        int xp=TrainingMath.xpForLevel(50);
        var raw=Map.of(861,100L,882,1L);
        var result=ProgressionPreviewCalls.style(xp,51,lv,true,snap,raw,raw,100000,true,false,false,PrayerBonuses.NONE,1,882,null,99,false,1000,10000);
        assertTrue(result.catalog.complete);
        assertTrue(result.route.fastest().orElseThrow().steps.get(0).bought.contains(861));
        var noBuy=ProgressionPreviewCalls.style(xp,51,lv,true,snap,raw,raw,100000,false,false,false,PrayerBonuses.NONE,1,882,null,99,false,1000,10000);
        assertTrue(noBuy.route.fastest().orElseThrow().steps.get(0).bought.isEmpty());
    }
    @Test public void prayerIsChargedPerKitAsPhysicalReplacementSupply(){
        var lv=new GearCatalog.Levels(99,99,99,50,99,99,Map.of("prayer",99));
        var snap=EquipmentSnapshot.empty().containers(Set.of(861),Set.of());
        var prices=Map.of(882,1L,2434,10000L);
        var prayers=OtherStyleOptimizer.prayers(true,99,99,false,false,false,false,true);
        var result=ProgressionPreviewCalls.style(TrainingMath.xpForLevel(50),51,lv,true,snap,prices,prices,1000000,false,false,false,prayers,1,882,null,99,false,1000,10000);
        assertTrue(result.route.fastest().isPresent());
        var rate=result.catalog.kits.get(0).rateAt.apply(50);
        assertEquals(PrayerSupply.dosesPerHour(99,PrayerSupply.styleDrain(true,prayers),0,false)/4,rate.physical.get(2434),1e-9);
    }
    @Test public void candidateLimitIsExplicitAndHasNoRoute(){
        var lv=new GearCatalog.Levels(99,99,99,50,99,99,Map.of());
        var snap=EquipmentSnapshot.empty().containers(Set.of(861),Set.of());
        var result=ProgressionPreviewCalls.style(TrainingMath.xpForLevel(50),51,lv,true,snap,Map.of(),Map.of(882,1L),100000,false,false,false,PrayerBonuses.NONE,1,882,null,99,false,1,100);
        assertFalse(result.catalog.complete);assertNull(result.route);
        assertTrue(ProgressionDialog.describe(result).contains("Candidate limit reached"));
    }
}
