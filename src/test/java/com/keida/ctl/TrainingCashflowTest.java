package com.keida.ctl;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class TrainingCashflowTest {
    @Test public void prayerFormulaAndInventoryEligibility(){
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
        assertEquals(4,PrayerSupply.doseCount(2434));assertEquals(3,PrayerSupply.doseCount(139));
        assertEquals(2,PrayerSupply.doseCount(141));assertEquals(1,PrayerSupply.doseCount(143));
        assertEquals(0,PrayerSupply.doseCount(2435)); // note, not usable dose
        assertEquals(-1,EquipmentSnapshot.empty().inventoryPrayerDoses);
        var observed=EquipmentSnapshot.empty().withPrayerDoses(17);
        assertEquals(17,observed.bank(Set.of()).inventoryPrayerDoses);
        assertEquals(17,observed.forgetBank().inventoryPrayerDoses);
        assertEquals(-1,observed.containers(Set.of(),Set.of()).inventoryPrayerDoses);
        assertTrue(Double.isNaN(PrayerSupply.gpPerHour(0,99,24,0,false)));
        assertEquals((99+4*5*31)/1600.0,PrayerSupplyCalls.hoursFromFull(99,24,15,false,5),1e-9);
    }
    @Test public void saleFeePerItemAndCapitalNotConsumption(){
        assertEquals(0,TrainingCashflow.geFee(49,false));
        assertEquals(1,TrainingCashflow.geFee(99,false));
        assertEquals(5_000_000,TrainingCashflow.geFee(1_000_000_000,false));
        assertEquals(0,TrainingCashflow.geFee(1_000_000_000,true));
        var result=TrainingCashflowCalls.project(1_000_000,100_000,50_000,10_000_000,
            TrainingCashflow.parseSales("9000000\n1000000!"));
        assertEquals(10,result.hours,0);
        assertEquals(500_000,result.consumption,0);
        assertEquals(180_000,result.fees);
        assertEquals(10_500_000,result.grossCash,0);
        assertEquals(680_000,result.netCash,0);
        assertEquals(10_000_000,result.capital);
        var prepaid=TrainingCashflow.project(1_000_000,100_000,50_000,10_000_000,List.of(),100_000);
        assertEquals(500_000,prepaid.consumption,0);
        assertEquals(10_400_000,prepaid.remainingCash,0);
        assertEquals(10_000_000,TrainingCashflow.project(1_000_000,100_000,50_000,10_000_000,List.of(),900_000).remainingCash,0);
        assertTrue(Double.isNaN(TrainingCashflowCalls.project(100,10,Double.NaN,0,List.of()).netCash));
        assertThrows(IllegalArgumentException.class,()->TrainingCashflow.parseSales("100m"));
    }
    @Test public void quantityLimitIsSeparateFromCost(){
        assertEquals(2,TrainingCashflow.attackHours(2400,4,.8),1e-9);
        assertEquals(2,TrainingCashflow.firstKnownLimit(2,4),0);
        assertEquals(4,TrainingCashflow.firstKnownLimit(Double.NaN,4),0);
        assertTrue(Double.isNaN(TrainingCashflow.attackHours(-1,4,1)));
        assertTrue(Double.isNaN(TrainingCashflow.firstKnownLimit(Double.NaN,Double.NaN)));
        assertTrue(Double.isNaN(TrainingCashflow.firstKnownLimit(Double.POSITIVE_INFINITY,Double.NaN)));
    }
}
