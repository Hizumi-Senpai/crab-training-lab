package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SupplyObservationsTest {
    @Test public void decodedRuneSlotsAggregateAndIgnoreEmpty(){
        assertEquals(Map.of(554,125L,560,20L),SupplyObservations.runeCounts(
            new int[]{1,0,2,1,3,4},new int[]{100,99,20,25,0,10},x->x==1?554:x==2?560:-1));
    }
    @Test public void bankAndLiveStocksDoNotMixOrPersist(){
        var observed=SupplyObservations.EMPTY.live(Map.of(554,125L),true,Map.of(892,70L),true).bank(Map.of(554,1000L),123);
        assertEquals(125,observed.pouchCount(554));assertEquals(70,observed.quiverCount(892));
        assertEquals(1000,observed.bankCount(554));assertEquals(0,observed.bankCount(560));
        var snap=EquipmentSnapshot.empty().withCarriedSupplies(Map.of(554,20L),true).withObservations(observed);
        assertEquals(20,snap.carriedCount(554));assertEquals(125,snap.observations.pouchCount(554));
        var changed=snap.containers(Set.of(),Set.of());
        assertEquals(-1,changed.observations.pouchCount(554));assertEquals(1000,changed.observations.bankCount(554));
        var forgotten=snap.forgetBank();assertEquals(-1,forgotten.observations.bankCount(554));assertEquals(125,forgotten.observations.pouchCount(554));
        assertEquals(-1,snap.restore(new SavedState.Bank(456,Set.of())).observations.bankCount(554));
        assertFalse(observed.sameLive(observed.live(Map.of(554,124L),true,Map.of(892,70L),true)));
        assertTrue(observed.sameLive(observed.bank(Map.of(554,9L),456)));
    }
}
