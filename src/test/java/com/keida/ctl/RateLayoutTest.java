package com.keida.ctl;

import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class RateLayoutTest {
    @Test public void actualTimeFollowsRateAndTarget(){
        int xp=TrainingMath.xpForLevel(99)-6600000;
        assertEquals("68.2",RateLayout.hours(xp,99,96838));
        assertEquals("61.0",RateLayout.hours(xp,99,108183));
        assertEquals("122.0",RateLayout.hours(xp,99,108183/2.0));
        assertEquals("—",RateLayout.hours(xp,99,Double.NaN));
        assertEquals("—",RateLayout.hours(-1,99,100000));
        assertEquals("—",RateLayout.hours(xp,99,0));
        assertEquals("0.0",RateLayout.hours(xp,80,100000));
        assertEquals(">9,999",RateLayout.hours(xp,99,1));
    }
    @Test public void actualColorComparesOnlyValidEstimates(){
        assertEquals(EquipmentGrid.OWNED,RateLayout.actualColor(108183,96838));
        assertEquals(EquipmentGrid.LOCKED,RateLayout.actualColor(90000,96838));
        assertEquals(EquipmentGrid.UNKNOWN,RateLayout.actualColor(Double.NaN,96838));
        assertEquals(EquipmentGrid.UNKNOWN,RateLayout.actualColor(90000,Double.NaN));
        assertEquals(EquipmentGrid.UNKNOWN,RateLayout.actualColor(96838,96838));
    }
    @Test public void columnsAndGearStayCentered() throws Exception{
        SwingUtilities.invokeAndWait(()->{
            var grid=new JPanel();
            var holder=RateLayout.centeredGrid(grid);holder.setSize(226,202);holder.doLayout();
            assertEquals(23,grid.getX());assertEquals(180,grid.getWidth());
            var dash=new Dashboard();dash.actual(108183,96838,TrainingMath.xpForLevel(99)-6600000,99,"108,183 XP/hr","test");
            assertEquals("61.0 hrs",XpBenchmark.field(dash,"Actual time to target",JLabel.class).getText());
            var yours=XpBenchmark.field(dash,"Actual XP rate",JLabel.class);
            assertEquals("Yours: 108,183 XP/hr",yours.getText());assertEquals(EquipmentGrid.OWNED,yours.getForeground());
        });
    }
}
