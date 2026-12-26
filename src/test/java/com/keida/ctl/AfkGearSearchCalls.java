package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;
import static com.keida.ctl.AfkGearSearch.*;

/** Shorter forms of AfkGearSearch calls, used only by tests. */
final class AfkGearSearchCalls {
    private AfkGearSearchCalls(){}
    static Result melee(List<CrabOptimizer.Gear> pool,Set<Integer> owned,GearCatalog.Levels lv,TrainingMath.Skill skill,
                        boolean shared,CrabOptimizer.Boost boost,boolean divine,double doses,
                        AfkTraining.Inputs input,double target,long limit){
        return AfkGearSearch.melee(pool,owned,lv,skill,shared,boost,divine,doses,input,target,limit,List.of(),0,true);
    }
    static Result style(Set<Integer> owned,GearCatalog.Levels lv,boolean range,boolean potion,PrayerBonuses prayers,
                        Map<Integer,Long> prices,int selectedAmmo,Spell selectedSpell,
                        AfkTraining.Inputs input,double target,long limit){
        return AfkGearSearch.style(owned,lv,range,potion,prayers,prices,selectedAmmo,selectedSpell,input,target,limit,Map.of(),0,true);
    }
}
