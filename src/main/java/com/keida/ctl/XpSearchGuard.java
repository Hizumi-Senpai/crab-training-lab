package com.keida.ctl;

/** Per-query, fail-closed guard for interactive fixed-level XP frontiers.
 * Count visits before doing work, including bounded/skipped attack cases.
 * Resident limits count prefix records, not JVM bytes. No partial frontier
 * or cache entry is returned on exhaustion. Offline oracles may run uncapped.
 */
final class XpSearchGuard {
    static final long ATTACK_LIMIT=120_000_000L, EXPANSION_LIMIT=4_000_000L, SCORE_LIMIT=2_000_000L;
    static final int BATCH_LIMIT=250_000, RETAINED_LIMIT=500_000;
    private final long attackLimit,expansionLimit,scoreLimit;
    private final int batchLimit,retainedLimit;
    private long attacks,expansions,scores,retained;
    XpSearchGuard(){this(ATTACK_LIMIT,EXPANSION_LIMIT,SCORE_LIMIT,BATCH_LIMIT,RETAINED_LIMIT);}
    XpSearchGuard(long attackLimit,long expansionLimit,long scoreLimit,int batchLimit,int retainedLimit){
        if(attackLimit<1||expansionLimit<1||scoreLimit<1||batchLimit<1||retainedLimit<1)throw new IllegalArgumentException("invalid search guard");
        this.attackLimit=attackLimit;this.expansionLimit=expansionLimit;this.scoreLimit=scoreLimit;this.batchLimit=batchLimit;this.retainedLimit=retainedLimit;
    }
    static final class Limit extends RuntimeException {
        Limit(String reason){super(reason);}
    }
    void attacks(int count){if(count>attackLimit-attacks)throw new Limit("attack work limit");attacks+=count;}
    void expansion(){if(expansions==expansionLimit)throw new Limit("equipment work limit");expansions++;}
    void score(){if(scores==scoreLimit)throw new Limit("scoring work limit");scores++;}
    void batch(int size){if(size>batchLimit)throw new Limit("equipment batch limit");}
    void retain(int count){if(count>retainedLimit-retained)throw new Limit("retained equipment limit");retained+=count;}
}
