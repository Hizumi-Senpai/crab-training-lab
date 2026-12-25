package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

public class StyleFrontierTest {
    @Test public void equalPriceDoesNotDiscardLowerUpkeep(){
        var high=new State(Map.of(),5,6,100,1);
        var low=new State(Map.of(),5,5,100,0);
        var worse=new State(Map.of(),4,4,100,2);
        assertEquals(List.of(high,low),prune(new ArrayList<>(List.of(low,worse,high))));
    }
    @Test public void dominanceMatchesQuadraticOracle(){
        var random=new Random(164);
        for(int trial=0;trial<100;trial++){
            var states=new ArrayList<State>();
            for(int i=0;i<140;i++)states.add(new State(Map.of(),random.nextInt(40)-20,
                random.nextInt(30)-15,random.nextInt(9),random.nextInt(3)*8));
            var actual=prune(states);
            var expected=new ArrayList<State>();
            for(var s:states){
                if(expected.stream().noneMatch(p->p.accuracy>=s.accuracy&&p.damage>=s.damage&&
                        (p.cost<s.cost||(p.repair&~s.repair)==0)))expected.add(s);
            }
            assertEquals(expected,actual);
        }
    }
    @Test public void projectileCeilingsCoverCompatiblePairs(){
        for(boolean defensive:new boolean[]{false,true}){
        var lv=defenceTraining(XpBenchmark.MAX,defensive);
        var prayer=prayers(true,99,99,true,true,false,false,true);
        int checked=0;
        for(var weapon:StyleIndex.RANGED.slot(GearSlot.WEAPON)){
            var limit=ProjectileCeiling.create(weapon,lv,true,prayer,.9);
            if(limit==null)continue;
            for(var ammo:StyleIndex.RANGED.projectiles(weapon))for(boolean elite:new boolean[]{false,true}){
                var st=new State(Map.of(),0,0,0).add(weapon,0,true);
                if(elite)for(int id:new int[]{11664,13072,13073,8842,28955})st=st.add(ITEMS.get(id),0,true);
                var p=score(st.add(ammo,0,true).kit,true,lv,true,prayer,.9,null,0,Map.of());
                if(p!=null){
                    assertTrue(XpBenchmark.witness(p),limit.upper(st,ammo)>=p.xp);
                    checked++;
                }
            }
        }
        assertTrue(checked>100);
        }
    }
    @Test public void everyAutomaticSpellBoundCoversTheReference(){
        var random=new Random(165);
        int checked=0;
        var scratch=new SpellCeiling.Roll();
        for(int n=0;n<900;n++){
            int magic=1+random.nextInt(99);
            var lv=new GearCatalog.Levels(99,99,99,99,magic,99,Map.of("fragment_fire",1,"prayer",99,"ancient",1,"kingdom",1));
            lv=defenceTraining(lv,n%3==0);
            boolean potion=random.nextBoolean();
            var prayers=prayers(false,99,99,true,true,false,false,random.nextBoolean());
            var state=new State(Map.of(),0,0,0);
            int[] staff={1381,24423,4710,11998,21006,30634,12000};
            int[] neck={34407,34413,34419,34425,34428,12002};
            int[] off={20714,25574,30064,20716};
            for(int id:new int[]{staff[n%staff.length],neck[n%neck.length],off[n%off.length],
                    n%2==0?777:31106,22975,n%3==0?26241:21018,n%3==0?26243:21021,n%3==0?26245:21024}){
                var item=ITEMS.get(id);
                if(item!=null&&item.eligible(lv,false))state=state.add(item,0,false);
            }
            var w=state.kit.get(GearSlot.WEAPON);
            if(w==null)continue;
            for(var spell:Spell.values()){
                var limit=SpellCeiling.create(w,spell,lv,potion,prayers,.9);
                if(limit==null)continue;
                var p=score(state.kit,false,lv,potion,prayers,.9,spell,0,Map.of());
                if(p!=null){
                    assertTrue(spell.name(),limit.upper(state)>=p.xp);
                    assertEquals(XpBenchmark.witness(p),p.xp,limit.evaluate(state,scratch),0);
                    assertEquals(p.result.getAccuracy(),scratch.accuracy,0);
                    assertEquals(p.result.getAttackSpeed(),scratch.ticks);
                    if(w.gear.getId()!=30634){
                        assertEquals(p.result.getMaxHit(),scratch.hit);
                        assertEquals(p.result.getExpectedHit(),scratch.expected,0);
                    }
                    checked++;
                }
            }
        }
        assertTrue(checked>500);
    }
    @Test public void positiveBudgetEnvelopeMatchesEveryColdFamilyAndGlobal(){
        var lv=XpBenchmark.MAX;
        var owned=Set.of(861,841,1381,1383);
        var random=new Random(166);
        for(boolean range:new boolean[]{true,false})for(int trial=0;trial<5;trial++){
            var prices=new HashMap<Integer,Long>();
            for(int id:new int[]{845,853,1391,1393,21000,777,34425,12002,22975,892,882,19547,27226,27229})
                prices.put(id,1L+random.nextInt(7));
            int ammo=range?892:0;
            var f=frontier(range,lv,owned,prices,18,false,PrayerBonuses.NONE,.9,ammo,null,false,null,true);
            assertThrows(IllegalArgumentException.class,()->f.at(0));
            assertThrows(IllegalArgumentException.class,()->f.at(19));
            for(int b=1;b<=18;b++){
                var cold=search(range,lv,owned,prices,b,false,PrayerBonuses.NONE,.9,ammo,null,false,null,false);
                var warm=f.at(b);
                assertEquals(cold.size(),warm.size());
                assertEquals(XpBenchmark.witness(cold.get(0)),XpBenchmark.witness(f.best(b)));
                for(int i=0;i<cold.size();i++)assertEquals(XpBenchmark.witness(cold.get(i)),XpBenchmark.witness(warm.get(i)));
            }
        }
    }
}
