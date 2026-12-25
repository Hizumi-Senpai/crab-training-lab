package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ChargeRecipesTest {
    @Test public void starterAndRecurringFactsHaveSeparateSettlement(){
        var lv=XpBenchmark.MAX;
        var prices=Map.of(560,100L,562,10L,554,5L,12934,20L,21820,2L);
        assertEquals(Map.of(560,1.0,562,1.0,554,5.0),PrepaidCharges.materials(11905));
        assertSame(PrepaidCharges.materials(11905),ProgressionAcquisition.starter(33326));
        assertEquals(145,StarterCharges.weaponCost(11905,prices,lv));
        var cost=new TrainingResources.Cost(prices);
        ChargeRecipes.SEAS.emit(cost,2);
        assertEquals(290,cost.total,0);
        assertEquals(2002,StarterCharges.weaponCost(22550,prices,lv));
        assertEquals(Map.of(21820,1.0),ProgressionAcquisition.starter(22550));
        assertEquals(Map.of(21820,1.0),PrepaidCharges.materials(22545));
        assertNull(ProgressionAcquisition.starter(22545));
        assertNull(ChargeRecipes.powered(22550));
        assertNull(PrepaidCharges.materials(12926));
        assertEquals(Map.of(12934,1.0),ProgressionAcquisition.starter(12926));
        assertEquals(Long.MAX_VALUE,StarterCharges.weaponCost(22288,prices,lv));
        assertEquals(10,PrepaidCharges.gp(33323),0);
        assertEquals(0,PrepaidCharges.gp(12899),0);
    }
    @Test public void fixedFactsImmutableAndResourceOrderPreserved(){
        assertThrows(UnsupportedOperationException.class,()->ChargeRecipes.SEAS.units.clear());
        assertThrows(UnsupportedOperationException.class,()->ChargeRecipes.SWAMP.quantities.clear());
        var ledger=new ResourceLedger();
        ChargeRecipes.SWAMP.emit(ledger,2.5);
        assertEquals(List.of(560,562,554,12934),ledger.lines().stream().map(l->l.itemId).collect(java.util.stream.Collectors.toList()));
        assertEquals(List.of(2.5,2.5,12.5,2.5),ledger.lines().stream().map(l->l.rate).collect(java.util.stream.Collectors.toList()));
        assertNull(ChargeRecipes.fixed(31113));
        assertNull(ChargeRecipes.fixed(22325));
        assertEquals(Map.of(565,2.0,22446,.01),PrepaidCharges.materials(22325));
    }
}
