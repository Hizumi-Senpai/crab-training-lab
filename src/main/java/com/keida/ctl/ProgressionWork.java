package com.keida.ctl;

/** One search's shared work budget and stop state. Every enumerating
 * component charges visits here, so splitting responsibilities cannot
 * raise the caller's limit. Not thread-safe; belongs to a single worker. */
final class ProgressionWork {
    private final long limit;
    private long visited;
    private boolean exhausted,excludedUnknown;
    private String limitReason="work limit";
    ProgressionWork(long limit){this.limit=limit;}

    boolean visit(){
        OtherStyleOptimizer.checkCancelled();
        if(exhausted||visited==limit){exhausted=true;return false;}
        visited++;return true;
    }
    void stop(){exhausted=true;}
    void stop(String reason){exhausted=true;limitReason=reason;}
    /** A path was skipped for a missing price, stock or recipe; never treat it as free. */
    void unknown(){excludedUnknown=true;}
    long visited(){return visited;}
    long remaining(){return limit-visited;}
    boolean exhausted(){return exhausted;}
    boolean excludedUnknown(){return excludedUnknown;}
    String limitReason(){return limitReason;}
}
