package com.keida.ctl;

import java.util.Set;

/** Ideal continuous prayer, full base-level points at start, no overheal,
 * regeneration, flicking, travel, or prayer activation delay. */
final class PrayerSupply {
    private static final Set<Integer> BOOSTERS=Set.of(9759,9760,13342,13202,25252,26764);
    private PrayerSupply(){}
    static boolean equippedBoost(int id){return BOOSTERS.contains(id);}
    static boolean inventoryBoost(Set<Integer> ids){
        return ids.contains(6714)||ids.contains(9759)||ids.contains(9760)||ids.contains(13342)||ids.contains(13280);
    }
    static int pointsPerDose(int level,boolean boost){
        if(level<1||level>99)throw new IllegalArgumentException("base Prayer level");
        return 7+level*(boost?27:25)/100;
    }
    static double dosesPerHour(int level,int drain,int bonus,boolean boost){
        if(drain==0)return 0;
        if(level<1||level>99)return Double.NaN;
        return PrayerSustain.pointsPerHour(drain,bonus)/Math.min(level,pointsPerDose(level,boost));
    }
    static double gpPerHour(long price,int level,int drain,int bonus,boolean boost){
        return TrainingUpkeep.doses(price,dosesPerHour(level,drain,bonus,boost));
    }
    static double hoursFromFull(int level,int drain,int bonus,boolean boost,long bottles){
        if(bottles<0||level<1||level>99)return Double.NaN;
        return hoursFromFullDoses(level,drain,bonus,boost,4.0*bottles);
    }
    static double hoursFromFullDoses(int level,int drain,int bonus,boolean boost,double doses){
        if(doses<0||level<1||level>99||!Double.isFinite(doses))return Double.NaN;
        double rate=PrayerSustain.pointsPerHour(drain,bonus);
        return rate==0?Double.POSITIVE_INFINITY:(level+doses*Math.min(level,pointsPerDose(level,boost)))/rate;
    }
    static int doseCount(int id){
        switch(id){case 2434:return 4;case 139:return 3;case 141:return 2;case 143:return 1;default:return 0;}
    }
    static int styleDrain(boolean range,com.bestdps.calc.PrayerBonuses prayers){
        double mult=range?prayers.getRangedAccuracy():prayers.getMagicAccuracy();
        return mult>=1.20?24:PrayerSustain.effect(mult);
    }
}
