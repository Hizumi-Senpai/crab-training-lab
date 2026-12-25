package com.keida.ctl;

import static com.keida.ctl.BudgetScale.*;

/** Shorter forms of BudgetScale calls, used only by tests. */
final class BudgetScaleCalls {
    private BudgetScaleCalls(){}
    static int floorIndex(long gp){
        if(gp==UNLIMITED)return last();
        return (int)Math.max(0,Math.min(MAX_FINITE,gp)/STEP);
    }
}
