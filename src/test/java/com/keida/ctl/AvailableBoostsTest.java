package com.keida.ctl;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.CrabOptimizer.Boost.*;
public class AvailableBoostsTest {
    @Test public void basicPrayerThresholds(){
        int[] levels={1,4,7,13,16,31,34};
        var expected=new CrabOptimizer.Boost[]{NONE,BURST,BASIC,MIXED_LOW,MID,MIXED_HIGH,PRAYERS};
        for(int i=0;i<levels.length;i++)assertEquals(expected[i],AvailableBoosts.prayer(levels[i],99,99,99,false,false,true));
    }
    @Test public void advancedPrayerUnlocks(){
        assertEquals(PRAYERS,AvailableBoosts.prayer(99,99,99,99,false,false,true));
        assertEquals(CHIVALRY,AvailableBoosts.prayer(70,69,99,99,true,false,true));
        assertEquals(PIETY,AvailableBoosts.prayer(83,99,99,99,true,true,true));
        assertEquals(PIETY,AvailableBoosts.prayer(84,99,74,99,true,true,true));
        assertEquals(ZEAL,AvailableBoosts.prayer(84,99,99,99,true,true,true));
        assertEquals(PRAYERS,AvailableBoosts.prayer(99,99,99,99,true,true,false));
    }
    @Test public void toggleCombinationsPreservePrayer(){
        for(var b:CrabOptimizer.Boost.values()){
            assertEquals(b.accuracy,b.withPotion(true).accuracy,0);
            assertEquals(b.strength,b.withPotion(false).strength,0);
            assertEquals(118,b.withPotion(true).level(99));
            assertEquals(99,b.withPotion(false).level(99));
        }
    }
}
