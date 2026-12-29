package com.keida.ctl;

import java.util.*;
import java.math.BigInteger;
import com.keida.ctl.ProgressionSearch.*;
import com.keida.ctl.ProgressionStage.Settled;

/**
 * What happens to gear after a stage: which parts a recipe uses up and what's sold. Every possibility is offered; none
 * is chosen here.
 */
final class ProgressionInventory {
    interface Receiver {
        /** Called once per affordable outcome. May stop the shared work. */
        void accept(Transition transition,Set<Integer> owned,Set<Integer> sold,double proceeds,double cash);
    }
    /** Facts shared by all resale choices of one component choice. */
    static final class Transition {
        final ProgressionStage stage;final Settled settled;
        final double acquisition,hours;
        final Map<Integer,String> labels;
        private final Set<Integer> retained;
        private Transition(ProgressionStage stage,Settled settled,double acquisition,Set<Integer> consumed,Map<Integer,Set<Integer>> transformed){
            this.stage=stage;this.settled=settled;this.acquisition=acquisition;
            hours=stage.from.hours+stage.hours;
            retained=new HashSet<>(stage.from.owned);retained.removeAll(consumed);retained.addAll(stage.bought);
            labels=new TreeMap<>();
            for(int id:stage.bought){
                var q=stage.selected.get(id);
                if(transformed.containsKey(id))labels.put(id,q.baseId!=0?
                    "Transform owned base ("+q.baseId+"); load starter materials; base consumed":
                    "Consume owned components "+transformed.get(id)+"; purchase missing components; "+q.acquisitionLabel);
                else if(!q.acquisitionLabel.isEmpty())labels.put(id,q.acquisitionLabel);
            }
        }
        private double cash(double proceeds){return stage.from.cash+proceeds-acquisition-settled.spend;}
    }

    private final ProgressionWork work;
    private final Map<Integer,Quote> quotes;
    private final Set<Integer> fungibleSales;
    private final boolean allowSales,compressStages;
    private final int terminalLevel,stateLimit;
    private final Receiver receiver;

    /** terminalLevel is the last level of a fastest-only search, otherwise -1. */
    ProgressionInventory(ProgressionWork work,Map<Integer,Quote> quotes,Set<Integer> fungibleSales,boolean allowSales,
                         boolean compressStages,int terminalLevel,int stateLimit,Receiver receiver){
        this.work=work;this.quotes=quotes;this.fungibleSales=Set.copyOf(fungibleSales);this.allowSales=allowSales;
        this.compressStages=compressStages;this.terminalLevel=terminalLevel;this.stateLimit=stateLimit;this.receiver=receiver;
    }

    /** Gear that no kit, recipe or charge ever needs can be sold in any order, so equal prices are counted together. */
    static Set<Integer> fungibleSales(List<Kit> kits,Map<Integer,Quote> quotes,Route initial){
        var unused=new HashSet<>(initial.owned);
        for(var kit:kits)unused.removeAll(kit.gear);
        for(var q:quotes.values())unused.removeAll(q.allComponentIds());
        for(int key:initial.loaded.keySet())unused.remove(PrepaidCharges.owner(key));
        unused.removeIf(id->!quotes.containsKey(id)||quotes.get(id).netSale<0);
        // The most that sales can ever bring in, counting things bought later.
        long allProceeds=0;
        for(var q:quotes.values())if(q.netSale>=0){
            if(q.netSale>(1L<<53)-allProceeds)return Set.of();
            allProceeds+=q.netSale;
        }
        return Set.copyOf(unused);
    }

    /** A part is used or kept, never both, and never used twice. */
    void expand(ProgressionStage stage,Settled settled){
        var owned=stage.from.owned;
        var transforms=new ArrayList<Map.Entry<Integer,Integer>>();
        for(int id:stage.bought)
            for(int component:new TreeSet<>(stage.selected.get(id).componentCredits.keySet()))
                if(owned.contains(component)&&!stage.kit.gear.contains(component))transforms.add(Map.entry(id,component));
        for(BigInteger mask=BigInteger.ZERO;mask.bitLength()<=transforms.size();mask=mask.add(BigInteger.ONE)){
            if(mask.signum()!=0&&!work.visit())break;
            var consumed=new HashSet<Integer>();var transformed=new TreeMap<Integer,Set<Integer>>();
            for(var e:stage.selected.entrySet())if(!e.getValue().requiredComponents.isEmpty()){
                consumed.addAll(e.getValue().requiredComponents);
                transformed.put(e.getKey(),new TreeSet<>(e.getValue().requiredComponents));
            }
            double acquisition=settled.acquisition;boolean valid=true;
            for(int j=0;j<transforms.size();j++)if(mask.testBit(j)){
                int id=transforms.get(j).getKey(),component=transforms.get(j).getValue();
                if(!consumed.add(component)){valid=false;break;}
                acquisition-=stage.selected.get(id).componentCredits.get(component);
                transformed.computeIfAbsent(id,k->new TreeSet<>()).add(component);
            }
            if(!valid)continue;
            var sellable=sellable(stage,consumed);
            // Added in the same order as in settlement, so nothing is lost to rounding.
            if(stage.from.cash+proceeds(sellable)-acquisition-settled.spend<0)continue;
            sell(new Transition(stage,settled,acquisition,consumed,transformed),sellable);
            if(work.exhausted())break;
        }
    }
    private List<Integer> sellable(ProgressionStage stage,Set<Integer> consumed){
        var out=new ArrayList<Integer>();
        if(allowSales)for(int id:new TreeSet<>(stage.from.owned)){
            var q=quotes.get(id);
            if(!stage.kit.gear.contains(id)&&!consumed.contains(id)&&q!=null&&q.netSale>=0&&
                !(q.netSale==0&&fungibleSales.contains(id)))out.add(id);
        }
        return out;
    }
    private double proceeds(Collection<Integer> ids){
        double sum=0;for(int id:ids)sum+=quotes.get(id).netSale;return sum;
    }

