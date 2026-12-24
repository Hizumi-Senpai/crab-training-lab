package com.keida.ctl;

import java.util.*;
import static com.keida.ctl.TrainingMath.*;

/** Initial locations share the exact same modeled melee defence roll.
 * Realization is a user-set scenario, combining downtime and overkill. */
final class TrainingMethods {
    enum Access { AVAILABLE, LOCKED, UNKNOWN }
    enum Method {
        GEM("Gemstone Crab",.875,90,"Children of the Sun","Varlamore: Tal Teklan / Kastori",
            "Take a Varlamore route to the crab's current nest. Attack using your selected legal stance. When it burrows, use a nearby cave to follow it.",
            "Melee loadout; food if needed; optional boosts and gem sack.",
            "Gemstone_Crab/Strategies"),
        AMMONITE("Ammonite Crab",1,80,"Bone Voyage","Fossil Island beaches",
            "Travel to Fossil Island and find a free cluster. Stand near crabs and train. When they stop being aggressive, leave the area and return.",
            "Melee loadout; food if needed; optional boosts and space for fossils.",
            "Ammonite_Crab"),
        SAND("Sand Crab",1,75,"None for Hosidius","Southern Hosidius coast",
            "Travel to Hosidius, choose an unoccupied cluster, and train. Leave the area and return to reset aggression when needed.",
            "Melee loadout; food if needed; optional boosts.",
            "Sand_Crab"),
        ROCK("Rock Crab",1,70,"None for Rellekka coast","North of Rellekka",
            "Travel to the northern Rellekka coast. Stand near a cluster and train. Reset aggression by moving away and returning.",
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
    static List<Projection> compare(Skill skill,Stance stance,double dps,Map<Method,Integer> realization,Map<Method,Access> access,Long left){
        var result=new ArrayList<Projection>();
        for(var m:Method.values()){
            double rate=m.rate(skill,stance,dps,realization.getOrDefault(m,m.defaultRealization));
            result.add(new Projection(m,access.getOrDefault(m,Access.UNKNOWN),rate,left==null?Double.NaN:hours(left,rate)));
        }
        result.sort(Comparator.comparingInt((Projection p)->p.access==Access.AVAILABLE?0:p.access==Access.UNKNOWN?1:2)
            .thenComparing(Comparator.comparingDouble((Projection p)->p.xp).reversed()));
        return List.copyOf(result);
    }
    private TrainingMethods(){}
}
