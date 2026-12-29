package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class PrayerSupplyTest {
    @Test public void dosesAndRestoreBonuses(){
        assertEquals(31,PrayerSupply.pointsPerDose(99,false));
        assertEquals(33,PrayerSupply.pointsPerDose(99,true));
        assertEquals(17,PrayerSupply.pointsPerDose(40,false));
        assertEquals(18,PrayerSupply.pointsPerDose(41,true));
        assertTrue(PrayerSupply.inventoryBoost(Set.of(6714)));
        assertFalse(PrayerSupply.inventoryBoost(Set.of(13202))); // ring must be equipped
        assertTrue(PrayerSupply.equippedBoost(13202));
        assertFalse(PrayerSupply.equippedBoost(13329)); // cosmetic max cape not ordinary max cape
        assertEquals(1600.0/31,PrayerSupply.dosesPerHour(99,24,15,false),1e-9);
        assertEquals(1600.0/33*1000,PrayerSupply.gpPerHour(4000,99,24,15,true),1e-8);
        assertEquals(0,PrayerSupply.gpPerHour(0,99,0,0,false),0);
        assertEquals(12.5,PrayerSupply.dosesPerHour(8,1,0,false),1e-9);
        assertTrue(Double.isNaN(PrayerSupply.gpPerHour(0,99,24,0,false)));
    }
}
