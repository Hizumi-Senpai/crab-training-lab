package com.keida.ctl;

import java.util.*;

/** Manual, snapshot-only loaded and reserved charges for reviewed recipes.
 * No observation of hidden counters, no transfer to another item ID.
 * Expected fractional attack consumption, not a live charge tracker. */
final class PrepaidCharges {
    private PrepaidCharges(){}
    static boolean pipe(int id){return Set.of(12926,28688,31575,31579,31583).contains(id);}
    static int refillBatch(int id){return scythe(id)?100:id==34715?30:0;}
    static boolean scythe(int id){return id==22325||id==25736||id==25739;}
    static long capacity(int id){
        if(crystal(id)||tome(id)||scythe(id))return 20000;
        switch(id){
            case 11905:case 11907:case 12899:case 33314:case 33322:case 33323:return 2500;
            case 22288:case 22292:case 33318:case 33326:case 22323:case 25731:case 27275:case 28585:return 20000;
            case 31113:return 50000;
            default:return 100000; // Remaining recipe capacities not independently checked.
        }
    }
    static boolean tome(int id){return OtherStyleOptimizer.tomePage(id)!=0;}
    static int tomeKey(int id,int page){
        if(tome(id)&&page==OtherStyleOptimizer.tomePage(id))return id;
        return key(id,page);
    }
    static boolean crystal(int id){
        return id==23995||id==23987||OtherStyleOptimizer.inactiveCrystal(id)>0;
    }
    // Negative keys encode an exact pipe ID and physical material ID,
    // never an inventory item ID. Existing positive fixed-charge keys stay compatible.
    // Separate non-spendable progress counter; units are attacks, not
    // loaded charges. Only base active enhanced weapons are supported.
    static long progressCapacity(int id){
        return id==25865?200000:id==23995?100000:0;
    }
    static int progressKey(int id){
        if(progressCapacity(id)==0)throw new IllegalArgumentException("unsupported corruption progress");
        return -(id*65536);
    }
    static boolean progress(int key){return key<0&&material(key)==0&&progressCapacity(owner(key))>0;}
    static int key(int owner,int material){
        if(material==0)return progressKey(owner);
        if(owner==20714&&material==28931)return -(owner*65536+material);
        if(!pipe(owner)||material<=0||material>=65536||owner>=32768)throw new IllegalArgumentException("unsupported pool");
        var w=OtherStyleOptimizer.ITEMS.get(owner);var a=OtherStyleOptimizer.ITEMS.get(material);
        if(material==12934?!w.woodenPipe():a!=null&&OtherStyleOptimizer.compatibleAmmo(a,w))
            return -(owner*65536+material);
        throw new IllegalArgumentException("unsupported pipe material");
    }
    static int owner(int key){return key<0?(-key)>>>16:key;}
    static int material(int key){return (-key)&65535;}
    static String label(int key){return progress(key)?owner(key)+":progress":key<0?owner(key)+":"+material(key):Integer.toString(key);}
    static Map<Integer,Double> materials(int id){
        if(tome(id))return Map.of(OtherStyleOptimizer.tomePage(id),.05);
        if(crystal(id))return Map.of(CraftingLedger.SHARDS,.01);
        switch(id){
            case 11905:case 11907:case 22288:case 33326:case 33323:case 33322:return Map.of(560,1.0,562,1.0,554,5.0);
            case 12899:case 22292:case 33318:case 33314:return Map.of(560,1.0,562,1.0,554,5.0,12934,1.0);
            case 22323:case 25731:return Map.of(565,2.0);
            case 27275:return Map.of(566,2.0,562,5.0);
            case 28585:return Map.of(562,2.0,557,5.0);
            case 34725:return Map.of(9075,3.0,561,2.0);
            case 22555:case 27665:case 22550:case 27655:case 22545:case 27660:case 27788:case 27679:return Map.of(21820,1.0);
            case 27610:case 30434:return Map.of(27616,1.0);
            case 28922:return Map.of(28924,1.0);
            case 22325:case 25736:case 25739:return Map.of(565,2.0,22446,.01);
            case 34715:return Map.of(34669,1.0/30,561,2.0,560,2.0);
            default:return null;
        }
    }
    static ProgressionSearch.ChargeUse use(int id,ResourceLedger ledger){
        var recipe=materials(id);
        if(id==31113){
            // Charges can be consumed before switching recipe; do not
            // assign the paid balance a market value or refund materials.
            recipe=ledger.lines().stream().anyMatch(l->l.physical&&l.itemId==31111)
                ?Map.of(31111,1.0):Map.of(560,2.0,562,1.0);
        }
        if(recipe==null)return null;
        var pool=ledger.lines().stream().filter(l->l.key.equals("pool:weapon")).findFirst().orElse(null);
        if(pool==null||!Double.isFinite(pool.rate)||pool.rate<=0)return null;
        return new ProgressionSearch.ChargeUse(id,pool.rate,recipe,gp(id));
    }
    static double gp(int id){
        return Set.of(11905,11907,22288,33326,33323,33322).contains(id)?10:0;
    }
    /** An exact fixed-recipe starter batch. Reserved activation deposits
     * are deliberately excluded. Do not credit partial or mixed recipes. */
    static double starterCasts(int id,ProgressionSearch.Quote q){
        var recipe=materials(id);
        if(recipe==null||!recipe.keySet().equals(q.minimumStock.keySet()))return 0;
        double count=q.minimumStock.entrySet().stream().mapToDouble(e->e.getValue()/recipe.get(e.getKey())).min().orElse(0);
        if(count<=0||Math.abs(count-Math.rint(count))>1e-8||Math.abs(q.minimumGp-gp(id)*count)>1e-8)return 0;
        for(var e:recipe.entrySet())if(Math.abs(q.minimumStock.get(e.getKey())-e.getValue()*count)>1e-8)return 0;
        return Math.rint(count);
    }
    static Map<Integer,Double> parse(String text){
        var result=new TreeMap<Integer,Double>();var darts=new HashSet<Integer>();var tomes=new HashSet<Integer>();
        for(var line:text.split("\\R")){
            if(line.isBlank())continue;
            var parts=line.trim().split("=",-1);
            if(parts.length!=2)throw new IllegalArgumentException("enter ID=count or pipeID:materialID=count");
            var ids=parts[0].trim().split(":",-1);
            int id=Integer.parseInt(ids[0].trim());long count=Long.parseLong(parts[1].trim());
            int k=id;long maximum=capacity(id);
            if(ids.length==2){
                boolean progress=ids[1].trim().equalsIgnoreCase("progress");
                int material=progress?0:Integer.parseInt(ids[1].trim());
                if(material==0&&!progress)throw new IllegalArgumentException("use progress label");
                k=key(id,material);maximum=progress?progressCapacity(id):tome(id)?20000:16383;
                if(pipe(id)&&material!=12934&&!darts.add(id))throw new IllegalArgumentException("only one loaded dart type per pipe");
            }else if(ids.length!=1||materials(id)==null&&id!=31113)throw new IllegalArgumentException("unsupported charge entry");
            if(tome(id)&&!tomes.add(id))throw new IllegalArgumentException("one page type per tome");
            if(count<0||count>maximum||result.putIfAbsent(k,(double)count)!=null)throw new IllegalArgumentException("invalid charge entry");
        }
        return Map.copyOf(result);
    }
}
