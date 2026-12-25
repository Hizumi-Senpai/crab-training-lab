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

public class WikiStyleParityTest {
    @Test public void pinnedDirectAttacks() throws Exception {
        var castXp=Map.of("STRIKE",5.5,"WATER_BOLT",16.5,"FIRE_WAVE",42.5,"FIRE_SURGE",50.5);
        int rows=0,waterDifferences=0;
        var failures=new ArrayList<String>();
        try(var stream=getClass().getResourceAsStream("wiki-style-vectors.tsv");
            var in=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
            for(String line;(line=in.readLine())!=null;)if(!line.startsWith("#")){
                rows++;
                var cells=line.split("\t");
                var kit=new EnumMap<GearSlot,Item>(GearSlot.class);
                for(String raw:cells[0].split(",")){
                    var item=ITEMS.get(Integer.parseInt(raw));
                    assertNotNull(raw,item);
                    kit.put(item.gear.getSlot(),item);
                }
                int level=Integer.parseInt(cells[1]);boolean ranged=cells[3].equals("-");
                var lv=new GearCatalog.Levels(99,99,99,level,level,99,Map.of("ward_access",1,"prayer",99));
                // Numeric fixtures deliberately include hypothetical level previews.
                var p=score(kit,ranged,lv,cells[2].equals("1"),PrayerBonuses.NONE,1,
                    ranged?null:Spell.valueOf(cells[3]),0,Map.of(),true);
                assertNotNull(line,p);
                double ticks=Double.parseDouble(cells[7]),expected=Double.parseDouble(cells[6]);
                if(cells[0].equals("1381,25574")&&cells[3].equals("WATER_BOLT")){
                    // The pinned calculator uses 120% accuracy. The Wiki PvM
                    // table and CTL use 110%. Independently verify BOTH sets
                    // of numbers. Keep raw evidence unchanged. See COVERAGE.md.
                    waterDifferences++;
                    int base=(level+(cells[2].equals("1")?4:0)+9)*(64+10+8);
                    int defence=(1+9)*64;
                    double reference=1-(defence+2.0)/(2*(base*12/10+1));
                    double pvm=1-(defence+2.0)/(2*(base*11/10+1));
                    double mean=13/2.0+1.0/14;
                    assertEquals(reference,Double.parseDouble(cells[4]),1e-12);
                    assertEquals(reference*mean,expected,1e-12);
                    assertEquals(reference*mean/3,Double.parseDouble(cells[8]),1e-12);
                    assertEquals(13,Double.parseDouble(cells[5]),0);assertEquals(5,ticks,0);
                    assertEquals(pvm,p.result.getAccuracy(),1e-12);
                    assertEquals(13,p.result.getMaxHit());assertEquals(5,p.result.getAttackSpeed());
                    assertEquals(pvm*mean,p.result.getExpectedHit(),1e-12);
                    assertEquals(pvm*mean/3,p.result.getDps(),1e-12);
                    assertEquals((pvm*mean*1.75+16.5)*1200,p.xp,1e-7);
                    continue;
                }
                double xp=(expected*(ranged?3.5:1.75)+castXp.getOrDefault(cells[3],0.0))*6000/ticks;
                double[] actual={p.result.getAccuracy(),p.result.getMaxHit(),p.result.getExpectedHit(),p.result.getAttackSpeed(),p.result.getDps()};
                for(int i=0;i<actual.length;i++)if(!(Math.abs(actual[i]-Double.parseDouble(cells[i+4]))<1e-9)){
                    failures.add(line+" actual="+Arrays.toString(actual));break;
                }
                if(!(Math.abs(xp-p.xp)<1e-7))failures.add(line+" XP "+xp+" vs "+p.xp);
            }
        }
        assertEquals(150,rows);assertEquals(4,waterDifferences);
        assertTrue(failures.size()+" mismatches "+failures.subList(0,Math.min(failures.size(),6)),failures.isEmpty());
    }
}
