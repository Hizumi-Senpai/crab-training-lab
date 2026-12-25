package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static org.junit.Assert.*;

public class P8dCoverageTest {
    @Test public void whiteGearRequiresWantedAndCorrectCombatSkill(){
        var locked=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("prayer",99));
        var lowAttack=new GearCatalog.Levels(1,10,10,99,99,99,Map.of("prayer",10,"wanted",1));
        var lowPrayer=new GearCatalog.Levels(1,10,10,99,99,99,Map.of("prayer",9,"wanted",1));
        for(int id:new int[]{6587,6589,6591,6593,6595,6597,6599,6601,6603,6605,6607,6609,6611,6613,6615,6617,6619,6621,6623,6625,6627,6629,6631,6633}){
            var e=GearCatalog.ITEMS.get(id);assertNotNull("White "+id,e);
            assertFalse("Wanted "+id,locked.permits(e));
        }
        assertTrue(lowAttack.permits(GearCatalog.ITEMS.get(6613)));
        assertFalse(lowPrayer.permits(GearCatalog.ITEMS.get(6613)));
        assertFalse(lowAttack.permits(GearCatalog.ITEMS.get(6611)));
        assertFalse(ITEMS.get(6603).eligible(locked,false));
        assertFalse(ITEMS.containsKey(6617));
        for(int id:new int[]{667,772,975,2961,2963,6313,6315,6317})
            assertNotNull(GearCatalog.ITEMS.get(id));
    }
    @Test public void questArrowsRequireOwnershipAndCorrectBow(){
        var lv=XpBenchmark.MAX;
        assertTrue(compatibleAmmo(ITEMS.get(78),ITEMS.get(855)));
        assertFalse(compatibleAmmo(ITEMS.get(78),ITEMS.get(849)));
        assertTrue(compatibleAmmo(ITEMS.get(5625),ITEMS.get(849)));
        assertFalse(compatibleAmmo(ITEMS.get(5625),ITEMS.get(843)));
        assertTrue(compatibleAmmo(ITEMS.get(2536),ITEMS.get(849)));
        assertFalse(compatibleAmmo(ITEMS.get(2536),ITEMS.get(843)));
        var quotes=Map.of(78,1L,855,1L);
        var notOwned=search(true,lv,Set.of(855),quotes,100,false,PrayerBonuses.NONE,1,78,null);
        assertTrue(notOwned.isEmpty());
        var owned=search(true,lv,Set.of(855,78),quotes,0,false,PrayerBonuses.NONE,1,78,null);
        assertFalse(owned.isEmpty());assertEquals(78,owned.get(0).kit.get(GearSlot.AMMO).gear.getId());
        var a=WeaponFixtureInputsTest.scoreKit(ITEMS.get(849),ITEMS.get(888),true,null);
        var b=WeaponFixtureInputsTest.scoreKit(ITEMS.get(849),ITEMS.get(5625),true,null);
        assertNotNull(a);assertNotNull(b);assertEquals(a.xp,b.xp,1e-9);
    }
    @Test public void veracAllStatesUseCrushAndStab(){
        for(int id:new int[]{4755,4982,4983,4984,4985}){
            var e=GearCatalog.ITEMS.get(id);
            assertEquals(4,e.styles.size());
            assertTrue(e.styles.stream().anyMatch(s->s.damage==GearCatalog.Damage.STAB&&s.stance==TrainingMath.Stance.CONTROLLED));
            assertTrue(e.styles.stream().anyMatch(s->s.damage==GearCatalog.Damage.CRUSH&&s.stance==TrainingMath.Stance.AGGRESSIVE));
            assertFalse(e.styles.stream().anyMatch(s->s.damage==GearCatalog.Damage.SLASH));
        }
    }
}