    /** Tries every set of things to sell. Keeping an item can save buying it back. */
    private void sell(Transition t,List<Integer> sellable){
        if(t.stage.level==terminalLevel&&sellForFinish(t,sellable))return;
        var space=new SaleSpace(sellable);
        if(compressStages&&t.stage.level!=terminalLevel&&!space.grouped&&provesStateLimit(t,sellable,space.count)){
            if(work.visit())work.stop("resident route-state limit");
            return;
        }
        boolean needsSales=compressStages&&t.cash(0)<0;
        for(BigInteger ordinal=BigInteger.ZERO;ordinal.compareTo(space.count)<0;){
            if(!work.visit())return;
            if(needsSales){
                var skip=space.skip(ordinal,t);
                if(skip.signum()>0){ordinal=ordinal.add(skip);continue;}
            }
            var sold=space.sold(ordinal);
            ordinal=ordinal.add(BigInteger.ONE);
            offer(t,sold);
            if(work.exhausted())return;
        }
    }
    /** At the last stage nothing has to be kept, so sell everything worth something. */
    private boolean sellForFinish(Transition t,List<Integer> sellable){
        var sold=new TreeSet<Integer>();
        for(int id:sellable)if(quotes.get(id).netSale>0)sold.add(id);
        if(!Double.isFinite(t.cash(proceeds(sold))))return false;
        if(work.visit())offer(t,sold);
        return true;
    }
    private void offer(Transition t,Set<Integer> sold){
        double proceeds=proceeds(sold),cash=t.cash(proceeds);
        if(!Double.isFinite(cash)||cash<0)return;
        var owned=new HashSet<>(t.retained);owned.removeAll(sold);
        receiver.accept(t,owned,sold,proceeds,cash);
    }
    /**
     * Checks early whether the limit is certain to be hit: if the best few sales pay for the stage, every combination of
     * the others gives another set of gear to remember.
     */
    private boolean provesStateLimit(Transition t,List<Integer> sellable,BigInteger count){
        if(count.compareTo(BigInteger.valueOf(stateLimit))<=0||work.remaining()<=stateLimit)return false;
        int freeBits=Integer.SIZE-Integer.numberOfLeadingZeros(stateLimit);
        int fixed=sellable.size()-freeBits;
        var richest=new ArrayList<>(sellable);
        richest.sort(Comparator.comparingLong((Integer id)->quotes.get(id).netSale).reversed().thenComparingInt(Integer::intValue));
        var mandatory=new HashSet<>(richest.subList(0,fixed));
        double minimum=0;
        for(int id:sellable)if(mandatory.contains(id))minimum+=quotes.get(id).netSale;
        double least=t.cash(minimum),most=t.cash(proceeds(sellable));
        return least>=0&&Double.isFinite(least)&&Double.isFinite(most);
    }

    /**
     * Goes through the sets of things to sell in a fixed order. Items with equal prices that are never needed again
     * count as one digit.
     */
    private final class SaleSpace {
        final List<List<Integer>> groups;
        final BigInteger count;
        final boolean grouped;
        SaleSpace(List<Integer> ids){
            var out=new ArrayList<List<Integer>>();
            var equal=new HashMap<Long,List<Integer>>();
            for(int id:ids){
                if(fungibleSales.contains(id)){
                    long value=quotes.get(id).netSale;
                    var group=equal.get(value);
                    if(group==null){group=new ArrayList<>();equal.put(value,group);out.add(group);}
                    group.add(id);
                }else out.add(List.of(id));
            }
            groups=List.copyOf(out);
            grouped=groups.size()!=ids.size();
            var size=BigInteger.ONE;
            for(var group:groups)size=size.multiply(BigInteger.valueOf(group.size()+1L));
            count=size;
        }
        Set<Integer> sold(BigInteger ordinal){
            var sold=new TreeSet<Integer>();
            if(!grouped){
                for(int i=ordinal.getLowestSetBit();i>=0&&i<groups.size();i++)if(ordinal.testBit(i))sold.add(groups.get(i).get(0));
                return sold;
            }
            for(var group:groups){
                if(ordinal.signum()==0)break;
                var digits=ordinal.divideAndRemainder(BigInteger.valueOf(group.size()+1L));
                sold.addAll(group.subList(0,digits[1].intValue()));ordinal=digits[0];
            }
            return sold;
        }
        /**
         * If even selling the rest of a block can't pay for the stage, the whole block is skipped. Larger blocks are
         * tried first.
         */
        BigInteger skip(BigInteger ordinal,Transition t){
            var strides=new ArrayList<BigInteger>();var stride=BigInteger.ONE;
            for(var group:groups){
                if(ordinal.mod(stride).signum()!=0)break;
                // Single items: the block's own digit must also be unset.
                if(!grouped&&ordinal.testBit(stride.getLowestSetBit()))break;
                if(stride.compareTo(BigInteger.ONE)>0)strides.add(stride);
                stride=stride.multiply(BigInteger.valueOf(group.size()+1L));
            }
            for(int i=strides.size()-1;i>=0;i--)
                if(t.cash(proceeds(sold(ordinal.add(strides.get(i)).subtract(BigInteger.ONE))))<0)return strides.get(i);
            return BigInteger.ZERO;
        }
    }
}
