package com.keida.ctl;

import com.bestdps.data.GearSlot;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleAcquisitionCalls.*;

public class StyleIndexTest {
    @Test public void preservesContextOrderAndAllProjectilePairs(){
        for(boolean range:new boolean[]{true,false}){
            var index=StyleIndex.of(range);
            var expected=new ArrayList<>(ITEMS.values());
            if(range)expected.addAll(THROWN.values());
            expected.removeIf(i->!i.matches(range));
            assertEquals(expected,index.ordered);
            for(var slot:GearSlot.values()){
                var rows=new ArrayList<>(expected);
                rows.removeIf(i->i.gear.getSlot()!=slot);
                assertEquals(rows,index.slot(slot));
            }
            for(var w:index.slot(GearSlot.WEAPON)){
                var rows=new ArrayList<>(index.slot(GearSlot.AMMO));
                rows.removeIf(i->w.selfAmmo()||!range&&!w.salamander()||!compatibleAmmo(i,w));
                assertEquals(w.gear.getName(),rows,index.projectiles(w));
            }
            assertThrows(UnsupportedOperationException.class,()->index.ordered.clear());
        }
    }
    @Test public void conflictingRowsAreRejectedWithinOneContext(){
        var rows=new HashMap<Integer,Item>();
        insert(rows,ITEMS.get(11230));
        assertThrows(IllegalArgumentException.class,()->insert(rows,THROWN.get(11230)));
        assertSame(ITEMS.get(11230),rows.get(11230));
    }
    @Test public void poisonAliasesAreFlatAndHaveIdenticalRequirementsAndStats() throws IOException {
        var edges=new HashMap<Integer,Integer>();
        try(var in=StyleIndexTest.class.getResourceAsStream("poison-ammo-aliases.tsv");
            var reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
            for(String line;(line=reader.readLine())!=null;)if(!line.startsWith("#")){
                var fields=line.split("\t");
                assertNull(edges.put(Integer.valueOf(fields[0]),Integer.valueOf(fields[1])));
            }
        }
        assertFalse(edges.isEmpty());
        for(var e:edges.entrySet()){
            assertFalse(edges.containsKey(e.getValue()));
            var a=ITEMS.get(e.getKey());var b=ITEMS.get(e.getValue());
            assertEquals(GearSlot.AMMO,a.gear.getSlot());assertEquals(GearSlot.AMMO,b.gear.getSlot());
            assertEquals(a.requirements(),b.requirements());assertEquals(a.extra,b.extra);
            assertEquals(a.gear.getBonuses().getRangedStrength(),b.gear.getBonuses().getRangedStrength());
            assertEquals(a.gear.getOffensive().getRanged(),b.gear.getOffensive().getRanged());
            assertFalse(owns(Set.of(e.getValue()),e.getKey()));
        }
    }
}
