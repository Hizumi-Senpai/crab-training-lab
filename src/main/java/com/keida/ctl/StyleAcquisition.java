package com.keida.ctl;

import java.util.*;
import com.bestdps.data.GearSlot;
import com.keida.ctl.OtherStyleOptimizer.Item;
import static com.keida.ctl.OtherStyleOptimizer.tomeRune;
import static com.keida.ctl.OtherStyleOptimizer.tomePage;

/** Shared ownership and equipment-capital policy for Ranged/Magic.
 * Raw GE quotes and transformed recipe quotes remain distinct. Legacy
 * quote sentinels are preserved: kitCost uses MAX_VALUE for unavailable,
 * individual recipe helpers retain their documented zero/-1 conventions.
 * No client reads, scoring or candidate traversal.
 */
final class StyleAcquisition {
    private StyleAcquisition(){}
    static boolean knownZero(int id){return nightmareOrb(id)>0||StarterCharges.weapon(id)||tomeRune(id)!=0||StaffRecipes.supported(id);}
    static long kitCost(Map<GearSlot,Item> kit,Set<Integer> owned,Map<Integer,Long> prices){
        long total=0;
        for(var i:kit.values()){
            int id=i.gear.getId();
            if(i.gear.getSlot()==GearSlot.AMMO||i.thrown()||owns(owned,id))continue;
            long cost=prices.getOrDefault(id,0L);
            if(i.ownedOnly()||!prices.containsKey(id)||cost<0||cost==0&&!knownZero(id)||Long.MAX_VALUE-total<cost)return Long.MAX_VALUE;
            total+=cost;
        }
        return total;
    }
    static long kitCost(Map<GearSlot,Item> kit,Set<Integer> owned,Map<Integer,Long> prices,GearCatalog.Levels lv){
        return CraftingLedger.active(lv)?CraftingLedger.cost(kit,owned,prices,lv):kitCost(kit,owned,prices);
    }
    static long acquisition(Item item,Set<Integer> owned,Map<Integer,Long> prices,GearCatalog.Levels lv){
        return kitCost(Map.of(item.gear.getSlot(),item),owned,prices,lv);
    }
    static int inactiveCrystal(int id){
        switch(id){case 25865:return 25862;case 23971:return 23973;case 23975:return 23977;case 23979:return 23981;case 23983:return 23985;default:
            // Seven sets of recoloured active pieces, with paired inactive IDs two higher.
            return id>=27697&&id<=27777&&(id-27697)%4==0?id+2:0;}
    }
    static boolean crystalComponent(int id){return inactiveCrystal(id)>0;}
    static boolean baseCrystalRecipe(int id){return CraftingFacts.Crystal.of(id)!=null;}
    static long crystalAcquisition(int id,Map<Integer,Long> prices,GearCatalog.Levels lv){return crystalAcquisition(id,prices,lv,Set.of());}
    static long crystalAcquisition(int id,Map<Integer,Long> prices,GearCatalog.Levels lv,Set<Integer> owned){
        var recipe=CraftingFacts.Crystal.of(id);
        if(recipe==null)return 0;
        int seeds=recipe.seeds,shards=recipe.shards(lv);
        long seed=prices.getOrDefault(recipe.seed,0L),teleport=prices.getOrDefault(23959,0L);
        if(id==25865&&owned.contains(25859))seed=0;else if(seed<=0)return 0;
        if(teleport<=0)return 0;
        try{return Math.addExact(Math.multiplyExact(seed,seeds),Math.addExact(Math.multiplyExact(teleport,shards),149)/150);}
        catch(ArithmeticException ex){return 0;}
    }
    static int nightmareOrb(int id){return id==24423?24511:id==24424?24514:id==24425?24517:0;}
    static long nightmareAcquisition(int id,Map<Integer,Long> prices){
        return Math.max(0,nightmareAcquisition(id,prices,Set.of()));
    }
    // Missing quote is -1; zero means both non-stackable parts are already owned.
    static long nightmareAcquisition(int id,Map<Integer,Long> prices,Set<Integer> owned){
        int orb=nightmareOrb(id);if(orb==0)return -1;
        long a=owned.contains(24422)?0:prices.getOrDefault(24422,-1L);
        long b=owned.contains(orb)?0:prices.getOrDefault(orb,-1L);
        if(a<0||b<0||!owned.contains(24422)&&a==0||!owned.contains(orb)&&b==0||a>Long.MAX_VALUE-b)return -1;
        return a+b;
    }
    static int purchaseId(int id){switch(id){case 12926:return 12924;case 31575:return 31577;case 31579:return 31581;case 31583:return 31585;case 11905:return 11908;case 12899:return 12900;case 22323:return 22481;case 27275:return 27277;case 34725:return 34727;case 31113:return 31115;case 28585:return 28583;case 20714:return 20716;case 25574:return 25576;case 30064:return 30066;case 22555:return 22552;case 27665:return 27662;case 22550:return 22547;case 27655:return 27652;case 28922:return 28919;default:return id;}}
    static boolean etherSceptre(int id){return id==22555||id==27665||id==27788||id==27679;}
    static int swapSceptre(int id){switch(id){case 22555:return 27788;case 27788:return 22555;case 27665:return 27679;case 27679:return 27665;default:return id;}}
    static boolean owns(Set<Integer> owned,int id){return owned.contains(id)||etherSceptre(id)&&owned.contains(swapSceptre(id))||tomeRune(id)==0&&!etherSceptre(id)&&!StarterCharges.weapon(id)&&owned.contains(purchaseId(id));}
    static boolean chargeable(int id){return purchaseId(id)!=id;}
    static int treadsMask(int id){return CraftingFacts.treadsMask(id);}
    static long treadsAcquisition(int id,Map<Integer,Long> prices,GearCatalog.Levels lv){return treadsAcquisition(id,prices,lv,Set.of());}
    static long treadsAcquisition(int id,Map<Integer,Long> prices,GearCatalog.Levels lv,Set<Integer> owned){
        int mask=treadsMask(id);
        if(mask<=0||!CraftingFacts.canUpgradeTreads(lv))return 0;
        long best=Long.MAX_VALUE;
        for(int baseId:CraftingFacts.TREAD_STATES){
            int installed=treadsMask(baseId);
            if((installed&mask)!=installed||baseId!=31088&&!owned.contains(baseId))continue;
            long base=owned.contains(baseId)?0:prices.getOrDefault(31088,0L);
            if(!owned.contains(baseId)&&base<=0)continue;
            int missing=mask&~installed;long tears=prices.getOrDefault(31111,0L);
            if(missing!=0&&tears<=0)continue;
            try{
                for(int j=0;j<3;j++)if((missing&(1<<j))!=0){
                    int bootId=CraftingFacts.componentBoot(j);long boot=owned.contains(bootId)?0:prices.getOrDefault(bootId,-1L);
                    if(boot<0||boot==0&&!owned.contains(bootId)){base=-1;break;}
                    base=Math.addExact(base,Math.addExact(boot,Math.multiplyExact(CraftingFacts.TEARS_PER_BOOT,tears)));
                }
                if(base>=0)best=Math.min(best,base);
            }catch(ArithmeticException ex){/* no valid quote */}
        }
        return best==Long.MAX_VALUE?0:best;
    }
    // A recipe is an alternative to a GE purchase only with verified owned untradeable cloth.
    static long conflictionAcquisition(Map<Integer,Long> prices,GearCatalog.Levels lv,Set<Integer> owned){
        long direct=prices.getOrDefault(31106,-1L);
        if(!owned.contains(31109)||!CraftingFacts.canCraftGloves(lv))return direct;
        long bracelet=owned.contains(19544)?0:prices.getOrDefault(19544,-1L);
        long tears=prices.getOrDefault(31111,-1L);
        if(bracelet<0||tears<=0||bracelet==0&&!owned.contains(19544))return direct;
        try{long recipe=Math.addExact(bracelet,Math.multiplyExact(CraftingFacts.GLOVE_TEARS,tears));return direct>0?Math.min(direct,recipe):recipe;}
        catch(ArithmeticException e){return direct;}
    }
    static long tomeAcquisition(int id,Map<Integer,Long> prices,Set<Integer> owned){
        int page=tomePage(id);if(page==0)return -1;
        long book=owned.contains(purchaseId(id))?0:prices.getOrDefault(purchaseId(id),-1L);
        long cost=prices.getOrDefault(page,-1L);
        return book>=0&&cost>0&&book<=Long.MAX_VALUE-cost?book+cost:-1;
    }
    static Map<Integer,Long> scenarioPrices(Map<Integer,Long> prices,Set<Integer> owned,Spell spell){
        return scenarioPrices(prices,owned,spell,new GearCatalog.Levels(0,0,0,0,0,0));
    }
    static Map<Integer,Long> scenarioPrices(Map<Integer,Long> prices,Set<Integer> owned,Spell spell,GearCatalog.Levels lv){
        if(spell==null||spell.fireSupply!=1)return prices;
        var out=new HashMap<>(prices);
        long book=owned.contains(20716)?0:CraftingLedger.buy(prices,20716,1);
        long total=CraftingLedger.add(book,StarterCharges.materials(Map.of(28931,1),prices,lv));
        if(total!=Long.MAX_VALUE)out.put(20714,total);else out.remove(20714);
        return Map.copyOf(out);
    }
}
