package com.keida.ctl;

import java.util.*;
import static com.keida.ctl.TrainingMath.*;

/** Initial locations share the exact same modeled melee defence roll.
 * Realization is a user-set scenario, combining downtime and overkill. */
final class TrainingMethods {
    enum Access { AVAILABLE, LOCKED, UNKNOWN }
    enum Method {
        GEM("Gemstone Crab",.875,90,"Children of the Sun","Varlamore: Tal Teklan / Kastori",
            Text.of("take-varlamore-route"),
            Text.of("melee-loadout-food"),
            "Gemstone_Crab/Strategies"),
        AMMONITE("Ammonite Crab",1,80,"Bone Voyage","Fossil Island beaches",
            Text.of("travel-fossil-island"),
            Text.of("melee-loadout-food-if"),
            "Ammonite_Crab"),
        SAND("Sand Crab",1,75,"None for Hosidius","Southern Hosidius coast",
            Text.of("travel-hosidius-choose"),
            "Melee loadout; food if needed; optional boosts.",
            "Sand_Crab"),
        ROCK("Rock Crab",1,70,"None for Rellekka coast","North of Rellekka",
            Text.of("travel-northern-rellekka"),
            "Melee loadout; food if needed; optional boosts.",
            "Rock_Crab");
        final String label,requirement,location,steps,supplies,wiki;
        final double xpMultiplier;final int defaultRealization;
        Method(String name,double xp,int r,String req,String loc,String instructions,String supplies,String wiki){
            label=name;xpMultiplier=xp;defaultRealization=r;requirement=req;location=loc;steps=instructions;this.supplies=supplies;this.wiki=wiki;
        }
        public String toString(){return label;}
        double rate(Skill skill,Stance stance,double dps,int realization){
            return xpPerHour(skill,stance,dps,xpMultiplier,realization/100.0);
        }
    }
    static Map<Method,Access> unknownAccess(){
        var map=new EnumMap<Method,Access>(Method.class);
        for(var m:Method.values())map.put(m, m==Method.SAND||m==Method.ROCK?Access.AVAILABLE:Access.UNKNOWN);
        return map;
    }
    static final class Projection {
        final Method method;final Access access;final double xp,hours;
        Projection(Method m,Access a,double xp,double h){method=m;access=a;this.xp=xp;hours=h;}
    }
    private TrainingMethods(){}
}
