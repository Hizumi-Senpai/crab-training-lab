package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class ChinSalamanderTest {
    static final GearCatalog.Levels MAX=new GearCatalog.Levels(99,99,99,99,99,99);
    static OtherStyleOptimizer.Item item(int id){return OtherStyleOptimizer.ITEMS.get(id);}
    static OtherStyleOptimizer.Plan score(int weapon,int ammo,int cape,boolean range,GearCatalog.Levels lv,Map<Integer,Long> prices){
        var kit=new EnumMap<GearSlot,OtherStyleOptimizer.Item>(GearSlot.class);
        var w=item(weapon);if(w==null)w=OtherStyleOptimizer.THROWN.get(weapon);
        kit.put(GearSlot.WEAPON,w);
        if(ammo!=0)kit.put(GearSlot.AMMO,item(ammo));
        if(cape!=0)kit.put(GearSlot.CAPE,item(cape));
        return OtherStyleOptimizer.score(kit,range,lv,false,PrayerBonuses.NONE,1,null,0,prices);
    }
    @Test public void everySalamanderConsumesMatchingTarAndHasDistinctXpMode(){
        int[][] rows={{10149,10142,56,30},{10146,10143,59,50},{10147,10144,77,60},{10148,10145,92,70},{28834,28837,104,80}};
        for(var row:rows){
            int weapon=row[0],tar=row[1];
            var prices=Map.of(tar,100L);
            var r=score(weapon,tar,22109,true,MAX,prices);
            var m=score(weapon,tar,0,false,MAX,prices);
            assertNotNull(r);assertNotNull(m);
            assertEquals(4,r.result.getAttackSpeed());assertEquals(5,m.result.getAttackSpeed());
            assertEquals((99*(64+row[2])+320)/640,m.result.getMaxHit());
            assertEquals(150000,r.upkeep,1e-8);assertEquals(120000,m.upkeep,1e-8);
            assertEquals(OtherStyleOptimizer.rate(false,m.result.getDps(),5,0,1),m.xp,1e-8);
            assertFalse(OtherStyleOptimizer.freeAmmoSlot(m,false));
            assertNull(score(weapon,0,0,false,MAX,prices));
            assertNull(score(weapon,11212,0,true,MAX,prices));
            for(var other:rows)if(other[1]!=tar)assertNull(score(weapon,other[1],0,false,MAX,prices));
            var locked=new GearCatalog.Levels(row[3]-1,99,99,99,99,99);
            assertNull(score(weapon,tar,0,false,locked,prices));
        }
        var plans=OtherStyleOptimizer.search(false,MAX,Set.of(10148),Map.of(10145,100L),0,false,PrayerBonuses.NONE,1);
        assertFalse(plans.isEmpty());
        assertEquals(10145,plans.get(0).kit.get(GearSlot.AMMO).gear.getId());
    }
    @Test public void chinsAreConsumableSingleTargetAndDistanceAware(){
        for(int id:new int[]{10033,10034,11959}){
            var w=OtherStyleOptimizer.THROWN.get(id);
            assertTrue(w.chin());assertTrue(w.thrown());assertTrue(w.selfAmmo());
            var prices=Map.of(id,300L);
            var near=score(id,0,0,true,OtherStyleOptimizer.chinDistance(MAX,1),prices);
            var mid=score(id,0,0,true,OtherStyleOptimizer.chinDistance(MAX,5),prices);
            var far=score(id,0,0,true,OtherStyleOptimizer.chinDistance(MAX,7),prices);
            assertNotNull(near);assertNotNull(mid);assertNotNull(far);
            assertTrue(mid.result.getDps()>=far.result.getDps());
            assertTrue(mid.result.getAttackRoll()>far.result.getAttackRoll());
            assertEquals(6000.0/near.result.getAttackSpeed()*300,near.upkeep,1e-8);
            var cape=score(id,0,22109,true,MAX,prices);
            assertEquals(6000.0/cape.result.getAttackSpeed()*300,cape.upkeep,1e-8);
            assertNull(score(id,11212,0,true,MAX,prices));
            assertEquals(OtherStyleOptimizer.rate(true,near.result.getDps(),near.result.getAttackSpeed(),0,1),near.xp,1e-8);
            assertTrue(near.result.getAttackType().contains("fuse"));
        }
    }
}
