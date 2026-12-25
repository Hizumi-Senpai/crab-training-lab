package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.ProgressionCandidates.*;

/** Shorter forms of ProgressionCandidates calls, used only by tests. */
final class ProgressionCandidatesCalls {
    private ProgressionCandidatesCalls(){}
    static ProgressionSearch.Kit style(String id,Map<GearSlot,Item> kit,Spell spell,RangedStance stance,
            GearCatalog.Levels base,boolean range,boolean potion,PrayerBonuses prayers,double uptime,
            Map<Integer,Long> prices,Set<Integer> directPurchaseIds,double extraGp){
        return ProgressionCandidates.style(id,kit,spell,stance,base,range,potion,prayers,uptime,prices,directPurchaseIds,extraGp,PrayerScenario.NONE);
    }
    static ProgressionSearch.Kit melee(String id,List<CrabOptimizer.Gear> kit,GearCatalog.Style stance,
            GearCatalog.Levels base,TrainingMath.Skill skill,double uptime,CrabOptimizer.Boost boost,
            Set<Integer> directPurchaseIds,boolean divine,double potionDoses,double extraGp){
        return ProgressionCandidates.melee(id,kit,stance,base,skill,uptime,boost,directPurchaseIds,divine,potionDoses,extraGp,PrayerScenario.NONE);
    }
}
