package com.keida.ctl;

import java.util.*;

/** Reviewed fixed physical inputs per cast/attack, independent of how
 * a caller accounts for starter capital, ready charges or expected upkeep.
 * Activation deposits, alternate recipes and fractional batch costs
 * deliberately remain in their accounting owners.
 */
enum ChargeRecipes {
    SEAS(10,560,1,562,1,554,5),
    SWAMP(0,560,1,562,1,554,5,12934,1),
    SANG(0,565,2),
    SHADOW(0,566,2,562,5),
    WARPED(0,562,2,557,5),
    ZORYA(0,9075,3,561,2),
    ETHER(0,21820,1),
    SUNFIRE(0,28924,1),
    PIPE_SCALE(0,12934,1),
    WEB(0,27616,1);

    final int gp;
    final Map<Integer,Integer> units;
    final Map<Integer,Double> quantities;
    private final int[] pairs;
    ChargeRecipes(int gp,int... pairs){
        this.gp=gp;this.pairs=pairs;
        var ints=new HashMap<Integer,Integer>();
        var doubles=new HashMap<Integer,Double>();
        for(int i=0;i<pairs.length;i+=2){
            ints.put(pairs[i],pairs[i+1]);doubles.put(pairs[i],(double)pairs[i+1]);
        }
        units=Map.copyOf(ints);quantities=Map.copyOf(doubles);
    }
    // Recurring powered-staff scope remains narrower than the prepaid
    // pool's supported identities. Do not infer readiness from a recipe.
    static ChargeRecipes powered(int id){
        switch(id){
            case 11905:case 11907:case 22288:case 33326:case 33323:case 33322:return SEAS;
            case 12899:case 22292:case 33318:case 33314:return SWAMP;
            case 22323:case 25731:return SANG;
            case 27275:return SHADOW;
            case 28585:return WARPED;
            case 34725:return ZORYA;
            case 22555:case 27665:return ETHER;
            default:return null;
        }
    }
    static ChargeRecipes fixed(int id){
        var staff=powered(id);
        if(staff!=null)return staff;
        switch(id){
            case 22550:case 27655:case 22545:case 27660:case 27788:case 27679:return ETHER;
            case 27610:case 30434:return WEB;
            case 28922:return SUNFIRE;
            case 12926:return PIPE_SCALE;
            default:return null;
        }
    }
    void emit(TrainingResources.Sink out,double attacks){
        // Preserve the original resource order and floating arithmetic;
        // immutable lookup tables avoid per-cast varargs allocations.
        for(int i=0;i<pairs.length;i+=2)
            out.item(pairs[i],TrainingResources.runeName(pairs[i]),attacks*pairs[i+1]);
        if(gp>0)out.gp(attacks*gp).caveat("Trident also requires 10 GP per cast.");
    }
}
