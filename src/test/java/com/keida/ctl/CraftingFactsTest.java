package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class CraftingFactsTest {
    @Test public void crystalCreationFactsAgreeAcrossQuoteAndPhysicalStock(){
        var prices=Map.of(25859,1000L,23956,100L,23959,150L);
        for(var recipe:CraftingFacts.Crystal.values()){
            for(boolean skilled:new boolean[]{false,true}){
                var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("smithing",skilled?recipe.tier:recipe.tier-1,"crafting",recipe.tier));
                int shards=recipe.baseShards+(skilled?0:recipe.fee);
                long expected=prices.get(recipe.seed)*recipe.seeds+shards;
                assertEquals(shards,recipe.shards(lv));
                assertEquals(expected,StyleAcquisition.crystalAcquisition(recipe.id,prices,lv));
                assertEquals(expected,CraftingLedger.crystals(List.of(recipe.id),Set.of(),prices,lv));
            }
        }
        assertNull(CraftingFacts.Crystal.of(23983));
        assertEquals(1,CraftingLedger.crystals(List.of(23971),Set.of(23973),prices,XpBenchmark.MAX));
    }
    @Test public void everyTreadsStateRetainsItsMissingComponents(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("runecraft",60));
        var prices=Map.of(31088,1000L,13239,100L,13237,200L,13235,300L,31111,2L);
        int[] masks={0,1,2,4,3,5,6,7};
        for(int i=1;i<masks.length;i++){
            int id=CraftingFacts.TREAD_STATES.get(i),mask=masks[i];
            assertEquals(mask,CraftingFacts.treadsMask(id));
            for(int j=0;j<masks.length;j++){
                int installed=masks[j];
                if((installed&mask)!=installed)continue;
                int missing=mask&~installed;
                long expected=8000L*Integer.bitCount(missing);
                for(int bit=0;bit<3;bit++)if((missing&(1<<bit))!=0)expected+=100*(bit+1);
                var owned=Set.of(CraftingFacts.TREAD_STATES.get(j));
                assertEquals(expected,CraftingLedger.treads(id,owned,prices,lv,0));
                assertEquals(expected,StyleAcquisition.treadsAcquisition(id,prices,lv,owned));
            }
        }
        assertThrows(UnsupportedOperationException.class,()->CraftingFacts.TREAD_STATES.clear());
    }
}
