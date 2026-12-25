package com.keida.ctl;

import java.util.*;
import static com.keida.ctl.TrainingMath.*;
import static com.keida.ctl.TrainingMethods.*;

/** Shorter forms of TrainingMethods calls, used only by tests. */
final class TrainingMethodsCalls {
    private TrainingMethodsCalls(){}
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
}
