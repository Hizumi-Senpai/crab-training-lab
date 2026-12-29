package com.keida.ctl;

import java.util.*;

/** What the shown kit uses up, for any training style. Unknown costs stay NaN, never free. */
final class Upkeep {
    static final int PRAYER_POTION=2434;
    /** One thing to have ready. id is 0 for charges that go inside an item. */
    static final class Need {
        final int id;final String name;final double count;
        Need(int id,String name,double count){this.id=id;this.name=name;this.count=count;}
        boolean potion(){return name.endsWith("(4)");}
    }
    final ResourceLedger ledger;
    /** GP per hour for everything but prayer. */
    final double gear;
    final int points,drain,bonus;
    final boolean boost;
    private final Map<Integer,Long> prices;
    /** Prayer doses per hour chosen by the player, or 0 to work them out. */
    private final double chosenDoses;

    Upkeep(ResourceLedger ledger,double gear,Map<Integer,Long> prices,int points,int drain,int bonus,boolean boost,double chosenDoses){
        this.ledger=ledger;this.gear=gear;this.prices=prices;this.points=points;this.drain=drain;this.bonus=bonus;this.boost=boost;this.chosenDoses=chosenDoses;
    }
    double doses(){return chosenDoses>0?chosenDoses:PrayerSupply.dosesPerHour(points,drain,bonus,boost);}
    double prayer(){return TrainingUpkeep.doses(prices.getOrDefault(PRAYER_POTION,0L),doses());}
    double total(){return gear+prayer();}
    /** What to have for this long, starting with full prayer points. */
    List<Need> needs(double hours){
        var out=new ArrayList<Need>();
        double doses=chosenDoses>0?chosenDoses*hours:drain==0?0:points<1?Double.NaN:
            Math.max(0,PrayerSustain.pointsPerHour(drain,bonus)*hours-points)/Math.min(points,PrayerSupply.pointsPerDose(points,boost));
        for(var line:ledger.lines())if(line.potion())out.add(new Need(line.itemId,line.label,Math.ceil(line.rate*hours-1e-9)));
        if(doses!=0)out.add(new Need(PRAYER_POTION,"Prayer potion(4)",Math.ceil(doses/4-1e-9)));
        for(var line:ledger.lines())if(line.physical&&!line.loaded&&!line.potion())out.add(new Need(line.itemId,line.label,roundUp(line.rate*hours)));
        for(var line:ledger.lines())if(!line.physical)out.add(new Need(0,line.label,roundUp(line.rate*hours)));
        return out;
    }
    /** Amounts are averages, so leave a little room and a number that is easy to withdraw. */
    static double roundUp(double amount){
        double step=amount<=20?1:amount<=200?10:amount<=2_000?50:amount<=20_000?100:1_000;
        return Math.ceil(amount/step-1e-9)*step;
    }
    /** The cost of each part, for the More tools section and the tooltip. */
    String breakdown(double toGoal){
        var b=new StringBuilder("<html><b>Upkeep: ").append(perHour(total())).append("</b>");
        double known=0;
        for(var line:ledger.lines())if(line.physical){
            double cost=line.rate*OtherStyleOptimizer.price(prices,line.itemId);known+=cost;
            b.append("<br>• ").append(line.label).append(": ").append(Double.isFinite(cost)?number(cost):"price unavailable");
        }
        if(gear-known>.5)b.append("<br>• Repairs and fees: ").append(number(gear-known));
        if(drain>0||chosenDoses>0)b.append("<br>• Prayer potions: ").append(Double.isFinite(prayer())?number(prayer()):"price unavailable")
            .append("<br>").append(PrayerSustain.describe(points,drain,bonus))
            .append(String.format(Locale.US,"<br>Prayer doses/hr: %s",Double.isFinite(doses())?String.format(Locale.US,"%.1f",doses()):"unknown"));
        if(Double.isFinite(toGoal)&&toGoal>0)b.append("<br>To your goal: ").append(number(toGoal)).append(" GP");
        return b.append("</html>").toString();
    }
    /** What another choice does to the running cost, or nothing if it makes no difference. ammo always gets a line, since that's what it's picked by. */
    static String compare(double before,double after,double xp,boolean ammo){
        if(!Double.isFinite(after))return ammo?"Price missing":"";
        double more=after-before;boolean same=Math.abs(more)<.5;
        if(same&&!ammo)return "";
        return (Double.isFinite(more)?same?"Same cost<br>":"<font color="+(more<0?"#8fd397>-":"#d98585>+")+BudgetScale.compact(Math.abs(more))+" GP/hr</font><br>":"")
            +BudgetScale.compact(after)+" GP/hr"+(xp>0?String.format(Locale.US," · %.2f GP/XP",after/xp):"");
    }
    static boolean cheaper(double before,double after){return after<before-.5;}
    static String perHour(double gp){return Double.isFinite(gp)?number(gp)+" GP/hr":"Price unavailable";}
    private static String number(double n){return String.format(Locale.US,"%,.0f",n);}
}
