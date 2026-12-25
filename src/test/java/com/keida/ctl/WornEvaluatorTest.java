package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;

public class WornEvaluatorTest {
    private WornEvaluator evaluate(boolean range, int ammo, Spell spell, Integer... ids){
        // A fully populated bank cannot affect the equipped score.
        var snap=EquipmentSnapshot.empty().bank(ITEMS.keySet()).containers(Set.of(ids),Set.of());
        return WornEvaluator.evaluate(snap,range,XpBenchmark.MAX,false,PrayerBonuses.NONE,.9,ammo,spell,Map.of());
    }
    @Test public void wornUsesActualKitAndMarksOmittedGear(){
        var result=evaluate(true,0,null,861,882,10499);
        var reference=score(Map.of(GearSlot.WEAPON,ITEMS.get(861),GearSlot.AMMO,ITEMS.get(882),
            GearSlot.CAPE,ITEMS.get(10499)),true,XpBenchmark.MAX,false,PrayerBonuses.NONE,.9,null,0,Map.of());
        assertEquals(WornEvaluator.Status.MODELED,result.status);
        assertEquals(reference.xp,result.plan.xp,0);
        assertTrue(result.description.contains("Equipped projectile"));
        var partial=evaluate(true,0,null,861,882,10499,999999);
        assertEquals(WornEvaluator.Status.PARTIAL,partial.status);
        assertTrue(partial.description.contains("999999"));
        assertEquals(reference.xp,partial.plan.xp,0);
    }
    @Test public void assumptionsAreDistinctFromPhysicalAmmo(){
        var pipe=evaluate(true,11230,null,12926,20235);
        assertTrue(pipe.description.contains("Assumed loaded"));
        assertEquals(11230,pipe.plan.kit.get(GearSlot.AMMO).gear.getId());
        var magic=evaluate(false,0,Spell.STRIKE,1381);
        assertTrue(magic.description.contains("Assumed spell"));
        assertEquals(Spell.STRIKE,magic.plan.spell);
    }
    @Test public void incompatibleOrAbsentInputsDoNotInventAReplacement(){
        assertNull(evaluate(true,0,null,861,11230).plan);
        assertNull(evaluate(true,892,null,861,882).plan);
        assertNull(evaluate(false,0,Spell.ICE_BARRAGE,1381).plan);
        assertEquals(WornEvaluator.Status.NO_LEGAL_SETUP,evaluate(true,0,null,882).status);
    }
    @Test public void accountResetDiscardsPendingWornResults() throws Exception {
        var ref=new OtherStylePanel[1];
        javax.swing.SwingUtilities.invokeAndWait(()->{
            var p=new OtherStylePanel(null);ref[0]=p;p.mode(true);
            XpBenchmark.field(p,"Style view 0",javax.swing.JToggleButton.class).doClick(0);
            p.snapshot(XpBenchmark.MAX,EquipmentSnapshot.empty().containers(Set.of(861,882),Set.of()),Map.of());
            p.snapshot(null,EquipmentSnapshot.empty(),Map.of());
        });
        javax.swing.SwingUtilities.invokeAndWait(()->{
            var label=XpBenchmark.field(ref[0],"Style estimated XP",javax.swing.JLabel.class);
            assertFalse(label.getText().contains("XP/hr"));
            ref[0].cancel();
        });
    }
    @Test public void secondaryArrowsRequireAQuiverAndCannotOverridePrimary(){
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("ctl_quiver_ammo_id",892));
        for(boolean quiver:new boolean[]{true,false})for(int primary:new int[]{0,882}){
            int cape=quiver?28947:10499;
            var snap=EquipmentSnapshot.empty().containers(Set.of(861,cape),Set.of(),
                Map.of(GearCatalog.Slot.WEAPON,861,GearCatalog.Slot.CAPE,cape),primary,false);
            var result=WornEvaluator.evaluate(snap,true,lv,false,PrayerBonuses.NONE,1,0,null,Map.of());
            if(!quiver&&primary==0){
                assertNull(result.plan);
                continue;
            }
            assertEquals(primary==0?892:primary,result.plan.kit.get(GearSlot.AMMO).gear.getId());
            assertEquals(primary==0,result.description.contains("Quiver secondary ammo"));
            if(primary!=0)assertNull(WornEvaluator.evaluate(snap,true,lv,false,PrayerBonuses.NONE,1,892,null,Map.of()).plan);
        }
    }
}
