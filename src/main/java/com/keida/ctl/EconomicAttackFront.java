package com.keida.ctl;

import java.util.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;

/** Reviewed ordinary attack alternatives for economics only. Never used by
 * progression, AFK, or reference search: physical quantities and retained
 * identities matter to those objectives. */
final class EconomicAttackFront {
    private EconomicAttackFront(){}
    private static final Set<Integer> STAFF=Set.of(1379,1381,1383,1385,1387,1389,1391,1393,1395,1397,1399,
        1401,1403,1405,1407,3053,3054,6562,6563,6603,11787,11789,12795,12796,20730,20733,20736,20739,21198,21200,
        // Ordinary direct-hit standard casting on the crab, even where
        // the weapon has a special attack or another target/spell effect.
        4675,6908,6910,6912,6914,9084,10440,10442,10444,12199,12263,12275,
        11791,11998,12000,12422,12902,21006,22296,22368,23342,23363,24144,
        24422,24423,24424,24425,30634,27624,28260,28262,28264,28266,28988,29594,30070);
    // Explicit reviewed direct-hit autocast contexts. Secondary effects
    // (freeze, poison, healing, debuffs, grasp) do not enter this economic
    // XP model. Keep spellbooks separate for Virtus and staff modifiers.
    private static final Set<Integer> ANCIENT=Set.of(4675,6914,21006,24422,24424,24425,27624,28988,30070);
    private static final Set<Integer> ARCEUUS=Set.of(9013,21276,28988,11791,12902,29594,6914,21006,24422,24424,24425);
    private static final Set<Integer> ARROWS=Set.of(882,883,884,885,886,887,888,889,890,891,892,893,5616,5617,5618,5619,5620,5621,5622,5623,5624,5625,5626,5627,11212,11227,11228,11229,21326,21332,21334,21336);
    private static final Set<Integer> DARTS=Set.of(806,807,808,809,810,811,812,813,814,815,816,817,5628,5629,5630,5632,5633,5634,5635,5636,5637,5639,5640,5641,11230,11231,11233,11234,25849,25851,25855,25857);
    private static final Set<Integer> BOLTS=Set.of(877,878,6061,6062,9140,9141,9142,9143,9144,9287,9288,9289,9290,9291,9294,9295,9296,9297,9298,9301,9302,9303,9304,9305,21905,21924,21926,21928);
    static boolean ordinary(Item w,Spell spell,GearCatalog.Levels lv){
        if(spell==null||spell.manualSupply()||!w.eligible(lv,false)||!spell.unlocked(lv))return false;
        int id=w.gear.getId();
        if(spell.ancient())return ANCIENT.contains(id)&&spell.allowed(w,lv,Map.of());
        if(spell.arceuus())return ARCEUUS.contains(id)&&spell.allowed(w,lv,Map.of());
        return STAFF.contains(id)&&!spell.stats.getElement().isEmpty();
    }
    private static boolean costCovers(double a,double b){
        return Double.isFinite(a)&&Double.isFinite(b)&&a<=b||Double.isNaN(a)&&Double.isNaN(b);
    }
    static final class Cast {
        final Item weapon;final Spell spell;final long capital;final double upkeep;final int hit,damage,ticks,book;final boolean smoke,bolt,tomeDamage,waterAccuracy;
        Cast(Item weapon,Spell spell,long capital,Item shield,Item neck,Map<Integer,Long> prices,double uptime,GearCatalog.Levels lv,boolean potion){
            this.weapon=weapon;this.spell=spell;this.capital=capital;
            String name=weapon.gear.getNormalizedName();
            book=spell.ancient()?1:spell.arceuus()?2:0;
            smoke=book==0&&(name.contains("smoke battlestaff")||name.contains("mystic smoke staff")||name.contains("twinflame staff"));
            ticks=book==0&&weapon.gear.getId()==24423?4:weapon.gear.getId()==30634?6:5;
            bolt=spell.stats.getName().endsWith("Bolt");
            var stats=effectiveSpell(spell,lv);
            String element=stats.getElement();
            boolean amulet=!element.isEmpty()&&neck!=null&&(neck.gear.getId()==34428||neck.gear.getNormalizedName().equals("amulet of "+element));
            hit=com.bestdps.calc.DpsCalculator.elementalMaxHit(stats,lv.magic+(potion?4:0))+stats.getElementalUnlockBonus()+(amulet?2:0);
            int supplied=tomeRune(shield);
            tomeDamage=supplied==554&&element.equals("fire")||supplied==555&&element.equals("water")||supplied==557&&element.equals("earth");
            waterAccuracy=tomeDamage&&supplied==555;
            damage=weapon.gear.getBonuses().getMagicDamage()+(smoke?100:0);
            var sink=new TrainingResources.Cost(prices);
            TrainingResources.spell(sink,spell,weapon,shield,TrainingUpkeep.attacks(ticks,uptime));
            upkeep=sink.total;
        }
        boolean covers(Cast b){
            // Actual neck/tome context resolves the elemental effects.
            // Bolt class preserves chaos gauntlets; compare actual cycle lengths; secondary Twinflame damage is not XP.
            // Crab has no elemental weakness. Higher pre-bonus hit, casting
            // XP, accuracy and damage bonus are monotonic in this model.
            return book==b.book&&bolt==b.bolt&&tomeDamage==b.tomeDamage&&waterAccuracy==b.waterAccuracy
                &&smoke==b.smoke&&ticks<=b.ticks&&hit>=b.hit&&spell.baseXp>=b.spell.baseXp
                &&capital<=b.capital&&costCovers(upkeep,b.upkeep)
                &&weapon.gear.getOffensive().getMagic()>=b.weapon.gear.getOffensive().getMagic()
                &&damage>=b.damage
                &&weapon.gear.getBonuses().getPrayer()>=b.weapon.gear.getBonuses().getPrayer();
        }
    }
    static Set<Cast> casts(List<Cast> rows){
        var keep=new LinkedHashSet<Cast>();
        for(var a:rows){
            boolean dominated=false;
            for(var b:rows)if(a!=b&&b.covers(a)&&(!a.covers(b)||b.weapon.gear.getId()<a.weapon.gear.getId()||b.weapon==a.weapon&&b.spell.ordinal()<a.spell.ordinal())){
                dominated=true;break;
            }
            if(!dominated)keep.add(a);
        }
        return keep;
    }
    private static int family(Item a){
        int id=a.gear.getId();
        return ARROWS.contains(id)?1:DARTS.contains(id)?2:BOLTS.contains(id)?3:0;
    }
    static List<Item> ammo(List<Item> rows,Map<Integer,Long> prices,GearCatalog.Levels lv){
        var out=new ArrayList<Item>();
        for(var a:rows){
            int family=family(a);boolean dominated=false;
            if(family!=0&&a.eligible(lv,true))for(var b:rows){
                if(a==b||family!=family(b)||!b.eligible(lv,true))continue;
                int x=a.gear.getBonuses().getRangedStrength(),y=b.gear.getBonuses().getRangedStrength();
                double p=price(prices,a.gear.getId()),q=price(prices,b.gear.getId());
                if(y>=x&&costCovers(q,p)&&b.gear.getOffensive().getRanged()>=a.gear.getOffensive().getRanged()
                    &&b.gear.getBonuses().getPrayer()>=a.gear.getBonuses().getPrayer()
                    &&(y>x||q<p||b.gear.getId()<a.gear.getId())){dominated=true;break;}
            }
            if(!dominated)out.add(a);
        }
        return List.copyOf(out);
    }
}
