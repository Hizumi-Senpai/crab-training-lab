package com.keida.ctl;
import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;

public class MaxCapeMechanicsTest {
    static GearCatalog.Levels maxed(Map<String,Integer> overrides){
        var ex=new HashMap<String,Integer>();
        for(String skill:List.of("prayer","agility","slayer","mining","woodcutting","fishing","hunter","thieving","runecraft","herblore","crafting","fletching","construction","smithing","cooking","firemaking","farming","sailing"))ex.put(skill,99);
        ex.putAll(overrides);return new GearCatalog.Levels(99,99,99,99,99,99,ex);
    }
    @Test public void allMaxCapeVariantsRequireSailingAndOtherSkills(){
        for(int id:new int[]{13342,13329,13331,13333,13335,13337,20760,21285,21776,21780,21784,21898,24855,27363,28902,34625}){
            var e=GearCatalog.ITEMS.get(id);var i=ITEMS.get(id);
            assertNotNull("melee "+id,e);assertNotNull("style "+id,i);
            assertTrue(maxed(Map.of()).permits(e));assertFalse(maxed(Map.of("sailing",98)).permits(e));
            for(boolean range:new boolean[]{true,false})if(i.matches(range)){
                assertTrue(i.eligible(maxed(Map.of()),range));assertFalse(i.eligible(maxed(Map.of("sailing",98)),range));
                assertFalse(i.eligible(maxed(Map.of("farming",98)),range));
            }
            assertTrue(i.ownedOnly());
        }
        assertTrue(ITEMS.get(28955).eligible(maxed(Map.of("sailing",1)),true));
    }
    @Test public void inventoryAndWornIdentityRepresentOneCape(){
        var snap=EquipmentSnapshot.empty().bank(Set.of(13280)).containers(Set.of(13342),Set.of());
        assertEquals(Set.of(13342),snap.owned());
        assertTrue(PrayerSupply.inventoryBoost(Set.of(13280)));
        assertTrue(PrayerSupply.equippedBoost(13342));
        assertFalse(PrayerSupply.equippedBoost(28902));
        assertFalse(PrayerSupply.inventoryBoost(Set.of(21285)));
    }
    @Test public void recoveryAffectsOnlyExpectedConsumptionNotXpOrReadyShots(){
        var lv=maxed(Map.of());var upgraded=skillCapeRecoveryScenario(lv,true);
        var prices=Map.of(882,100L);
        for(int id:new int[]{9756,9757,13342}){
            var kit=Map.of(GearSlot.WEAPON,ITEMS.get(861),GearSlot.AMMO,ITEMS.get(882),GearSlot.CAPE,ITEMS.get(id));
            var a=score(kit,true,lv,false,PrayerBonuses.NONE,1,null,0,prices);
            var b=score(kit,true,upgraded,false,PrayerBonuses.NONE,1,null,0,prices);
            assertNotNull(a);assertNotNull(b);assertEquals(a.xp,b.xp,0);
            assertEquals(a.upkeep*5/7,b.upkeep,1e-8);
            assertEquals(TrainingResources.style(a,true,lv,false,1,prices).readyLines().get(0).rate,
                TrainingResources.style(b,true,upgraded,false,1,prices).readyLines().get(0).rate,0);
        }
        assertEquals(.28,recovery(ITEMS.get(13337),upgraded),0);
        assertEquals(.20,recovery(ITEMS.get(21898),lv),0);
        assertEquals(1,recovery(ITEMS.get(28902),upgraded),0);
    }
    @Test public void economicSearchDoesNotMergeUpgradedSkillcapeWithAccumulator(){
        var owned=Set.of(861,9757,13342,10499,13202);
        var q=Map.of(882,100L,2434,1000L);
        for(boolean enabled:new boolean[]{true,false}){
            var lv=skillCapeRecoveryScenario(maxed(Map.of()),enabled);
            var a=EconomicSearch.search(true,lv,owned,q,0,false,PrayerBonuses.NONE,1,882,null,false,99,12,100000,true,true,false);
            var b=EconomicSearch.search(true,lv,owned,q,0,false,PrayerBonuses.NONE,1,882,null,false,99,12,100000,false,true,false);
            assertTrue(a.complete);assertTrue(b.complete);
            for(var y:b.options)assertTrue(a.options.stream().anyMatch(x->x.plan.xp+1e-8>=y.plan.xp&&x.plan.cost<=y.plan.cost&&x.upkeep<=y.upkeep+1e-8&&x.prayerMinutes+1e-8>=y.prayerMinutes));
        }
    }
}
