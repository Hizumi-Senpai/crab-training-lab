package com.keida.ctl;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReleaseLifecycleTest {
    @Test public void queuedOldAccountPublicationIsDiscarded(){
        var session=new SessionPublication();var count=new AtomicInteger();
        var stale=session.guarded(()->count.addAndGet(100));
        session.invalidate();
        var current=session.guarded(count::incrementAndGet);
        stale.run();current.run();assertEquals(1,count.get());
        session.invalidate();current.run();assertEquals(1,count.get());
    }
    @Test public void snapshotDialogLifetimeInvalidatesAndDetaches() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var p=new JPanel();var cancellations=new AtomicInteger();
            try(var scope=new SessionDialogs.Scope(p,cancellations::incrementAndGet)){
                SessionDialogs.invalidate(p);assertEquals(1,cancellations.get());
            }
            SessionDialogs.invalidate(p);assertEquals(1,cancellations.get());
        });
    }
    @Test public void accountConfirmationsNeverSurviveReset() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var p=new OtherStylePanel(null);
            p.snapshot(XpBenchmark.MAX,EquipmentSnapshot.empty(),Map.of());
            var quiver=XpBenchmark.field(p,"Style quiver recovery confirmation",JComboBox.class);
            var hits=XpBenchmark.field(p,"Style crystal hits assumption",JSpinner.class);
            var names=List.of("Style skill cape recovery confirmation","Style Saradomin confirmation","Style Guthix confirmation","Style Zamorak confirmation","Style Charge assumption","Style prayer","Style potion");
            for(String name:names)XpBenchmark.field(p,name,JCheckBox.class).setSelected(true);
            quiver.setSelectedIndex(2);hits.setValue(80);
            p.snapshot(null,EquipmentSnapshot.empty(),Map.of());
            for(String name:names)assertFalse(name,XpBenchmark.field(p,name,JCheckBox.class).isSelected());
            assertEquals(0,quiver.getSelectedIndex());assertEquals(-1,hits.getValue());
            assertFalse(XpBenchmark.field(p,"Style estimated XP",JLabel.class).getText().contains("XP/hr"));
            p.cancel();
        });
    }
    @Test public void prayerUnlockSnapshotInvalidatesQuery(){
        var a=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("ctl_rigour",0));
        var b=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("ctl_rigour",1));
        var pr=com.bestdps.calc.PrayerBonuses.NONE;
        var x=new StyleQuery(true,a,Set.of(861),Map.of(),false,false,pr,.9,882,null,false);
        var y=new StyleQuery(true,b,Set.of(861),Map.of(),false,false,pr,.9,882,null,false);
        assertNotEquals(x,y);
    }
}
