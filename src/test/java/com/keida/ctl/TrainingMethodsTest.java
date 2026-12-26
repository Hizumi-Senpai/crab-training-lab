package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.TrainingMath.*;
import static com.keida.ctl.TrainingMethods.*;

public class TrainingMethodsTest {
    @Test public void budgetEndpointsAreDistinctAndUnlimited() {
        assertEquals(0L,BudgetScale.at(0));
        assertEquals(Long.MAX_VALUE,BudgetScale.at(BudgetScale.last()));
        assertEquals("Owned / Free",BudgetScale.label(0));
        assertEquals("No budget limit",BudgetScale.label(Long.MAX_VALUE));
        assertEquals(BudgetScale.last()-1,BudgetScaleCalls.floorIndex(3_000_000_000L));
        for(int i=0;i<=BudgetScale.last();i++)assertEquals(i,BudgetScaleCalls.floorIndex(BudgetScale.at(i)));
    }
    @Test public void budgetSliderStartsWithSmallStepsThatGrow(){
        assertEquals(1_000_000L,BudgetScale.at(1));
        assertEquals(5_000_000L,BudgetScale.at(4));
        assertEquals(1_000_000_000L,BudgetScale.at(18));
        assertEquals(19,BudgetScale.last());
        for(int i=2;i<BudgetScale.last();i++)assertTrue(BudgetScale.at(i)>BudgetScale.at(i-1));
        assertEquals(1,BudgetScale.position(1));
        assertEquals(9,BudgetScale.position(37_500_000L));
        assertEquals(BudgetScale.last(),BudgetScale.position(Long.MAX_VALUE));
        assertEquals("45.2m",BudgetScale.compact(45_200_000L));
    }
    @Test public void crabXpRatesRespectMultiplierAndRealization() {
        assertEquals(126000,Method.GEM.rate(Skill.STRENGTH,Stance.AGGRESSIVE,10,100),1e-9);
    }
    @Test public void unlimitedCanConsiderPriceAboveIntegerLimit() {
        var owned=List.of(UpgradePlannerTest.SCIM);
        var base=UpgradePlannerTest.best(owned);
        var quote=new UpgradePlanner.Quote(UpgradePlannerTest.AXE,3_000_000_000L);
        var opts=UpgradePlanner.purchases(owned,Set.of(4587),List.of(quote),UpgradePlannerTest.MAX,Skill.STRENGTH,false,1,UpgradePlannerTest.NONE,BudgetScale.UNLIMITED,base);
        assertEquals(1,opts.size());
        assertTrue(UpgradePlanner.purchases(owned,Set.of(4587),List.of(quote),UpgradePlannerTest.MAX,Skill.STRENGTH,false,1,UpgradePlannerTest.NONE,1_000_000_000L,base).isEmpty());
    }
}
