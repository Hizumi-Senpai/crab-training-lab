package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

public class P8eCoverageTest {
    @Test public void fastWeaponsAndColossalAreFunctional(){
        for(int id:new int[]{12727,23360,24219,27645}){
            var e=GearCatalog.ITEMS.get(id);
            assertNotNull(e);assertEquals(3,e.ticks);
            assertTrue(e.styles.stream().anyMatch(s->s.stance==TrainingMath.Stance.AGGRESSIVE));
        }
        var colossal=GearCatalog.ITEMS.get(27021);
        assertEquals(60,colossal.a);assertTrue(colossal.twoHanded);
        for(int id:new int[]{25979,25981,27287,27291}){
            var e=GearCatalog.ITEMS.get(id);assertEquals(id==25979?65:80,e.a);
            assertTrue(GearExplanation.requiredQuests(e).contains(net.runelite.api.Quest.BENEATH_CURSED_SANDS));
        }
        assertEquals(70,GearCatalog.ITEMS.get(28988).a);
        assertEquals(75,GearCatalog.ITEMS.get(28988).m);
    }

    @Test public void ornamentedVoidKeepsExactSetEffectsAndBounds(){
        for(boolean range:new boolean[]{true,false}){
            var base=new EnumMap<GearSlot,Item>(GearSlot.class);
            for(int id:range?new int[]{861,892,11664,13072,13073,8842}:new int[]{1381,11663,13072,13073,8842}){
                var item=ITEMS.get(id);base.put(item.gear.getSlot(),item);
            }
            var variant=new EnumMap<>(base);
            variant.put(GearSlot.BODY,ITEMS.get(26469));variant.put(GearSlot.LEGS,ITEMS.get(26471));
            var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("prayer",99));
            var spell=range?null:Spell.FIRE_SURGE;
            var a=score(base,range,lv,false,PrayerBonuses.NONE,1,spell,0,Map.of());
            var b=score(variant,range,lv,false,PrayerBonuses.NONE,1,spell,0,Map.of());
            assertNotNull(a);assertNotNull(b);assertEquals(a.xp,b.xp,1e-9);
            var owned=new HashSet<Integer>();variant.values().forEach(i->owned.add(i.gear.getId()));
            var result=search(range,lv,owned,Map.of(),0,false,PrayerBonuses.NONE,1,range?892:0,spell);
            assertFalse(result.isEmpty());assertEquals(b.xp,result.get(0).xp,1e-9);
        }
        assertEquals(2,GearCatalog.voidPiece(GearCatalog.ITEMS.get(26469)));
        assertEquals(4,GearCatalog.voidPiece(GearCatalog.ITEMS.get(26471)));
        assertFalse(ITEMS.containsKey(27550));assertFalse(ITEMS.containsKey(27552));
    }
    @Test public void berserkerNecklaceCannotBePrunedByRawStats(){
        var lv=XpBenchmark.MAX;
        var w=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(6523),47,38,-2,49);
        var ring=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(11773),0,0,0,8);
        var regular=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(6585),10,10,10,8);
        var neck=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(11128),-10,-10,-10,7);
        var orn=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(23240),-10,-10,-10,7);
        var skill=TrainingMath.Skill.STRENGTH;
        var style=w.entry.styles.stream().filter(st->st.stance==TrainingMath.Stance.AGGRESSIVE&&st.damage==GearCatalog.Damage.STAB).findFirst().orElseThrow();
        var normal=CrabOptimizerCalls.score(List.of(w,ring,regular),style,lv,skill,1);
        var special=CrabOptimizerCalls.score(List.of(w,ring,neck),style,lv,skill,1);
        assertTrue(special.xp>normal.xp);
        assertEquals(special.xp,CrabOptimizerCalls.score(List.of(w,ring,orn),style,lv,skill,1).xp,1e-9);
        var pool=List.of(w,ring,regular,neck,orn);
        var owned=Set.of(6523,11773,6585,11128,23240);
        assertEquals(special.xp,CrabOptimizerCalls.best(pool,lv,skill,false,1).orElseThrow().xp,1e-9);
        var plans=BudgetOptimizerCalls.optimize(pool,owned,List.of(),lv,skill,false,1,CrabOptimizer.Boost.NONE,0);
        assertEquals(special.xp,plans.stream().mapToDouble(p->p.result.xp).max().orElseThrow(),1e-9);
        assertFalse(lv.permits(GearCatalog.ITEMS.get(27550)));
        assertFalse(lv.permits(GearCatalog.ITEMS.get(27552)));
    }
    @Test public void ordinaryCeilingNeverUnderestimatesReviewedDirectAttacks(){
        var lv=XpBenchmark.MAX;
        for(int id:new int[]{4587,12727,23360,24219,27645,25979,28988}){
            var w=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(id),50,50,50,45);
            for(int[] accessories:new int[][]{{},{11665,26469,26471,8842},{24419,24420,24421}}){
                var kit=new ArrayList<CrabOptimizer.Gear>();kit.add(w);
                for(int a:accessories)kit.add(new CrabOptimizer.Gear(GearCatalog.ITEMS.get(a),5,5,5,7));
                int strength=kit.stream().mapToInt(g->g.str).sum();
                for(var style:w.entry.styles)for(var skill:TrainingMath.Skill.values()){
                    if(style.stance.share(skill)==0)continue;
                    for(var boost:CrabOptimizer.Boost.values()){
                        var rate=CrabOptimizer.score(kit,style,lv,skill,.83,boost).xp;
                        var upper=BudgetOptimizer.ordinaryCeiling(w.entry,style,strength,accessories.length==4,lv,skill,.83,boost);
                        assertTrue(w.entry.name+" "+style.name+" "+boost+": "+rate+" > "+upper,rate<=upper+1e-8);
                    }
                }
            }
        }
    }
    @Test public void independentBlessingsOccupyFreeAmmoWithoutDamage() throws Exception{
        var seen=new HashSet<String>();
        try(var stream=getClass().getResourceAsStream("wiki-blessing-vectors.tsv");
            var in=new BufferedReader(new InputStreamReader(Objects.requireNonNull(stream),StandardCharsets.UTF_8))){
            for(String line;(line=in.readLine())!=null;){
                if(line.startsWith("#"))continue;
                var r=line.split("\\t");boolean range=r[0].equals("ranged");int id=Integer.parseInt(r[1]);
                assertTrue(seen.add(r[0]+":"+id));assertTrue(BLESSINGS.containsKey(id));
                assertEquals(Integer.parseInt(r[2]),blessingPrayer(id));assertEquals(id,bestBlessing(Set.of(id),0));
                var p=WeaponFixtureInputsTest.scoreKit(ITEMS.get(range?23983:1381),null,range,range?null:Spell.FIRE_SURGE);
                assertNotNull(p);assertTrue(freeAmmoSlot(p,range));
                assertEquals(Double.parseDouble(r[3]),p.result.getAccuracy(),1e-9);
                assertEquals(Double.parseDouble(r[4]),p.result.getMaxHit(),1e-9);
                assertEquals(Double.parseDouble(r[5]),p.result.getExpectedHit(),1e-9);
                assertEquals(Double.parseDouble(r[6]),p.result.getAttackSpeed(),1e-9);
                assertEquals(Double.parseDouble(r[7]),p.result.getDps(),1e-9);
            }
        }
        assertEquals(BLESSINGS.size()*2,seen.size());
    }
}
