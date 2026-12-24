package com.keida.ctl;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.UpgradePlannerTest.*;
public class TrainingComparisonTest {
    @Test public void fixedSwapRetainsCostsOfRemainingPurchases(){
        var ring=g(28307,0,12);
        var kit=best(List.of(SCIM,RANCOUR,ring));
        var option=new SlotAlternatives.Option(ring,3_000_000,kit);
        var previous=List.of(new UpgradePlanner.Quote(RANCOUR,4_000_000),
            new UpgradePlanner.Quote(AXE,2_000_000));
        var cost=TrainingComparison.swapPurchases(option,previous);
        assertEquals(7_000_000,TrainingComparison.totalCost(cost));
        assertEquals(2,cost.size());
        assertEquals(Long.MAX_VALUE,TrainingComparison.totalCost(List.of(new UpgradePlanner.Quote(SCIM,Long.MAX_VALUE-1),new UpgradePlanner.Quote(RANCOUR,3))));
    }
}
