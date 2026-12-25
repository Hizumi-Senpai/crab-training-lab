package com.keida.ctl;

import java.util.*;
import com.bestdps.data.GearSlot;

/** Read-only material quantities, shared by every proposed item in a single kit. */
final class CraftingLedger {
    static final int TEARS=31111, SHARDS=23962, ARMOUR_SEED=23956, ENHANCED_SEED=25859;
    static final Set<Integer> TRACKED=Set.of(TEARS,SHARDS,ARMOUR_SEED,ENHANCED_SEED,4207,556,558,560,562,565,566,554,555,557,561,9075,12934,21820,20718,25578,30068,28931,28924,22446,34669);
    static final String ACTIVE="ctl_material_ledger";
    static String key(int id){return "ctl_material_"+id;}
    static boolean active(GearCatalog.Levels lv){return lv.extra.getOrDefault(ACTIVE,0)>0;}
    static int count(GearCatalog.Levels lv,int id){return Math.max(0,lv.extra.getOrDefault(key(id),0));}
    static boolean recipe(int id){return OtherStyleOptimizer.treadsMask(id)>0||id==31106||OtherStyleOptimizer.crystalComponent(id)||id==31113;}
    static long add(long a,long b){return a<0||b<0||a==Long.MAX_VALUE||b==Long.MAX_VALUE||a>Long.MAX_VALUE-b?Long.MAX_VALUE:a+b;}
    static long buy(Map<Integer,Long> prices,int id,int qty){
        if(qty<=0)return 0;
        long p=prices.getOrDefault(id,0L);
        if(p<=0||p>Long.MAX_VALUE/qty)return Long.MAX_VALUE;
        return p*qty;
    }
    static long treads(int id,Set<Integer> owned,Map<Integer,Long> prices,GearCatalog.Levels lv,int tears){
        if(id==0)return 0;
        int mask=OtherStyleOptimizer.treadsMask(id);
        if(mask<=0||lv.magic<80||lv.extra.getOrDefault("runecraft",0)<60)return Long.MAX_VALUE;
        long best=Long.MAX_VALUE;
        for(int base:new int[]{31088,31091,31092,31093,31094,31095,31096,31097}){
            int installed=OtherStyleOptimizer.treadsMask(base);
            if((installed&mask)!=installed||base!=31088&&!owned.contains(base))continue;
            int missing=mask&~installed;
            long cost=owned.contains(base)?0:buy(prices,31088,1);
            for(int j=0;j<3;j++)if((missing&(1<<j))!=0){
                int boot=new int[]{13239,13237,13235}[j];
                cost=add(cost,owned.contains(boot)?0:buy(prices,boot,1));
            }
            cost=add(cost,buy(prices,TEARS,Math.max(0,4000*Integer.bitCount(missing)-tears)));
            best=Math.min(best,cost);
        }
        return best;
    }
    static long bootsAndGloves(int boots,boolean gloves,Set<Integer> owned,Map<Integer,Long> prices,GearCatalog.Levels lv){
        return bootsAndGloves(boots,gloves,owned,prices,lv,0);
    }
    static long bootsAndGloves(int boots,boolean gloves,Set<Integer> owned,Map<Integer,Long> prices,GearCatalog.Levels lv,int reservedTears){
        int tears=Math.max(0,count(lv,TEARS)-reservedTears);
        long direct=add(treads(boots,owned,prices,lv,tears),gloves?buy(prices,31106,1):0);
        if(!gloves||!owned.contains(31109)||lv.extra.getOrDefault("crafting",0)<83||lv.extra.getOrDefault("smithing",0)<70)return direct;
        // All tears have the same GP replacement price; allocating them to gloves first
        // is equivalent to allocating to boots first. Compare complete routes, not independent discounts.
        long craft=owned.contains(19544)?0:buy(prices,19544,1);
        craft=add(craft,buy(prices,TEARS,Math.max(0,10000-tears)));
        craft=add(craft,treads(boots,owned,prices,lv,Math.max(0,tears-10000)));
        return Math.min(direct,craft);
    }
    static long crystals(Collection<Integer> ids,Set<Integer> owned,Map<Integer,Long> prices,GearCatalog.Levels lv){
        int seeds=0,enhanced=0,shards=0;
        for(int id:ids){
            // A depleted item needs one shard, not a second set of seeds or creation fees.
            if(OtherStyleOptimizer.inactiveCrystal(id)>0&&owned.contains(OtherStyleOptimizer.inactiveCrystal(id))){shards++;continue;}
            if(!OtherStyleOptimizer.baseCrystalRecipe(id))return Long.MAX_VALUE;
            int n=id==23975?3:id==23979?2:id==23971?1:0;
            int tier=id==25865?82:id==23971?70:id==23979?72:74;
            if(id==25865){enhanced++;shards+=100;}else{seeds+=n;shards+=50*n;}
            if(lv.extra.getOrDefault("smithing",0)<tier||lv.extra.getOrDefault("crafting",0)<tier)shards+=id==25865?50:60;
        }
        long cost=buy(prices,ARMOUR_SEED,Math.max(0,seeds-count(lv,ARMOUR_SEED)));
        cost=add(cost,buy(prices,ENHANCED_SEED,Math.max(0,enhanced-Math.max(count(lv,ENHANCED_SEED),owned.contains(ENHANCED_SEED)?1:0))));
        int deficit=Math.max(0,shards-count(lv,SHARDS));
        if(deficit>0){
            // Same documented prorated enhanced teleport seed exchange valuation as before.
            long raw=buy(prices,23959,deficit);
            cost=add(cost,raw==Long.MAX_VALUE?raw:raw/150+(raw%150==0?0:1));
        }
        return cost;
    }
    static long cost(Map<GearSlot,OtherStyleOptimizer.Item> kit,Set<Integer> owned,Map<Integer,Long> prices,GearCatalog.Levels lv){
        long total=0;int boots=0;boolean gloves=false,eye=false;var crystal=new ArrayList<Integer>();
        for(var i:kit.values()){
            int id=i.gear.getId();
            if(i.gear.getSlot()==GearSlot.AMMO||i.thrown()||OtherStyleOptimizer.owns(owned,id))continue;
            if(id==31113&&(owned.contains(31115)||prices.getOrDefault(31115,0L)>0)){
                eye=true;continue;
            }
            if(i.ownedOnly()&&!(OtherStyleOptimizer.crystalComponent(id)&&owned.contains(OtherStyleOptimizer.inactiveCrystal(id))))return Long.MAX_VALUE;
            if(OtherStyleOptimizer.treadsMask(id)>0){boots=id;continue;}
            if(id==31106){gloves=true;continue;}
            if(OtherStyleOptimizer.crystalComponent(id)){crystal.add(id);continue;}
            long p=prices.getOrDefault(id,-1L);
            if(p<0||p==0&&!OtherStyleOptimizer.knownZero(id))return Long.MAX_VALUE;
            total=add(total,p);
        }
        long shared=bootsAndGloves(boots,gloves,owned,prices,lv);
        if(eye){
            long base=owned.contains(31115)?0:buy(prices,31115,1);
            long rune=StarterCharges.materials(Map.of(560,2,562,1),prices,lv);
            int available=count(lv,TEARS);
            long tear=add(bootsAndGloves(boots,gloves,owned,prices,lv,1),buy(prices,TEARS,available>0?0:1));
            shared=add(base,Math.min(add(shared,rune),tear));
        }
        return add(add(total,shared),crystals(crystal,owned,prices,lv));
    }
    /** No persisted bank quantities. A fresh simultaneous scan may increase credit;
     * outside the bank, conservatively subtract inventory consumption, never double-count withdrawals. */
    static final class Snapshot {
        private Map<Integer,Integer> combined=Map.of(), previousInventory=Map.of();
        private boolean scanned;
        Map<Integer,Integer> update(Map<Integer,Integer> bank,Map<Integer,Integer> inventory,boolean scan,boolean forget){
            if(forget)scanned=false;
            if(scan&&!forget)scanned=true;
            var out=new HashMap<Integer,Integer>();
            for(int id:TRACKED){
                int inv=inventory.getOrDefault(id,0);
                int value=scan&&!forget?(int)Math.min(Integer.MAX_VALUE,(long)bank.getOrDefault(id,0)+inv)
                    :!scanned?inv:Math.max(inv,combined.getOrDefault(id,0)-Math.max(0,previousInventory.getOrDefault(id,0)-inv));
                if(value>0)out.put(id,value);
            }
            combined=Map.copyOf(out);previousInventory=Map.copyOf(inventory);return combined;
        }
        void reset(){combined=Map.of();previousInventory=Map.of();scanned=false;}
    }
}
