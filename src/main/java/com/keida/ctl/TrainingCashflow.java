package com.keida.ctl;

import java.util.*;

/** Explicit hypothetical liquidation and supply scenario, not market prediction.
 * Starting charges included in quoted acquisition are not independently credited
 * here: the recurring GP/hr model uses replacement consumption. */
final class TrainingCashflow {
    private TrainingCashflow(){}
    static long geFee(long sale,boolean exempt){
        if(sale<0)throw new IllegalArgumentException("negative sale price");
        return exempt?0:Math.min(5_000_000L,sale/50);
    }
    static final class Sale {
        final long price;final boolean exempt;
        Sale(long price,boolean exempt){if(price<0)throw new IllegalArgumentException("negative sale price");this.price=price;this.exempt=exempt;}
    }
    static final class Result {
        final double hours,consumption,grossCash,netCash,prepaidCredit,remainingCash,remainingNetCash;
        final long capital,resale,fees;
        Result(double hours,double consumption,long capital,long resale,long fees,long prepaid){
            this.hours=hours;this.consumption=consumption;this.capital=capital;this.resale=resale;this.fees=fees;
            grossCash=capital+consumption;netCash=grossCash-resale+fees;
            prepaidCredit=Math.min(consumption,prepaid);remainingCash=grossCash-prepaidCredit;remainingNetCash=netCash-prepaidCredit;
        }
    }
    static Result project(long xpLeft,double xp,double upkeep,long capital,List<Sale> sales){
        return project(xpLeft,xp,upkeep,capital,sales,0);
    }
    static Result project(long xpLeft,double xp,double upkeep,long capital,List<Sale> sales,long prepaid){
        if(prepaid<0)throw new IllegalArgumentException("negative prepaid credit");
        if(xpLeft<0||capital<0||capital==Long.MAX_VALUE)throw new IllegalArgumentException("unknown or negative capital/XP");
        long resale=0,fees=0;
        for(var s:sales){resale=Math.addExact(resale,s.price);fees=Math.addExact(fees,geFee(s.price,s.exempt));}
        double hours=xpLeft==0?0:Double.isFinite(xp)&&xp>0?xpLeft/xp:Double.NaN;
        return new Result(hours,TrainingEconomics.consumption(xpLeft,xp,upkeep),capital,resale,fees,prepaid);
    }
    static double attackHours(long attacks,double ticks,double uptime){
        if(attacks<0||!Double.isFinite(ticks)||ticks<=0||!Double.isFinite(uptime)||uptime<0||uptime>1)return Double.NaN;
        if(uptime==0)return Double.POSITIVE_INFINITY;
        return attacks/TrainingUpkeep.attacks(ticks,uptime);
    }
    static double firstKnownLimit(double prayerHours,double attackHours){
        if(Double.isNaN(prayerHours))return Double.isInfinite(attackHours)?Double.NaN:attackHours;
        if(Double.isNaN(attackHours))return Double.isInfinite(prayerHours)?Double.NaN:prayerHours;
        return Math.min(prayerHours,attackHours);
    }
    /** One row per individual taxable/exempt item; no aggregate-tax shortcut. */
    static List<Sale> parseSales(String text){
        var out=new ArrayList<Sale>();
        for(var line:text.split("\\R")){
            String value=line.strip();
            if(value.isEmpty())continue;
            boolean exempt=value.endsWith("!");
            if(exempt)value=value.substring(0,value.length()-1).strip();
            if(!value.matches("[0-9]+"))throw new IllegalArgumentException("Enter one nonnegative whole GP price per line; ! marks a confirmed exempt item.");
            out.add(new Sale(Long.parseLong(value),exempt));
        }
        return List.copyOf(out);
    }
}
