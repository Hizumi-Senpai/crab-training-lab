package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import org.junit.Test;
import static org.junit.Assert.*;

/** Guards the shortcut used by MagicWinnerSearch. For every Magic item in
 * the catalog, arbitrary legal kits must get the same XP, running cost,
 * prayer time and capital from the additive projection as from the full
 * scorer. A new item with an unrepresented effect fails here. */
public class MagicWinnerModelTest {
    private static boolean near(double a,double b){return Double.isNaN(a)&&Double.isNaN(b)||MagicWinnerSearch.near(a,b);}
    private static final class Kit {
        final EnumMap<GearSlot,OtherStyleOptimizer.Item> items=new EnumMap<>(GearSlot.class);
        long cost;int accuracy,damage,prayer,repair,flags;
        Kit(MagicWinnerSearch.Cast a){cost=a.cost;items.put(GearSlot.WEAPON,a.weapon);if(a.ammo!=null)items.put(GearSlot.AMMO,a.ammo);}
        void add(WinnerSearch.Choice<OtherStyleOptimizer.Item> c){
            cost=CraftingLedger.add(cost,c.cost);accuracy+=c.accuracy;damage+=c.damage;prayer+=c.prayer;repair+=c.repair;flags|=c.flags;
            for(var i:new OtherStyleOptimizer.Item[]{c.first,c.second})if(i!=null)items.put(i.gear.getSlot(),i);
        }
    }
    @Test public void projectionMatchesFullScorerForEveryItem(){
        var g=new Random(4);var seen=new HashSet<Integer>();var expected=new HashSet<Integer>();long kits=0;
        for(var i:OtherStyleOptimizer.ITEMS.values())if(i.matches(false)&&i.gear.getSlot()!=GearSlot.AMMO&&!ManualMagicPreview.WEAPONS.containsKey(i.gear.getId()))expected.add(i.gear.getId());
        for(int scenario:new int[]{0,1,4,7}){
            boolean charge=(scenario&1)!=0,defence=scenario==7,potion=(scenario&4)!=0,low=scenario==4;
            var extra=new HashMap<String,Integer>();
            for(var i:OtherStyleOptimizer.ITEMS.values())for(String k:i.extra.keySet())extra.put(k,99);
            for(String k:List.of("ancient","kingdom","underground_pass","ctl_god_1","ctl_god_2","ctl_god_3","fragment_fire","fragment_water","fragment_earth","fragment_air"))extra.put(k,1);
            for(String k:List.of("prayer","slayer","crafting","smithing","runecraft"))extra.put(k,99);
            extra.put("ctl_god_charge",charge?1:0);if(defence)extra.put("ctl_defence_training",1);
            extra.put(CraftingLedger.ACTIVE,scenario%3==0?0:1);extra.put(CraftingLedger.key(CraftingLedger.TEARS),7000);
            var lv=low?new GearCatalog.Levels(70,70,60,70,72,70,extra):new GearCatalog.Levels(99,99,99,99,99,99,extra);
            var prices=new HashMap<Integer,Long>();
            for(int id:new TreeSet<>(OtherStyleOptimizer.ITEMS.keySet()))prices.put(id,1000L+g.nextInt(900_000));
            for(int id:new TreeSet<>(OtherStyleOptimizer.SUPPLIES))prices.put(id,5L+g.nextInt(700));
            var owned=new HashSet<Integer>(Set.of(31109));
            for(var i:new TreeMap<>(OtherStyleOptimizer.ITEMS).values())if(i.ownedOnly()||g.nextInt(8)==0)owned.add(i.gear.getId());
            var search=new MagicWinnerSearch(lv,owned,prices,Long.MAX_VALUE,potion,PrayerBonuses.NONE,.9,null,false,99,12,Long.MAX_VALUE,1,true,false,0);
            var attacks=search.attacks();var rows=new HashMap<List<Object>,List<List<WinnerSearch.Choice<OtherStyleOptimizer.Item>>>>();
            assertFalse(attacks.isEmpty());
            for(var a:attacks){
                var key=Arrays.<Object>asList(a.twoHanded,a.set,a.tome,a.spell,a.charged,a.weapon.gear.getId()==31113);
                var choices=rows.computeIfAbsent(key,k->a.choices());
                if(choices.stream().anyMatch(List::isEmpty))continue;
                {
                    var kit=new Kit(a);for(var row:choices)kit.add(row.get(g.nextInt(row.size())));
                    check(a,kit,attacks,search,lv,owned,prices,potion);kits++;
                    kit.items.values().forEach(i->seen.add(i.gear.getId()));
                }
            }
            // Guarantee every item is used, not merely likely to be drawn.
            var missing=new HashSet<>(expected);missing.removeAll(seen);
            for(var a:attacks)if(!missing.isEmpty()){
                if(missing.remove(a.weapon.gear.getId()))seen.add(a.weapon.gear.getId());
                var key=Arrays.<Object>asList(a.twoHanded,a.set,a.tome,a.spell,a.charged,a.weapon.gear.getId()==31113);var choices=rows.get(key);
                if(choices.stream().anyMatch(List::isEmpty))continue;
                for(var row:choices)for(var c:row)for(var i:new OtherStyleOptimizer.Item[]{c.first,c.second})if(i!=null&&missing.remove(i.gear.getId())){
                    var kit=new Kit(a);for(var other:choices)kit.add(other==row?c:other.get(g.nextInt(other.size())));
                    check(a,kit,attacks,search,lv,owned,prices,potion);kits++;seen.add(i.gear.getId());
                }
            }
        }
        expected.removeAll(seen);
        assertEquals("Magic items never compared with the full scorer",Set.of(),expected);
        System.out.println("magic projection checked "+kits+" kits");
    }
    private static void check(MagicWinnerSearch.Cast a,Kit k,List<MagicWinnerSearch.Cast> attacks,MagicWinnerSearch search,
            GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,boolean potion){
        String label=a.spell+" "+a.set+" charged="+a.charged+" "+k.items.values().stream().map(i->i.gear.getName()+"#"+i.gear.getId()).collect(java.util.stream.Collectors.toList());
        assertEquals("capital "+label,StyleAcquisition.kitCost(k.items,owned,prices,lv),k.cost);
        double xp=a.xp(k.flags,k.accuracy,k.damage,0);
        var plan=StyleScoring.score(k.items,false,lv,potion,PrayerBonuses.NONE,.9,a.spell,0,prices,false);
        if(plan==null){assertFalse("scorer rejects "+label,xp>0);return;}
        // A kit that happens to complete a set is undervalued here, but its
        // own set case must value the identical kit exactly.
        if(!near(xp,plan.xp))assertTrue("xp "+xp+" vs "+plan.xp+" "+label,xp<plan.xp&&setCaseCovers(a,k,attacks,plan.xp));
        int prayer=OtherStyleOptimizer.freeAmmoSlot(plan,false)?blessing(owned):0;boolean restore=false;
        for(var i:k.items.values()){prayer+=i.gear.getBonuses().getPrayer();restore|=PrayerSupply.equippedBoost(i.gear.getId());}
        assertTrue("prayer "+label,near(PrayerSustain.minutes(99,12,prayer),a.minutes(k.prayer)));
        double upkeep=plan.upkeep+PrayerSupply.gpPerHour(prices.get(2434),99,12,prayer,restore);
        assertTrue("upkeep "+upkeep+" vs "+a.upkeep(k.repair,k.prayer,k.flags,k.accuracy,k.damage)+" "+label,
            near(Double.isFinite(upkeep)?upkeep:Double.POSITIVE_INFINITY,a.upkeep(k.repair,k.prayer,k.flags,k.accuracy,k.damage)));
    }
    private static int blessing(Set<Integer> owned){return OtherStyleOptimizer.blessingPrayer(OtherStyleOptimizer.bestBlessing(owned,0));}
    private static boolean setCaseCovers(MagicWinnerSearch.Cast a,Kit k,List<MagicWinnerSearch.Cast> attacks,double xp){
        for(var b:attacks)if(b.set.ordinal()>a.set.ordinal()&&b.weapon==a.weapon&&b.ammo==a.ammo&&b.spell==a.spell&&b.tome==a.tome&&b.charged==a.charged
            &&b.fixed.keySet().stream().allMatch(k.items::containsKey)&&k.items.values().stream().allMatch(i->MagicWinnerSearch.inSet(i,b.set))&&near(b.xp(k.flags,k.accuracy,k.damage,0),xp))return true;
        return false;
    }
}
