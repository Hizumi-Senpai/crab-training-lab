package com.keida.ctl;

import java.util.*;
import static com.keida.ctl.TrainingMath.*;

/** The Gemstone Crab guide and its XP multiplier.
 * Realization is a user-set scenario, combining downtime and overkill. */
final class TrainingMethods {
    enum Access { AVAILABLE, LOCKED, UNKNOWN }
    enum Method {
        GEM("Gemstone Crab",.875,90,"Children of the Sun","Varlamore: Tal Teklan / Kastori",
            Text.of("take-varlamore-route"),
            Text.of("melee-loadout-food"),
            "Gemstone_Crab/Strategies");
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
        for(var m:Method.values())map.put(m, Access.UNKNOWN);
        return map;
    }
    private TrainingMethods(){}
}
