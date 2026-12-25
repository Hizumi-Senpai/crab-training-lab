package com.keida.ctl;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import com.bestdps.data.GearSlot;
import com.bestdps.calc.PrayerBonuses;
import static com.keida.ctl.OtherStyleOptimizer.Spell.*;

public class GodSpellAndRechargeTest {
    static final GearCatalog.Levels MAX=new GearCatalog.Levels(99,99,99,99,99,99,Map.of("prayer",99,"elves",1,"agility",99,"crafting",99,"smithing",99));
    static OtherStyleOptimizer.Item item(int id){return OtherStyleOptimizer.ITEMS.get(id);}
    static Map<GearSlot,OtherStyleOptimizer.Item> kit(int staff,int cape,int shield){
        var k=new EnumMap<GearSlot,OtherStyleOptimizer.Item>(GearSlot.class);
        k.put(GearSlot.WEAPON,item(staff));
        if(cape>0)k.put(GearSlot.CAPE,item(cape));
        if(shield>0)k.put(GearSlot.SHIELD,item(shield));
        return k;
    }
    static OtherStyleOptimizer.Plan score(int staff,int cape,int shield,OtherStyleOptimizer.Spell spell,GearCatalog.Levels lv,Map<Integer,Long> price){
        return OtherStyleOptimizer.score(kit(staff,cape,shield),false,lv,false,PrayerBonuses.NONE,1,spell,0,price);
    }
    @Test public void godUnlockAndMatchingStaffAreRequired(){
        var lv=OtherStyleOptimizer.godScenario(MAX,true,false,false,true);
        assertFalse(SARADOMIN_STRIKE.unlocked(MAX));
        assertTrue(SARADOMIN_STRIKE.unlocked(lv));
        assertTrue(SARADOMIN_STRIKE.manualCast(item(2415)));
        assertFalse(SARADOMIN_STRIKE.manualCast(item(22296)));
        assertFalse(CLAWS_OF_GUTHIX.unlocked(lv));
        assertNull(score(1381,2412,0,SARADOMIN_STRIKE,lv,Map.of()));
        assertNull(score(2416,2412,0,SARADOMIN_STRIKE,lv,Map.of()));
        assertNotNull(score(22296,2412,0,SARADOMIN_STRIKE,lv,Map.of()));
        var all=OtherStyleOptimizer.godScenario(MAX,true,true,true,true);
        assertNotNull(score(8841,2413,0,CLAWS_OF_GUTHIX,all,Map.of()));
        assertNotNull(score(27679,2414,0,FLAMES_OF_ZAMORAK,all,Map.of()));
        assertNull(score(22296,2414,0,FLAMES_OF_ZAMORAK,all,Map.of()));
    }
    @Test public void chargeRequiresCapeAndLevelAndDoesNotConsumeTomePages(){
        var all=OtherStyleOptimizer.godScenario(MAX,true,true,true,true);
        var off=OtherStyleOptimizer.godScenario(MAX,true,true,true,false);
        var low=OtherStyleOptimizer.godScenario(new GearCatalog.Levels(99,99,99,99,79,99),true,true,true,true);
        var price=Map.of(556,5L,554,10L,565,100L,20718,5000L);
        for(int[] ids:new int[][]{{2415,2412,2413,21791},{2416,2413,2414,21793},{2417,2414,2412,21795}}){
            var spell=ids[0]==2415?SARADOMIN_STRIKE:ids[0]==2416?CLAWS_OF_GUTHIX:FLAMES_OF_ZAMORAK;
            var regular=score(ids[0],ids[1],20714,spell,off,price);
            var charged=score(ids[0],ids[1],20714,spell,all,price);
            assertEquals(20,regular.result.getMaxHit());
            assertEquals(30,charged.result.getMaxHit());
            assertEquals(20,score(ids[0],ids[2],20714,spell,all,price).result.getMaxHit());
            assertEquals(20,score(ids[0],ids[1],20714,spell,low,price).result.getMaxHit());
            assertEquals(30,score(ids[0],ids[3],20714,spell,all,price).result.getMaxHit());
            assertEquals(3600.0/420*315,charged.upkeep-regular.upkeep,1e-6);
            assertEquals(1200*(200+5*spell.runes().get(556)),regular.upkeep,1e-6);
            assertTrue(charged.xp>regular.xp);
        }
        var plans=OtherStyleOptimizer.search(false,all,Set.of(2415,2412,21793),price,0,false,PrayerBonuses.NONE,1,0,SARADOMIN_STRIKE);
        assertEquals(2412,plans.get(0).kit.get(GearSlot.CAPE).gear.getId());
    }
    @Test public void secondaryAmmoRespectsRealSlotPriority(){
        var cross=item(9185);var bow=item(20997);var cape=item(28955);
        assertEquals(9242,OtherStyleOptimizer.wornProjectile(cross,cape,11212,9242,0).gear.getId());
        assertEquals(11212,OtherStyleOptimizer.wornProjectile(bow,cape,9242,11212,0).gear.getId());
        assertEquals(9144,OtherStyleOptimizer.wornProjectile(cross,cape,9144,9242,0).gear.getId());
        assertNull(OtherStyleOptimizer.wornProjectile(cross,cape,9144,9242,9242));
        assertNull(OtherStyleOptimizer.wornProjectile(cross,item(22109),11212,9242,0));
        assertNull(OtherStyleOptimizer.wornProjectile(item(19478),cape,11212,19484,0));
        assertNull(OtherStyleOptimizer.wornProjectile(item(12926),cape,11212,9242,0));
    }
    @Test public void inactiveCrystalUsesSharedShardBalance(){
        var gear=Map.of(GearSlot.WEAPON,item(25865),GearSlot.HEAD,item(23971),GearSlot.BODY,item(23975));
        var owned=Set.of(25862,23973,23977);
        var ex=new HashMap<>(MAX.extra);ex.put(CraftingLedger.ACTIVE,1);ex.put(CraftingLedger.key(23962),2);
        var lv=new GearCatalog.Levels(99,99,99,99,99,99,ex);
        var price=Map.of(23959,150000L);
        for(var i:gear.values())assertEquals(0,OtherStyleOptimizer.acquisition(i,owned,price,lv));
        assertEquals(1000,OtherStyleOptimizer.kitCost(gear,owned,price,lv));
        assertEquals(Long.MAX_VALUE,OtherStyleOptimizer.kitCost(gear,owned,Map.of(),lv));
        assertFalse(OtherStyleOptimizer.owns(owned,25865));
        ex.put(CraftingLedger.key(23962),3);
        lv=new GearCatalog.Levels(99,99,99,99,99,99,ex);
        assertEquals(0,OtherStyleOptimizer.kitCost(gear,owned,Map.of(),lv));
        var plans=OtherStyleOptimizer.search(true,lv,owned,Map.of(),1,false,PrayerBonuses.NONE,1);
        assertEquals(25865,plans.get(0).kit.get(GearSlot.WEAPON).gear.getId());
        assertEquals(0,plans.get(0).cost);
        assertTrue(OtherStyleOptimizer.search(true,lv,owned,Map.of(),0,false,PrayerBonuses.NONE,1).isEmpty());
    }
}
