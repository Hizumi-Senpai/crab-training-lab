package com.keida.ctl;

import java.util.*;
import com.bestdps.data.Tables;
import com.bestdps.calc.DpsCalculator;
import com.bestdps.calc.RollMath;
import java.util.concurrent.CancellationException;
import static com.keida.ctl.GearCatalog.*;
import static com.keida.ctl.BudgetOptimizer.*;

/** Shorter forms of BudgetOptimizer calls, used only by tests. */
final class BudgetOptimizerCalls {
    private BudgetOptimizerCalls(){}
    static List<Plan> optimize(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget) {
        return BudgetOptimizer.detailed(owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,false).frontier;
    }
    static SearchResult detailed(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget){return BudgetOptimizer.detailed(owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,false);}
    static List<Plan> byWeapon(List<CrabOptimizer.Gear> owned,Set<Integer> ownedIds,List<UpgradePlanner.Quote> quotes,
            Levels levels,TrainingMath.Skill skill,boolean shared,double uptime,CrabOptimizer.Boost boost,long budget){return BudgetOptimizer.byWeapon(owned,ownedIds,quotes,levels,skill,shared,uptime,boost,budget,false);}
}
