package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;

public class AfkGearSearchTest {
    private static final GearCatalog.Levels MAX=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("prayer",99));
    private static AfkTraining.Inputs inputs(Map<String,Long> counts){
        return new AfkTraining.Inputs(10,99,10,true,counts);
    }
    @Test public void slowerStanceMayMeetWindowWhenRapidCannot(){
        var r=AfkGearSearchCalls.style(Set.of(861,882),MAX,true,false,PrayerBonuses.NONE,Map.of(),882,null,
            inputs(Map.of("item:882",130L)),5,1000);
        assertTrue(r.complete);assertNotNull(r.fastest);
        assertTrue(r.fastest.profile.label.contains("ACCURATE"));
        assertTrue(r.fastest.minutes>=5);assertTrue(r.longest.minutes>=5);
        System.out.println("Ranged AFK visited="+r.visited+" profiles="+r.scored);
    }
    @Test public void loadedChargesDoNotTransferBetweenStaves(){
        var owned=Set.of(11905,12899);
        var r=AfkGearSearchCalls.style(owned,MAX,false,false,PrayerBonuses.NONE,Map.of(),0,null,
            inputs(Map.of("pool:weapon:11905",300L)),5,1000);
        assertTrue(r.complete);assertNotNull(r.fastest);assertTrue(r.fastest.profile.label.contains("[11905]"));
        assertTrue(r.unknown>0);
        var none=AfkGearSearchCalls.style(owned,MAX,false,false,PrayerBonuses.NONE,Map.of(),0,null,inputs(Map.of()),5,1000);
        assertNull(none.fastest);assertNull(none.longest);
    }
    @Test public void meleeSearchCanFindBestOwnedKitAndDoesNotIncludeUnowned(){
        var whip=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4151),0,82,0,82);
        var scim=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4587),8,67,0,66);
        var r=AfkGearSearchCalls.melee(List.of(whip,scim),Set.of(4587),MAX,TrainingMath.Skill.ATTACK,false,
            CrabOptimizer.Boost.NONE,false,0,inputs(Map.of()),10,1000);
        assertTrue(r.complete);assertNotNull(r.fastest);
        assertTrue(r.fastest.profile.label.contains("[4587]"));
        var both=AfkGearSearchCalls.melee(List.of(whip,scim),Set.of(4587,4151),MAX,TrainingMath.Skill.ATTACK,false,
            CrabOptimizer.Boost.NONE,false,0,inputs(Map.of()),10,1000);
        assertTrue(both.fastest.profile.label.contains("[4151]"));
        assertTrue(both.fastest.profile.xp>r.fastest.profile.xp);
    }
    @Test public void exhaustionNeverReturnsPartialWinner(){
        var r=AfkGearSearchCalls.style(Set.of(861,882),MAX,true,false,PrayerBonuses.NONE,Map.of(),882,null,
            inputs(Map.of("item:882",1000L)),5,1);
        assertFalse(r.complete);assertNull(r.fastest);assertNull(r.longest);
        assertTrue(AfkGearDialog.describe(r).contains("No optimal setup claimed"));
    }
    @Test public void readySyntaxSeparatesDartTypeAndRejectsDuplicates(){
        assertEquals(Map.of("pool:darts:12926:11230",100L,"item:882",50L),
            AfkGearDialog.parse("pool:darts:12926:11230=100\nitem:882=50"));
        assertThrows(IllegalArgumentException.class,()->AfkGearDialog.parse("pool:darts:12926=100"));
        assertThrows(IllegalArgumentException.class,()->AfkGearDialog.parse("item:882=1\nitem:882=2"));
    }
    @Test public void budgetCanBuyBetterBowButNeverExceedCapitalOrCreditChargedState(){
        var owned=Set.of(839,882);
        var ready=inputs(Map.of("item:882",1000L));
        var raw=Map.of(861,100L,12926,1L);
        var cheap=AfkGearSearch.style(owned,MAX,true,false,PrayerBonuses.NONE,Map.of(),882,null,ready,5,10000,raw,99,true);
        var rich=AfkGearSearch.style(owned,MAX,true,false,PrayerBonuses.NONE,Map.of(),882,null,ready,5,10000,raw,100,true);
        assertTrue(cheap.complete);assertTrue(rich.complete);
        assertTrue(cheap.fastest.profile.label.contains("[839]"));
        assertTrue(rich.fastest.profile.label.contains("[861] (buy)"));
        assertTrue(rich.fastest.profile.label.contains("100 GP equipment"));
        assertTrue(rich.fastest.profile.xp>cheap.fastest.profile.xp);
    }
    @Test public void meleeBudgetAccountsForSumOfEquipmentNotEachItemIndependently(){
        var scim=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4587),8,67,0,66);
        var whip=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4151),0,82,0,82);
        var neck=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(6585),10,10,10,8);
        var q=List.of(new UpgradePlanner.Quote(whip,100),new UpgradePlanner.Quote(neck,100));
        var r=AfkGearSearch.melee(List.of(scim),Set.of(4587),MAX,TrainingMath.Skill.ATTACK,false,CrabOptimizer.Boost.NONE,false,0,inputs(Map.of()),10,1000,q,100,true);
        assertTrue(r.complete);assertFalse(r.fastest.profile.label.contains("[4151] (buy)")&&r.fastest.profile.label.contains("[6585] (buy)"));
        var both=AfkGearSearch.melee(List.of(scim),Set.of(4587),MAX,TrainingMath.Skill.ATTACK,false,CrabOptimizer.Boost.NONE,false,0,inputs(Map.of()),10,1000,q,200,true);
        assertTrue(both.fastest.profile.label.contains("[4151] (buy)"));assertTrue(both.fastest.profile.label.contains("[6585] (buy)"));
        assertTrue(both.fastest.profile.xp>r.fastest.profile.xp);
    }
    @Test public void observedSuppliesAreSeparateAndNotAutomaticallyReady(){
        var snap=EquipmentSnapshot.empty().withCarriedSupplies(Map.of(882,100L),true)
            .withObservations(SupplyObservations.EMPTY.live(Map.of(560,200L),true,Map.of(882,300L),true));
        var hint=AfkGearDialog.observed(snap);
        assertTrue(hint.contains("Carried item:882=100"));assertTrue(hint.contains("Quiver item:882=300"));
        assertTrue(hint.contains("Pouch item:560=200"));assertFalse(hint.contains("item:882=400"));
        assertTrue(AfkGearDialog.parse("").isEmpty());
    }
    @Test public void cosmeticVariantsDoNotMultiplyAfkSearch(){
        var base=Set.of(861,882,2497,2503,1167);
        var expanded=new HashSet<>(base);
        // Identical reviewed ordinary black/green dhide or rune ornament
        // variants can be folded only when the full stat key matches.
        for(var i:ITEMS.values())if(base.stream().map(ITEMS::get).filter(Objects::nonNull)
            .anyMatch(b->ReferenceCompression.styleKey(b)!=null&&ReferenceCompression.styleKey(b).equals(ReferenceCompression.styleKey(i))))
            expanded.add(i.gear.getId());
        assertTrue(expanded.size()>base.size());
        var a=AfkGearSearchCalls.style(base,MAX,true,false,PrayerBonuses.NONE,Map.of(),882,null,inputs(Map.of("item:882",1000L)),5,10000);
        var b=AfkGearSearchCalls.style(expanded,MAX,true,false,PrayerBonuses.NONE,Map.of(),882,null,inputs(Map.of("item:882",1000L)),5,10000);
        assertTrue(a.complete);assertTrue(b.complete);assertEquals(a.visited,b.visited);
        assertEquals(a.fastest.profile.xp,b.fastest.profile.xp,0);assertEquals(a.longest.minutes,b.longest.minutes,0);
    }
}
