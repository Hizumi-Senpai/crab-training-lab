package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.TrainingMath.*;
import static com.keida.ctl.TrainingMethods.*;
import static com.keida.ctl.TrainingMethodsCalls.*;

public class TrainingMethodsTest {
    @Test public void budgetEndpointsAreDistinctAndUnlimited() {
        assertEquals(0L,BudgetScale.at(0));
        assertEquals(Long.MAX_VALUE,BudgetScale.at(BudgetScale.last()));
        assertEquals("Owned / Free",BudgetScale.label(0));
        assertEquals("No budget limit",BudgetScale.label(Long.MAX_VALUE));
        assertEquals(BudgetScale.last()-1,BudgetScaleCalls.floorIndex(3_000_000_000L));
        for(int i=0;i<=BudgetScale.last();i++)assertEquals(i,BudgetScaleCalls.floorIndex(BudgetScale.at(i)));
    }
    @Test public void budgetSliderUsesFiftyMillionSteps(){
        assertEquals(50_000_000L,BudgetScale.at(1));
        assertEquals(300_000_000L,BudgetScale.at(6));
        assertEquals(1_000_000_000L,BudgetScale.at(20));
        assertEquals(21,BudgetScale.last());
        for(int i=1;i<BudgetScale.last();i++)assertEquals(50_000_000L,BudgetScale.at(i)-BudgetScale.at(i-1));
        assertEquals(0,BudgetScaleCalls.floorIndex(37_500_000L));
        assertEquals(6,BudgetScaleCalls.floorIndex(325_000_000L));
        assertEquals(20,BudgetScaleCalls.floorIndex(2_500_000_000L));
        assertEquals(1,BudgetScale.position(1));
        assertEquals(1,BudgetScale.position(37_500_000L));
        assertEquals(7,BudgetScale.position(325_000_000L));
        assertEquals(20,BudgetScale.position(2_500_000_000L));
        assertEquals(21,BudgetScale.position(Long.MAX_VALUE));
    }
    @Test public void crabXpRatesRespectMultiplierAndRealization() {
        assertEquals(126000,Method.GEM.rate(Skill.STRENGTH,Stance.AGGRESSIVE,10,100),1e-9);
        assertEquals(144000,Method.AMMONITE.rate(Skill.STRENGTH,Stance.AGGRESSIVE,10,100),1e-9);
        assertEquals(115200,Method.AMMONITE.rate(Skill.STRENGTH,Stance.AGGRESSIVE,10,80),1e-9);
        assertEquals(0,Method.SAND.rate(Skill.STRENGTH,Stance.ACCURATE,10,100),0);
        assertEquals(48000,Method.ROCK.rate(Skill.STRENGTH,Stance.CONTROLLED,10,100),1e-9);
    }
    @Test public void rankingRespectsAccessAndTargetXp() {
        var access=unknownAccess();
        access.put(Method.GEM,Access.LOCKED);
        access.put(Method.AMMONITE,Access.AVAILABLE);
        var realized=Map.of(Method.GEM,100,Method.AMMONITE,80,Method.SAND,75,Method.ROCK,70);
        var ranked=compare(Skill.STRENGTH,Stance.AGGRESSIVE,10,realized,access,5_000_000L);
        assertEquals(Method.AMMONITE,ranked.get(0).method);
        assertEquals(5_000_000.0/115200,ranked.get(0).hours,1e-9);
        assertEquals(Access.LOCKED,ranked.get(3).access);
        assertEquals(126000,ranked.get(3).xp,1e-9);
        var noXp=compare(Skill.STRENGTH,Stance.AGGRESSIVE,10,realized,access,null);
        assertTrue(Double.isNaN(noXp.get(0).hours));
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
