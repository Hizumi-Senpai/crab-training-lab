package com.keida.ctl;

import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class DashboardTest {
    private static ResultCache.Entry range(long envelope,double[]... steps){
        return new ResultCache.Entry(){
            public long envelope(){return envelope;}
            public int points(){return steps.length;}
            public double[][] steps(){return steps;}
        };
    }
    private static <T extends JComponent> T get(Dashboard d,String name,Class<T> type){return XpBenchmark.field(d,name,type);}
    @Test public void nextUpgradeSkipsTinyStepsAndMovesTheBudget() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var d=new Dashboard();int[] changes={0};d.budgetChanged=()->changes[0]++;
            var next=get(d,"Next upgrade",JButton.class);var slider=get(d,"Budget slider",JSlider.class);
            d.budget(0);assertFalse("nothing known yet",next.isVisible());
            d.upgrades(range(BudgetScale.UNLIMITED,new double[]{0,1000},new double[]{500_000,1005},new double[]{120_000_000,1100},new double[]{900_000_000,1200}));
            assertTrue(next.isVisible());assertTrue(next.getText(),next.getText().contains("120m")&&next.getText().contains("+100"));
            next.doClick();assertEquals(120_000_000L,d.budget);assertEquals(1,changes[0]);
            assertEquals(BudgetScale.position(120_000_000L),slider.getValue());
            assertTrue(next.getText(),next.getText().contains("900m"));
            next.doClick();assertFalse("best gear reached",next.isVisible());
            slider.setValue(0);assertEquals(0,d.budget);assertEquals("a moved slider counts once",3,changes[0]);
            d.upgrades(range(50_000_000,new double[]{0,1000},new double[]{10_000_000,2000}));
            assertFalse("a partial range could miss cheaper steps",next.isVisible());
        });
    }
    @Test public void upgradesWithoutAFreeKitStillWork() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var d=new Dashboard();d.budget(0);
            d.upgrades(range(BudgetScale.UNLIMITED,new double[]{2_000_000,900}));
            assertTrue(get(d,"Next upgrade",JButton.class).getText().contains("+900"));
            d.upgrades(range(BudgetScale.UNLIMITED));assertFalse(get(d,"Next upgrade",JButton.class).isVisible());
        });
    }
    @Test public void exactBudgetsAndUnlimitedStayDistinct() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var d=new Dashboard();var exact=get(d,"Purchase budget GP",JSpinner.class);
            exact.setValue(37_500_000L);assertEquals(37_500_000L,d.budget);
            d.budget(BudgetScale.UNLIMITED);assertFalse(exact.isEnabled());
            assertEquals("No budget limit",get(d,"Budget selection",JLabel.class).getText());
            assertEquals(37_500_000L,((Number)exact.getValue()).longValue());
        });
    }
    @Test public void budgetArrowsAndTypingWorkAfterTheSliderMoved() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var d=new Dashboard();var exact=get(d,"Purchase budget GP",JSpinner.class);
            get(d,"Budget slider",JSlider.class).setValue(BudgetScale.position(50_000_000L));
            exact.setValue(exact.getNextValue());assertEquals(51_000_000L,d.budget);
            exact.setValue(exact.getPreviousValue());exact.setValue(exact.getPreviousValue());assertEquals(49_000_000L,d.budget);
            ((JSpinner.DefaultEditor)exact.getEditor()).getTextField().setText("37,500,000");
            try{exact.commitEdit();}catch(java.text.ParseException e){throw new AssertionError(e);}
            assertEquals(37_500_000L,d.budget);
        });
    }
    @Test public void attentionNamesOnlyWhatNeedsIt(){
        assertEquals("",Ui.attention(0,0,false));
        assertTrue(Ui.attention(2,1,false).contains("2 to buy"));assertTrue(Ui.attention(2,1,false).contains("1 not usable yet"));
        assertTrue(Ui.attention(0,0,true).startsWith("<font"));
    }
}
