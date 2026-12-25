package com.keida.ctl;

/** Sustained selected offensive prayers only, no flicking, regeneration or protection prayer. */
final class PrayerSustain {
    private PrayerSustain(){}
    static int meleeDrain(CrabOptimizer.Boost boost){
        if(boost.strength>=1.23)return 24; // Piety, Zeal
        if(boost.strength==1.18)return 12; // Chivalry (Summer Sweep-Up)
        return effect(boost.accuracy)+effect(boost.strength);
    }
    static int effect(double multiplier){
        return multiplier>=1.15?12:multiplier>=1.10?6:multiplier>=1.05?1:0;
    }
    static double pointsPerHour(int drain,int bonus){
        if(drain<0||60+2L*bonus<=0)return Double.NaN;
        return 6000.0*drain/(60+2.0*bonus);
    }
    static double minutes(int points,int drain,int bonus){
        if(points<0)return Double.NaN;
        double rate=pointsPerHour(drain,bonus);
        return rate==0?Double.POSITIVE_INFINITY:60*points/rate;
    }
    static String describe(int points,int drain,int bonus){
        if(drain==0)return "Prayer off";
        return String.format(java.util.Locale.US,"Prayer +%d · %.1f min from full (%d) · %.1f pts/hr",bonus,minutes(points,drain,bonus),points,pointsPerHour(drain,bonus));
    }
}
