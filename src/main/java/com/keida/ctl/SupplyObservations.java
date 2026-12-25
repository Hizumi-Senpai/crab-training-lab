package com.keida.ctl;

import java.util.*;

/** Source-separated, ephemeral quantities. Bank scan is not a live balance
 * once closed; never add it to carried quantities automatically. */
final class SupplyObservations {
    static final SupplyObservations EMPTY=new SupplyObservations(Map.of(),false,Map.of(),false,Map.of(),false,0);
    final Map<Integer,Long> pouch,quiver,bank;
    final boolean pouchKnown,quiverKnown;
    final long bankTime;
    private SupplyObservations(Map<Integer,Long> pouch,boolean pouchKnown,Map<Integer,Long> quiver,boolean quiverKnown,
                               Map<Integer,Long> bank,boolean bankKnown,long bankTime){
        this.pouch=Map.copyOf(pouch);this.pouchKnown=pouchKnown;this.quiver=Map.copyOf(quiver);this.quiverKnown=quiverKnown;
        this.bank=Map.copyOf(bank);this.bankTime=bankKnown?bankTime:0;
    }
    SupplyObservations live(Map<Integer,Long> pouch,boolean pouchKnown,Map<Integer,Long> quiver,boolean quiverKnown){
        return new SupplyObservations(pouch,pouchKnown,quiver,quiverKnown,bank,bankTime>0,bankTime);
    }
    SupplyObservations bank(Map<Integer,Long> stock,long time){
        return new SupplyObservations(pouch,pouchKnown,quiver,quiverKnown,stock,true,time);
    }
    SupplyObservations forgetBank(){
        return new SupplyObservations(pouch,pouchKnown,quiver,quiverKnown,Map.of(),false,0);
    }
    boolean sameLive(SupplyObservations other){
        return pouchKnown==other.pouchKnown&&quiverKnown==other.quiverKnown&&pouch.equals(other.pouch)&&quiver.equals(other.quiver);
    }
    long pouchCount(int id){return pouchKnown?pouch.getOrDefault(id,0L):-1;}
    long quiverCount(int id){return quiverKnown?quiver.getOrDefault(id,0L):-1;}
    long bankCount(int id){return bankTime>0?bank.getOrDefault(id,0L):-1;}
    static Map<Integer,Long> runeCounts(int[] types,int[] amounts,java.util.function.IntUnaryOperator decode){
        if(types.length!=amounts.length)throw new IllegalArgumentException("pouch slots");
        var out=new HashMap<Integer,Long>();
        for(int i=0;i<types.length;i++)if(types[i]>0&&amounts[i]>0){
            int id=decode.applyAsInt(types[i]);if(id>0)out.merge(id,(long)amounts[i],Long::sum);
        }
        return Map.copyOf(out);
    }
}
