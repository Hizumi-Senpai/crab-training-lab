package com.keida.ctl;

import java.util.*;
import static com.keida.ctl.TrainingCashflow.*;

/** Shorter forms of TrainingCashflow calls, used only by tests. */
final class TrainingCashflowCalls {
    private TrainingCashflowCalls(){}
    static Result project(long xpLeft,double xp,double upkeep,long capital,List<Sale> sales){
        return TrainingCashflow.project(xpLeft,xp,upkeep,capital,sales,0);
    }
}
