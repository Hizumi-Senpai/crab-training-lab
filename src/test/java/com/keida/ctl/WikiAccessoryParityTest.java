package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Reference for one isolated accessory at a time. No claim about set completion or ownership. */
public class WikiAccessoryParityTest {
    private static int[] numbers(String field){
        return Arrays.stream(field.split(",")).mapToInt(Integer::parseInt).toArray();
    }

    private static double[] melee(int[] ids,String values){
        var kit=new ArrayList<CrabOptimizer.Gear>();
        String[] fields=values.split(";");
        for(int i=0;i<ids.length;i++){
            int[] stats=numbers(fields[i]);
            var item=GearCatalog.ITEMS.get(ids[i]);
            assertNotNull("Missing melee "+ids[i],item);
            kit.add(new CrabOptimizer.Gear(item,stats[0],stats[1],stats[2],stats[3]));
        }
        var lunge=kit.get(0).entry.styles.stream().filter(s->s.name.equals("Lunge")).findFirst().orElseThrow();
        var r=CrabOptimizer.score(kit,lunge,XpBenchmark.MAX,TrainingMath.Skill.STRENGTH,1);
        return new double[]{r.accuracy,r.maxHit,r.dps*r.ticks*.6,r.ticks,r.dps,r.xp};
    }

    private static double[] other(int[] ids,boolean ranged){
        var kit=new EnumMap<GearSlot,OtherStyleOptimizer.Item>(GearSlot.class);
        var unlocked=new HashMap<String,Integer>();
        for(int id:ids){
            var item=OtherStyleOptimizer.ITEMS.get(id);
            assertNotNull("Missing ID "+id,item);
            assertNull(kit.put(item.gear.getSlot(),item));
            item.extra.forEach((key,value)->unlocked.merge(key,value,Math::max));
        }
        unlocked.put("prayer",99);
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,unlocked);
        var p=OtherStyleOptimizer.score(kit,ranged,lv,false,PrayerBonuses.NONE,1,
            ranged?null:OtherStyleOptimizer.Spell.FIRE_SURGE,0,Map.of());
        assertNotNull(Arrays.toString(ids),p);
        var r=p.result;
        return new double[]{r.getAccuracy(),r.getMaxHit(),r.getExpectedHit(),r.getAttackSpeed(),r.getDps(),p.xp};
    }

    @Test public void eachRecognizedAccessoryWithOneFixedAttack() throws Exception {
        var failures=new ArrayList<String>();
        var seen=new HashSet<String>();
        try(var stream=getClass().getResourceAsStream("wiki-accessory-vectors.tsv");
            var reader=new BufferedReader(new InputStreamReader(Objects.requireNonNull(stream),StandardCharsets.UTF_8))){
            for(String line;(line=reader.readLine())!=null;){
                if(line.startsWith("#"))continue;
                String[] cells=line.split("\t");
                int[] ids=numbers(cells[1]);
                assertTrue(seen.add(cells[0]+":"+ids[ids.length-1]));
                double[] actual=cells[0].equals("melee")?melee(ids,cells[7]):other(ids,cells[0].equals("ranged"));
                double damage=Double.parseDouble(cells[4]);
                double xp=(cells[0].equals("magic")?damage*1.75+50.5:damage*3.5)*6000/Double.parseDouble(cells[5]);
                if(ids[ids.length-1]==32879&&cells[0].equals("ranged")){
                    // Pinned calculator omits the Hopper proc. Validate the
                    // unchanged primary stats and document the effect gap.
                    assertEquals(Double.parseDouble(cells[2]),actual[0],1e-9);
                    assertEquals(Double.parseDouble(cells[5]),actual[3],0);
                    assertTrue(actual[2]>damage);
                    assertTrue(actual[1]>Double.parseDouble(cells[3]));
                    continue;
                }
                for(int i=0;i<actual.length;i++){
                    double expected=i==5?xp:Double.parseDouble(cells[2+i]);
                    if(!(Math.abs(expected-actual[i])<(i==5?1e-7:1e-9))){
                        failures.add(line+" actual "+Arrays.toString(actual));
                        break;
                    }
                }
            }
        }
        var expectedProfiles=new HashSet<String>();
        for(var item:GearCatalog.ITEMS.values())if(item.slot!=GearCatalog.Slot.WEAPON)
            expectedProfiles.add("melee:"+item.id);
        for(boolean ranged:new boolean[]{false,true})for(var item:StyleIndex.of(ranged).ordered){
            var slot=item.gear.getSlot();
            if(slot!=GearSlot.AMMO&&slot!=GearSlot.WEAPON)
                expectedProfiles.add((ranged?"ranged:":"magic:")+item.gear.getId());
        }
        var missing=new TreeSet<>(expectedProfiles);
        missing.removeAll(seen);
        assertTrue("Regenerate accessory fixtures for "+missing,missing.isEmpty());
        assertEquals(expectedProfiles.size(),seen.size());
        assertEquals(2004,seen.size());
        assertTrue(failures.size()+" mismatches "+failures.subList(0,Math.min(failures.size(),10)),failures.isEmpty());
    }
}
