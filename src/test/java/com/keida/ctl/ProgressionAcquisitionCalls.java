package com.keida.ctl;

import java.util.*;
import static com.keida.ctl.ProgressionAcquisition.*;

/** Shorter forms of ProgressionAcquisition calls, used only by tests. */
final class ProgressionAcquisitionCalls {
    private ProgressionAcquisitionCalls(){}
    static ProgressionSearch.Quote staff(int id,Map<Integer,Long> raw,GearCatalog.Levels lv,boolean resale){
        return ProgressionAcquisition.staff(id,raw,lv,resale,Set.of());
    }
}
