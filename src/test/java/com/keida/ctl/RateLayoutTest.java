package com.keida.ctl;

import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class RateLayoutTest {
    @Test public void actualTimeFollowsRateAndTarget(){
        int xp=TrainingMath.xpForLevel(99)-6600000;
        assertEquals("68.2 hrs to 99",RateLayout.timeToGoal(xp,99,96838));
        assertEquals("61.0 hrs to 99",RateLayout.timeToGoal(xp,99,108183));
        assertEquals("122.0 hrs to 99",RateLayout.timeToGoal(xp,99,108183/2.0));
        assertEquals("— hrs to 99",RateLayout.timeToGoal(xp,99,Double.NaN));
        assertEquals("— hrs to 99",RateLayout.timeToGoal(-1,99,100000));
        assertEquals("— hrs to 99",RateLayout.timeToGoal(xp,99,0));
        assertEquals("0.0 hrs to 80",RateLayout.timeToGoal(xp,80,100000));
        assertEquals(">9,999 hrs to 99",RateLayout.timeToGoal(xp,99,1));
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
            JLabel estimate=new JLabel(),actual=new JLabel(),et=new JLabel(),at=new JLabel(),stance=new JLabel(),state=new JLabel();
            var row=RateLayout.create(estimate,actual,et,at,stance,state);
            row.setSize(226,85);row.doLayout();
            assertEquals(row.getComponent(0).getWidth(),row.getComponent(1).getWidth());
            assertTrue(((JPanel)row.getComponent(1)).getBorder().getBorderInsets(row.getComponent(1)).left>=1);
            var grid=new JPanel();
            var holder=RateLayout.centeredGrid(grid);holder.setSize(226,202);holder.doLayout();
            assertEquals(23,grid.getX());assertEquals(180,grid.getWidth());
            RateLayout.actual(actual,at,state,108183,96838,TrainingMath.xpForLevel(99)-6600000,99,"108,183 XP/hr","test");
            assertEquals("61.0 hrs to 99",at.getText());assertEquals("Live sample",state.getText());
        });
    }
}
