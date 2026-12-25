package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;

public class CollectionAndManualMagicTest {
    static GearCatalog.Levels lv(int rank,int magic){
        return new GearCatalog.Levels(99,99,99,99,magic,99,Map.of("collection_rank",rank,"ancient",1,"kingdom",1));
    }
    @Test public void rankTracksChangingTotalAndDoesNotInferUnknown(){
        int[] counts={100,300,500,700,900,1000,1100,1200,1550};
        for(int i=0;i<counts.length;i++){
            assertEquals(i,CollectionRank.rank(counts[i]-1,1730));
            assertEquals(i+1,CollectionRank.rank(counts[i],1730));
        }
        assertEquals(8,CollectionRank.rank(1550,1800));
        assertEquals(9,CollectionRank.rank(1600,1800));
        assertEquals(0,CollectionRank.rank(1000,0));
        assertEquals(0,CollectionRank.rank(2000,1730));
        assertEquals(0,CollectionRank.rank(-1,1730));
    }
    @Test public void allNineStavesRequireCurrentRankEvenInFutureBudget(){
        for(int i=1;i<=9;i++){
            int id=30595+2*i;var e=GearCatalog.ITEMS.get(id);
            assertNotNull(e);assertEquals(4,e.ticks);assertEquals(3,e.styles.size());
            assertFalse(lv(i-1,99).permits(e));assertTrue(lv(i,99).permits(e));
            var g=new CrabOptimizer.Gear(e,0,0,0,0);
            var locked=BudgetOptimizer.eligibleChoices(List.of(g),Set.of(id),List.of(),lv(i-1,99),Long.MAX_VALUE,true);
            var allowed=BudgetOptimizer.eligibleChoices(List.of(g),Set.of(id),List.of(),lv(i,99),0,false);
            assertTrue(locked.getOrDefault(GearCatalog.Slot.WEAPON,List.of()).stream().noneMatch(c->c.gear.entry.id==id));
            assertTrue(allowed.get(GearCatalog.Slot.WEAPON).stream().anyMatch(c->c.gear.entry.id==id));
            assertTrue(GearExplanation.requirements(e).contains("collection rank"));
        }
    }
    @Test public void manualUnchargedArithmeticMatchesIndependentCalculator() throws Exception{
        try(var reader=new BufferedReader(new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("wiki-manual-magic-vectors.tsv")),StandardCharsets.UTF_8))){
            int count=0;
            for(String line;(line=reader.readLine())!=null;){
                if(line.startsWith("#"))continue;
                var v=line.split("\\t");int id=Integer.parseInt(v[0]);
                var w=ManualMagicPreview.WEAPONS.get(id);
                var spell=Arrays.stream(Spell.values()).filter(sp->!sp.manualSupply()&&sp.stats.getName().equals(v[1])).findFirst().orElseThrow();
                var kit=Map.of(GearSlot.WEAPON,w);
                var p=scoreManual(kit,lv(0,99),false,PrayerBonuses.NONE,1,spell,Map.of());
                assertNotNull(p);assertTrue(spell.manualCast(w));
                double[] actual={p.result.getAccuracy(),p.result.getMaxHit(),p.result.getExpectedHit(),p.result.getAttackSpeed(),p.result.getDps()};
                for(int i=0;i<actual.length;i++)assertEquals("ID "+id+" "+spell+" metric "+i,Double.parseDouble(v[i+2]),actual[i],1e-9);
                var ledger=TrainingResources.style(p,false,lv(0,99),false,1,Map.of());
                assertTrue(ledger.lines().stream().noneMatch(l->l.key.equals("pool:weapon")||l.itemId==12934));
                assertEquals(1200*(spell.baseXp+1.75*p.result.getExpectedHit()),p.xp,1e-7);
                assertNull(score(kit,false,lv(0,99),false,PrayerBonuses.NONE,1,null,0,Map.of()));
                assertNull(score(kit,false,lv(0,99),false,PrayerBonuses.NONE,1,spell,0,Map.of()));
                assertFalse(ITEMS.containsKey(id));assertFalse(StyleIndex.MAGIC.ordered.contains(w));
                count++;
            }
            assertEquals(30,count);
        }
    }
    @Test public void manualPreviewRequiresExactOwnershipAndDoesNotInventAccessories(){
        var snap=EquipmentSnapshot.empty().containers(Set.of(1381,4716),Set.of(11908,12900),Map.of(GearCatalog.Slot.WEAPON,1381,GearCatalog.Slot.HEAD,4716),0,false);
        var r=ManualMagicPreview.compare(snap,lv(0,77),false,PrayerBonuses.NONE,1,Spell.FIRE_STRIKE,Map.of());
        assertEquals(1,r.plans.size());assertEquals(11908,r.plans.get(0).kit.get(GearSlot.WEAPON).gear.getId());
        assertFalse(r.plans.get(0).kit.containsKey(GearSlot.HEAD));assertTrue(r.omitted.contains(4716));
        assertTrue(ManualMagicPreview.describe(r).contains("Manual casting only"));
        assertTrue(ManualMagicPreview.compare(snap,lv(0,74),false,PrayerBonuses.NONE,1,Spell.FIRE_STRIKE,Map.of()).plans.isEmpty());
        assertTrue(ManualMagicPreview.compare(snap,lv(0,99),false,PrayerBonuses.NONE,1,Spell.IBAN_BLAST,Map.of()).plans.isEmpty());
        var charged=EquipmentSnapshot.empty().containers(Set.of(11905),Set.of());
        assertTrue(ManualMagicPreview.compare(charged,lv(0,99),false,PrayerBonuses.NONE,1,Spell.FIRE_STRIKE,Map.of()).plans.isEmpty());
        assertTrue(ManualMagicPreview.compare(snap,OtherStyleOptimizer.defenceTraining(lv(0,99),true),false,PrayerBonuses.NONE,1,Spell.FIRE_STRIKE,Map.of()).plans.isEmpty());
    }
    @Test public void newPoweredStaffPreviewHonoursLevelsAndTwoHandedSlots(){
        var snap=EquipmentSnapshot.empty().containers(Set.of(27277,28583,31115,20714),Set.of(),Map.of(GearCatalog.Slot.SHIELD,20714),0,false);
        var low=ManualMagicPreview.compare(snap,lv(0,62),false,PrayerBonuses.NONE,1,Spell.FIRE_STRIKE,Map.of());
        assertEquals(1,low.plans.size());assertEquals(28583,low.plans.get(0).kit.get(GearSlot.WEAPON).gear.getId());
        var high=ManualMagicPreview.compare(snap,lv(0,99),false,PrayerBonuses.NONE,1,Spell.UNDEAD_GRASP,Map.of());
        assertEquals(3,high.plans.size());
        var shadow=high.plans.stream().filter(p->p.kit.get(GearSlot.WEAPON).gear.getId()==27277).findFirst().orElseThrow();
        assertFalse(shadow.kit.containsKey(GearSlot.SHIELD));assertEquals(Integer.valueOf(20714),high.removedShields.get(27277));
        assertTrue(ManualMagicPreview.describe(high).contains("Two-handed"));
        assertTrue(high.plans.stream().filter(p->p!=shadow).allMatch(p->p.kit.containsKey(GearSlot.SHIELD)));
        var locked=new GearCatalog.Levels(99,99,99,99,99,99,Map.of());
        assertFalse(ManualMagicPreview.spells(locked).contains(Spell.UNDEAD_GRASP));
        assertFalse(ManualMagicPreview.spells(locked).contains(Spell.ICE_BURST));
        assertTrue(ManualMagicPreview.spells(locked).contains(Spell.GHOSTLY_GRASP));
    }
}
