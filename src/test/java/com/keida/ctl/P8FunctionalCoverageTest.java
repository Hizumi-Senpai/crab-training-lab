package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

public class P8FunctionalCoverageTest {
    @Test public void ordinaryCrossbowsDoNotFireGemTippedBolts(){
        for(int id:new int[]{767,837}){
            assertTrue(compatibleAmmo(ITEMS.get(877),ITEMS.get(id)));
            assertFalse(compatibleAmmo(ITEMS.get(881),ITEMS.get(id)));
            assertFalse(compatibleAmmo(ITEMS.get(9236),ITEMS.get(id)));
        }
        assertTrue(compatibleAmmo(ITEMS.get(881),ITEMS.get(9174)));
    }
    @Test public void echoRewardOrnamentsPreserveCombatAndUpkeep(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("prayer",99));
        for(int[] pair:new int[][]{{27610,30434},{27612,30436}}){
            var a=ITEMS.get(pair[0]);var b=ITEMS.get(pair[1]);
            assertNotNull(a);assertNotNull(b);assertTrue(b.ownedOnly());
            var price=Map.of(892,10L,27616,20L);
            var first=score(Map.of(GearSlot.WEAPON,a,GearSlot.AMMO,ITEMS.get(892)),true,lv,false,PrayerBonuses.NONE,1,null,0,price);
            var second=score(Map.of(GearSlot.WEAPON,b,GearSlot.AMMO,ITEMS.get(892)),true,lv,false,PrayerBonuses.NONE,1,null,0,price);
            assertNotNull(first);assertNotNull(second);assertEquals(first.xp,second.xp,1e-9);assertEquals(first.upkeep,second.upkeep,1e-9);
        }
        for(int id:new int[]{30437,30439,30441,30445,30447,30449,30568,30570,30571,30572,30573}){
            assertNotNull(ITEMS.get(id));assertTrue(ITEMS.get(id).ownedOnly());
        }
        for(int id:new int[]{26723,26753,27110,30574,28949,28953}){
            assertFalse(ITEMS.containsKey(id));assertFalse(GearCatalog.ITEMS.containsKey(id));
        }
    }
    @Test public void actualOffStyleWornPenaltyIsNotAnOptimizerCandidate(){
        var lv=XpBenchmark.MAX;
        var empty=EquipmentSnapshot.empty().containers(Set.of(1381),Set.of());
        var bronze=EquipmentSnapshot.empty().containers(Set.of(1381,1117),Set.of(),
            Map.of(GearCatalog.Slot.WEAPON,1381,GearCatalog.Slot.BODY,1117),0,true);
        var a=WornEvaluator.evaluate(empty,false,lv,false,PrayerBonuses.NONE,1,0,Spell.FIRE_SURGE,Map.of());
        var b=WornEvaluator.evaluate(bronze,false,lv,false,PrayerBonuses.NONE,1,0,Spell.FIRE_SURGE,Map.of());
        assertNotNull(a.plan);assertNotNull(b.plan);
        assertEquals(WornEvaluator.Status.PARTIAL,b.status);
        assertEquals(1117,b.plan.kit.get(GearSlot.BODY).gear.getId());
        assertTrue(b.plan.xp<a.plan.xp);
        assertTrue(StyleIndex.of(false).slot(GearSlot.BODY).stream().noneMatch(i->i.gear.getId()==1117));
    }
    @Test public void spellbookLegalityAndSourceGates(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("ancient",1,"kingdom",1,"prayer",99));
        for(int id:new int[]{9013,21276}){
            var w=ITEMS.get(id);
            assertTrue(Spell.GHOSTLY_GRASP.allowed(w,lv,Map.of(GearSlot.WEAPON,w)));
            assertFalse(Spell.FIRE_SURGE.allowed(w,lv,Map.of(GearSlot.WEAPON,w)));
            assertFalse(Spell.ICE_BARRAGE.allowed(w,lv,Map.of(GearSlot.WEAPON,w)));
        }
        var spear=ITEMS.get(28988);
        for(var spell:List.of(Spell.FIRE_SURGE,Spell.ICE_BARRAGE,Spell.GHOSTLY_GRASP))
            assertTrue(spell.allowed(spear,lv,Map.of(GearSlot.WEAPON,spear)));
        assertFalse(XpBenchmark.MAX.permits(GearCatalog.ITEMS.get(4081)));
        assertTrue(lv.permits(GearCatalog.ITEMS.get(13242)));
    }
    @Test public void newlyReviewedGearRetainsDistinctRequirementsAndNormalAttackStates(){
        for(int id:new int[]{9102,9104}){
            var i=ITEMS.get(id);
            assertNotNull(i);assertTrue(i.ownedOnly());
            assertFalse(i.eligible(new GearCatalog.Levels(99,99,39,99,65,99,Map.of()),false));
            assertFalse(i.eligible(new GearCatalog.Levels(99,99,40,99,64,99,Map.of()),false));
            assertTrue(i.eligible(new GearCatalog.Levels(99,99,40,99,65,99,Map.of()),false));
        }
        var helmet=GearCatalog.ITEMS.get(30321);
        assertFalse(new GearCatalog.Levels(99,49,50,99,99,99,Map.of()).permits(helmet));
        assertFalse(new GearCatalog.Levels(99,50,49,99,99,99,Map.of()).permits(helmet));
        assertTrue(new GearCatalog.Levels(99,50,50,99,99,99,Map.of()).permits(helmet));
        assertFalse(new GearCatalog.Levels(59,85,99,99,99,99,Map.of()).permits(GearCatalog.ITEMS.get(33631)));
        assertFalse(new GearCatalog.Levels(60,84,99,99,99,99,Map.of()).permits(GearCatalog.ITEMS.get(33631)));
        assertTrue(new GearCatalog.Levels(60,85,99,99,99,99,Map.of()).permits(GearCatalog.ITEMS.get(33631)));
        assertTrue(GearCatalog.ITEMS.get(33631).twoHanded);
        assertFalse(new GearCatalog.Levels(49,99,99,99,99,99,Map.of()).permits(GearCatalog.ITEMS.get(24697)));
        assertTrue(new GearCatalog.Levels(50,99,99,99,99,99,Map.of()).permits(GearCatalog.ITEMS.get(24697)));
        assertNotNull(GearCatalog.ITEMS.get(30305));
        assertFalse(new GearCatalog.Levels(74,99,99,99,99,99,Map.of()).permits(GearCatalog.ITEMS.get(30305)));
        for(int id:new int[]{25110,25112,30363,30371,30380,30384,33243,33245,33247,33249,33251,33253,33255,33257,22331,22333,22335,33063,30574}){
            assertFalse("temporary or unusable "+id,ITEMS.containsKey(id));
            assertFalse("temporary or unusable "+id,GearCatalog.ITEMS.containsKey(id));
        }
        for(int id=11748;id<=11758;id++){
            assertFalse(ITEMS.containsKey(id));assertFalse(GearCatalog.ITEMS.containsKey(id));
        }
    }
}
