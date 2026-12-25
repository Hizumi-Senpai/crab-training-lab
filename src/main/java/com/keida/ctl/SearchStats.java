package com.keida.ctl;

/** Optional per-call counters for the offline benchmark. Never shared or persisted. */
final class SearchStats {
    long candidatesNs, expandNs, pruneNs, scoreNs;
    long builds, hits, expanded, retained, peak, attempts, accepted, bounded, compact;
    @Override public String toString() {
        return "candidates_ms="+candidatesNs/1e6+" expand_ms="+expandNs/1e6+
            " prune_ms="+pruneNs/1e6+" scoring_loops_ms="+scoreNs/1e6+
            " builds="+builds+" hits="+hits+" expanded="+expanded+
            " retained_sum="+retained+" peak_batch="+peak+" attempts="+attempts+" legal="+accepted+" bounded="+bounded+" compact="+compact;
    }
}
