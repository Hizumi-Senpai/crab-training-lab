package com.keida.ctl;

import java.util.*;

/** Explicit fresh-market acquisition alternatives. May transform an explicitly retained uncharged base. Other owned
 * equipment-component combinations remain separate. A minimum starter batch is
 * allocated from physical stock before purchases, overlaps recurring use,
 * and is charged only once for a newly acquired state. Fixed-recipe surplus remains in the exact weapon charge pool; other
 * starter excess remains conservative and nontransferable. */
final class ProgressionAcquisition {
    private ProgressionAcquisition(){}
    static Map<Integer,Double> starter(int id){
        switch(id){
            case 12926:return Map.of(12934,1.0);
            case 11905:case 22288:case 33326:return Map.of(560,1.0,562,1.0,554,5.0);
            case 12899:case 22292:case 33314:case 33318:return Map.of(560,1.0,562,1.0,554,5.0,12934,1.0);
            case 22323:case 25731:return Map.of(565,2.0);
            case 27275:return Map.of(566,2.0,562,5.0);
            case 28585:return Map.of(562,2.0,557,5.0);
            case 31113:return Map.of(31111,1.0);
            case 34725:return Map.of(9075,3.0,561,2.0);
            case 22555:case 27665:case 22550:case 27655:case 27788:case 27679:return Map.of(21820,1.0);
            case 28922:return Map.of(28924,1.0);
            default:return null;
        }
    }
    // Exact state pairs for already-owned ornamented/enhanced variants.
    // They are not aliases for an ordinary market purchase.
    static int ownedActivationBase(int id){
        switch(id){
            case 22288:return 22290;
            case 22292:return 22294;
            case 33326:return 33328;
            case 33314:return 33316;
            case 33318:return 33320;
            case 25731:return 25733;
            case 27788:return 27785;
            case 27679:return 27676;
            default:return OtherStyleOptimizer.purchaseId(id);
        }
    }
    static ProgressionSearch.Quote charged(int id,Map<Integer,Long> raw){
        return charged(id,raw,Set.of(),null);
    }
    static ProgressionSearch.Quote charged(int id,Map<Integer,Long> raw,Set<Integer> owned,OtherStyleOptimizer.Spell spell){
        var materials=starter(id);
        boolean tome=PrepaidCharges.tome(id);
        if(materials==null&&!tome)return null;
        int base=ownedActivationBase(id);
        if(base==id)return null;
        long cost=raw.getOrDefault(base,0L);
        boolean market=base==OtherStyleOptimizer.purchaseId(id)&&cost>0&&cost!=Long.MAX_VALUE;
        boolean retained=owned.contains(base);
        if(!market&&!retained)return null;
        if(id==31113||tome){
            int page=tome?(id==20714&&spell!=null&&spell.fireSupply==1?28931:OtherStyleOptimizer.tomePage(id)):31111;
            ProgressionSearch.Quote q=null;
            if(market){
                q=preloaded(cost,base,Map.of(page,1.0),tome?20:1,"Load "+(tome?"one tome page":"one demon tear"));
                if(id==31113)q=q.withAlternative(preloaded(cost,base,Map.of(560,2.0,562,1.0),1,"Load death and chaos runes"));
            }
            if(retained&&!market){
                q=preloaded(0,base,Map.of(page,1.0),tome?20:1,"Load "+(tome?"one tome page":"one demon tear"));
                if(id==31113)q=q.withAlternative(preloaded(0,base,Map.of(560,2.0,562,1.0),1,"Load death and chaos runes"));
            }
            return q;
        }
        boolean ether=materials.containsKey(21820);
        boolean seas=PrepaidCharges.gp(id)>0;
        var reserved=ether?Map.of(21820,1000.0):Map.<Integer,Double>of();
        String suffix=id==12926?"; load selected dart type":ether?"; reserve 1,000 activation ether":"";
        if(market)return new ProgressionSearch.Quote(cost,-1,materials,reserved,
            "Buy fresh uncharged base ("+base+") and load minimum cast materials"+suffix,seas?10:0,seas?560:0,base);
        return new ProgressionSearch.Quote(0,-1,materials,reserved,
            "Activate retained uncharged base ("+base+") and load minimum cast materials"+suffix,seas?10:0,seas?560:0).requiring(base);
    }
    private static ProgressionSearch.Quote preloaded(long cost,int base,Map<Integer,Double> reserved,int charges,String label){
        var q=new ProgressionSearch.Quote(cost,-1,Map.of(),reserved,label,0,0,cost==0?0:base).initialCharges(charges);
        return cost==0?q.requiring(base):q;
    }
    // Use the independently captured raw base price, never the existing
    // single-kit charge-adjusted quote. Only canonical fresh states.
    static ProgressionSearch.Quote melee(UpgradePlanner.Quote q){
        return melee(q,Set.of());
    }
    static ProgressionSearch.Quote melee(UpgradePlanner.Quote q,Set<Integer> owned){
        var e=q.gear.entry;
        Map<Integer,Double> minimum;
        if(GearCatalog.chargedScythe(e))minimum=Map.of(565,200.0,22446,1.0);
        else if(e.id==34715)minimum=Map.of(34669,1.0,561,60.0,560,60.0);
        else return null;
        int base=GearCatalog.purchaseId(e);
        boolean cosmetic=e.id==25736||e.id==25739;
        if(!cosmetic&&q.rawBasePrice>0&&q.rawBasePrice!=Long.MAX_VALUE)
            return new ProgressionSearch.Quote(q.rawBasePrice,-1,minimum,Map.of(),
                "Buy uncharged base and load minimum whole charge batch",0,0,base);
        if(!owned.contains(base))return null;
        return new ProgressionSearch.Quote(0,-1,minimum,Map.of(),
            "Activate retained uncharged weapon and load minimum whole charge batch",0,0).requiring(base);
    }
    // Enhanced crystal weapons: only base-colour corruption is modeled.
    // Credit only entered historical progress and projected attacks.
    static int corruptionBase(int id){return id==24551?23995:id==25867?25865:0;}
    static boolean enhancedCrystal(int id){return id==23995||id==25865||corruptionBase(id)>0;}
    static int inactiveEnhanced(int id){return id==23995?23997:id==25865?25862:0;}
    static int corruptionShards(int id){return id==24551?1000:id==25867?2000:0;}
    static boolean canSing(GearCatalog.Levels lv,int tier){
        return lv.extra.getOrDefault("smithing",0)>=tier&&lv.extra.getOrDefault("crafting",0)>=tier;
    }
    private static boolean hasMaterial(int id,Map<Integer,Long> raw,GearCatalog.Levels lv,Set<Integer> owned){
        return CraftingLedger.buy(raw,id,1)!=Long.MAX_VALUE||owned.contains(id)||CraftingLedger.count(lv,id)>0;
    }
    static ProgressionSearch.Quote enhanced(int id,Map<Integer,Long> raw,GearCatalog.Levels lv,Set<Integer> owned){
        if(!enhancedCrystal(id)||lv.extra.getOrDefault("elves",0)<=0)return null;
        int source=corruptionBase(id);
        boolean skilled=canSing(lv,82);
        int create=skilled?100:150;
        boolean seed=hasMaterial(CraftingLedger.ENHANCED_SEED,raw,lv,owned);
        ProgressionSearch.Quote q=null;
        if(source==0){
            int inactive=inactiveEnhanced(id);
            long market=CraftingLedger.buy(raw,inactive,1);
            if(owned.contains(inactive))q=new ProgressionSearch.Quote(0,-1,Map.of(),Map.of(CraftingLedger.SHARDS,1.0),
                "Reactivate exact inactive enhanced crystal weapon",0,0).requiring(inactive).initialCharges(100);
            if(market!=Long.MAX_VALUE){
                var buy=new ProgressionSearch.Quote(market,-1,Map.of(),Map.of(CraftingLedger.SHARDS,1.0),
                    "Buy inactive enhanced crystal weapon and reactivate with one shard",0,0,inactive).initialCharges(100);
                q=q==null?buy:q.withAlternative(buy);
            }
            // Keep existing Bowfa fresh recipe available to callers that
            // supply stock directly; quote generation is bounded separately.
            if(seed||id==25865){
                var fresh=new ProgressionSearch.Quote(0,-1,Map.of(),Map.of(CraftingLedger.ENHANCED_SEED,1.0,CraftingLedger.SHARDS,(double)create),
                    "Sing enhanced crystal weapon; 10000 initial charges",0,0).initialCharges(10000);
                q=q==null?fresh:q.withAlternative(fresh);
            }
            return q;
        }
        int full=corruptionShards(id),fee=skilled?0:full/2;
        int inactive=inactiveEnhanced(source);
        long market=CraftingLedger.buy(raw,inactive,1);
        // A fresh creation loads 10k charges, worth 100 shards of
        // corruption credit. The NPC creation surcharge buys no charges.
        if(seed)q=new ProgressionSearch.Quote(0,-1,Map.of(),Map.of(CraftingLedger.ENHANCED_SEED,1.0,CraftingLedger.SHARDS,(double)(create+full-100+fee)),
            "Sing and corrupt fresh enhanced weapon (base colour)",0,0);
        if(owned.contains(inactive)||market!=Long.MAX_VALUE){
            // The inactive base must be activated first; that shard's
            // charge credit offsets one shard of the corruption price.
            if(owned.contains(inactive)){
                var r=new ProgressionSearch.Quote(0,-1,Map.of(),Map.of(CraftingLedger.SHARDS,(double)(full+fee)),
                    "Reactivate and corrupt retained inactive weapon (base colour)",0,0).requiring(inactive);
                q=q==null?r:q.withAlternative(r);
            }
            if(market!=Long.MAX_VALUE){
                var r=new ProgressionSearch.Quote(market,-1,Map.of(),Map.of(CraftingLedger.SHARDS,(double)(full+fee)),
                    "Buy inactive weapon, reactivate and corrupt (base colour)",0,0,inactive);
                q=q==null?r:q.withAlternative(r);
            }
        }
        if(owned.contains(source)||q!=null){
            var r=new ProgressionSearch.Quote(0,-1,Map.of(),Map.of(CraftingLedger.SHARDS,(double)(full+fee)),
                "Corrupt retained active weapon; credit remaining loaded charges and modeled passive progress",0,0).requiring(source);
            q=q==null?r:q.withAlternative(r);
        }
        return q;
    }
    static boolean legacyCrystalWeapon(int id){return id==23983||id==23987;}
    static ProgressionSearch.Quote legacyCrystal(int id,Map<Integer,Long> raw,GearCatalog.Levels lv,Set<Integer> owned){
        if(!legacyCrystalWeapon(id)||lv.extra.getOrDefault("elves",0)<=0||
            id==23987&&lv.extra.getOrDefault("western_hard",0)<=0)return null;
        int inactive=id==23983?23985:23989;
        ProgressionSearch.Quote q=null;
        if(owned.contains(inactive))q=new ProgressionSearch.Quote(0,-1,Map.of(),Map.of(CraftingLedger.SHARDS,1.0),
            "Reactivate retained crystal weapon",0,0).requiring(inactive).initialCharges(100);
        if(hasMaterial(4207,raw,lv,owned)){
            var fresh=new ProgressionSearch.Quote(0,-1,Map.of(),Map.of(4207,1.0,CraftingLedger.SHARDS,canSing(lv,78)?40.0:60.0),
                "Sing legacy crystal weapon; 2500 initial charges",0,0).initialCharges(2500);
            q=q==null?fresh:q.withAlternative(fresh);
        }
        return q;
    }
    static boolean sharedRecipe(int id){
        return OtherStyleOptimizer.treadsMask(id)>0||OtherStyleOptimizer.inactiveCrystal(id)>0||id==25867;
    }
    static ProgressionSearch.Quote shared(int id,Map<Integer,Long> raw,GearCatalog.Levels lv){
        return shared(id,raw,lv,Set.of());
    }
    static ProgressionSearch.Quote shared(int id,Map<Integer,Long> raw,GearCatalog.Levels lv,Set<Integer> owned){
        if(enhancedCrystal(id))return enhanced(id,raw,lv,owned);
        if(legacyCrystalWeapon(id))return legacyCrystal(id,raw,lv,owned);
        int mask=OtherStyleOptimizer.treadsMask(id);
        if(mask>0){
            if(lv.magic<80||lv.extra.getOrDefault("runecraft",0)<60)return null;
            ProgressionSearch.Quote result=null;
            // A partial upgrade is not a tradeable base. It must exist at
            // the start of the stage and be consumed, with only missing
            // boots and tears charged. Fresh assembly remains an option.
            for(int base:new int[]{31088,31091,31092,31093,31094,31095,31096}){
                int installed=OtherStyleOptimizer.treadsMask(base);
                if(installed==mask||(installed&mask)!=installed)continue;
                int missing=mask&~installed;
                var parts=new TreeSet<Integer>();
                if(installed==0)parts.add(base);
                for(int j=0;j<3;j++)if((missing&(1<<j))!=0)parts.add(new int[]{13239,13237,13235}[j]);
                var q=assembly(parts,raw,owned,Map.of(CraftingLedger.TEARS,4000.0*Integer.bitCount(missing)),
                    installed==0?"Assemble fresh base treads and component boots; consume shared demon tears":
                    "Upgrade retained partial treads; consume only missing boots and demon tears");
                if(q==null)continue;
                if(installed!=0)q=q.requiring(base);
                result=result==null?q:result.withAlternative(q);
            }
            return result;
        }
        if(!PrepaidCharges.crystal(id))return null;
        int inactive=OtherStyleOptimizer.inactiveCrystal(id);
        var recharge=lv.extra.getOrDefault("elves",0)>0&&owned.contains(inactive)?new ProgressionSearch.Quote(0,-1,Map.of(),Map.of(CraftingLedger.SHARDS,1.0),
            "Reactivate retained inactive crystal equipment with one shard",0,0).requiring(inactive).initialCharges(100):null;
        if(!OtherStyleOptimizer.baseCrystalRecipe(id)||lv.extra.getOrDefault("elves",0)<=0)return recharge;
        int seeds=id==23975?3:id==23979?2:1,tier=id==25865?82:id==23971?70:id==23979?72:74;
        int shards=id==25865?100:50*seeds;
        if(lv.extra.getOrDefault("smithing",0)<tier||lv.extra.getOrDefault("crafting",0)<tier)shards+=id==25865?50:60;
        int seed=id==25865?CraftingLedger.ENHANCED_SEED:CraftingLedger.ARMOUR_SEED;
        var fresh=new ProgressionSearch.Quote(0,-1,Map.of(),Map.of(seed,(double)seeds,CraftingLedger.SHARDS,(double)shards),
            "Create crystal equipment from shared seed and shard stock; no shard purchase assumed",0,0)
            .initialCharges(id==25865?10000:2500);
        return recharge==null?fresh:fresh.withAlternative(recharge);
    }
    private static ProgressionSearch.Quote assembly(Set<Integer> parts,Map<Integer,Long> raw,Set<Integer> owned,Map<Integer,Double> materials,String label){
        var credits=new TreeMap<Integer,Long>();var required=new TreeSet<Integer>();
        long cost=0;
        for(int id:parts){
            long price=CraftingLedger.buy(raw,id,1);
            if(price==Long.MAX_VALUE){
                if(!owned.contains(id))return null;
                required.add(id);
            }else{credits.put(id,price);cost=CraftingLedger.add(cost,price);}
        }
        if(cost==Long.MAX_VALUE)return null;
        return ProgressionSearch.Quote.assembly(cost,credits,required,materials,label);
    }
    static ProgressionSearch.Quote staff(int id,Map<Integer,Long> raw,GearCatalog.Levels lv,boolean resale){
        return staff(id,raw,lv,resale,Set.of());
    }
    static ProgressionSearch.Quote staff(int id,Map<Integer,Long> raw,GearCatalog.Levels lv,boolean resale,Set<Integer> owned){
        if(!StaffRecipes.supported(id))return null;
        long direct=CraftingLedger.buy(raw,id,1);
        int component=id==12902?12932:13256;
        var crafted=id!=12902||lv.extra.getOrDefault("crafting",0)>=59?
            assembly(Set.of(11791,component),raw,owned,Map.of(),"Combine staff and component ("+component+")"):null;
        var market=direct==Long.MAX_VALUE?null:ProgressionPreview.marketQuote(direct,resale);
        if(crafted==null)return market;
        if(market==null)return crafted;
        return crafted.buy<direct?crafted.withAlternative(market):market.withAlternative(crafted);
    }
}
