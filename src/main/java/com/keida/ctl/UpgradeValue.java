package com.keida.ctl;
import java.util.*;

/** Cheapest cost per hour saved on the modeled full-kit cost/rate frontier. */
final class UpgradeValue {
    static Optional<BudgetOptimizer.Plan> best(List<BudgetOptimizer.Plan> plans,double baseline,long left){
        if(left<=0||baseline<=0)return Optional.empty();
        return plans.stream().filter(p->p.cost>0&&p.result.xp>baseline+1e-7)
            .filter(p->Double.isFinite(cost(p,baseline,left)))
            .min(Comparator.comparingDouble((BudgetOptimizer.Plan p)->cost(p,baseline,left)).thenComparingLong(p->p.cost));
    }
    static double cost(BudgetOptimizer.Plan p,double baseline,long left){
        return TrainingMath.gpPerHourSaved(p.cost,TrainingMath.hoursSaved(left,baseline,p.result.xp));
    }
}
