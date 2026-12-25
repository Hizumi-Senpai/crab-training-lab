package com.keida.ctl;

import java.util.Set;
import static com.keida.ctl.PrayerSupply.*;

/** Shorter forms of PrayerSupply calls, used only by tests. */
final class PrayerSupplyCalls {
    private PrayerSupplyCalls(){}
    static double hoursFromFull(int level,int drain,int bonus,boolean boost,long bottles){
        if(bottles<0||level<1||level>99)return Double.NaN;
        return hoursFromFullDoses(level,drain,bonus,boost,4.0*bottles);
    }
}
