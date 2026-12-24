package com.keida.ctl;

final class BudgetScale {
    static final long UNLIMITED=Long.MAX_VALUE;
    static final long STEP=50_000_000L;
    static final long MAX_FINITE=1_000_000_000L;
    static int last(){return (int)(MAX_FINITE/STEP)+1;}
    static long at(int index){
        if(index<0||index>last())throw new IllegalArgumentException("budget slider index");
        return index==last()?UNLIMITED:index*STEP;
    }
    static int floorIndex(long gp){
        if(gp==UNLIMITED)return last();
        return (int)Math.max(0,Math.min(MAX_FINITE,gp)/STEP);
    }
    // Positive custom budgets must never share the Owned / Free position.
    // The exact GP field and label remain authoritative between slider steps.
    static int position(long gp){
        if(gp==UNLIMITED)return last();
        if(gp<=0)return 0;
        long bounded=Math.min(MAX_FINITE,gp);
        return (int)((bounded+STEP-1)/STEP);
    }
    static String label(long gp){
        if(gp==0)return "Owned / Free";
        if(gp==UNLIMITED)return "No budget limit";
        return String.format(java.util.Locale.US,"%,d GP",gp);
    }
    private BudgetScale(){}
}
