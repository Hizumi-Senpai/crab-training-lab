package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;
import static com.keida.ctl.ProgressionCatalog.*;

/** Shorter forms of ProgressionCatalog calls, used only by tests. */
final class ProgressionCatalogCalls {
    private ProgressionCatalogCalls(){}
    static Result style(GearCatalog.Levels base,boolean range,int target,Set<Integer> owned,
                        Map<Integer,ProgressionSearch.Quote> quotes,Set<Integer> direct,long capital,long limit,
                        boolean potion,PrayerBonuses prayers,double uptime,Map<Integer,Long> prices,
                        int selectedAmmo,Spell selectedSpell,double extraGp){
        return ProgressionCatalog.style(base,range,target,owned,quotes,direct,capital,limit,potion,prayers,uptime,prices,selectedAmmo,selectedSpell,
            extraGp,ProgressionCandidates.PrayerScenario.NONE,true);
    }
    static Result melee(GearCatalog.Levels base,TrainingMath.Skill skill,int target,List<CrabOptimizer.Gear> pool,
                         Set<Integer> owned,Map<Integer,ProgressionSearch.Quote> quotes,Set<Integer> direct,long capital,long limit,
                         boolean shared,double uptime,CrabOptimizer.Boost boost,boolean divine,double potionDoses,double extraGp){
        return ProgressionCatalog.melee(base,skill,target,pool,owned,quotes,direct,capital,limit,shared,uptime,boost,divine,potionDoses,extraGp,ProgressionCandidates.PrayerScenario.NONE,true);
    }
}
