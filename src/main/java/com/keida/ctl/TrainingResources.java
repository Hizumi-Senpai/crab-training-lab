package com.keida.ctl;

import java.util.*;
import com.bestdps.data.GearSlot;
import com.bestdps.data.GearItem;
import com.bestdps.calc.DpsCalculator;
import com.bestdps.calc.Loadout;
import static com.keida.ctl.OtherStyleOptimizer.*;

/** Defines the supported recurring cost assumptions; separate expected
 * replenishment quantities from ready-to-use internal charges.
 * Two sinks share the same recipes: a cost accumulator for scoring and a detailed ledger on demand. */
final class TrainingResources {
    private TrainingResources(){}
    interface Sink {
        Sink item(int id,String name,double rate);
        Sink pool(String key,String name,double rate);
        default Sink ready(int id,String name,double rate){return this;}
        default Sink readyPool(String key,String name,double rate){return this;}
        Sink caveat(String text);
        Sink gp(double rate);
        Sink unknown(String text);
    }
    static final class Cost implements Sink {
        private final Map<Integer,Long> prices;
        double total;
        Cost(Map<Integer,Long> prices){this.prices=prices;}
        public Cost item(int id,String name,double rate){if(rate!=0)total+=rate*price(prices,id);return this;}
        public Cost pool(String key,String name,double rate){return this;}
        public Cost caveat(String text){return this;}
        public Cost gp(double rate){total+=rate;return this;}
        public Cost unknown(String text){total=Double.NaN;return this;}
    }
    static double styleCost(Map<GearSlot,Item> kit,boolean range,GearCatalog.Levels lv,boolean potion,double uptime,
                            int ticks,Spell spell,Map<Integer,Long> prices,Loadout loadout){
        var out=new Cost(prices);
        style(out,kit,range,lv,potion,uptime,ticks,spell,prices,loadout);
        return out.total;
    }
    static ResourceLedger style(Plan p,boolean range,GearCatalog.Levels lv,boolean potion,double uptime,Map<Integer,Long> prices){
        var out=new ResourceLedger();
        var gear=new EnumMap<GearSlot,GearItem>(GearSlot.class);p.kit.forEach((k,v)->gear.put(k,v.gear));
        style(out,p.kit,range,lv,potion,uptime,p.result.getAttackSpeed(),p.spell,prices,new Loadout(gear));
        String note=ReleaseModelNotes.style(p);
        if(!note.isEmpty())out.caveat("Unverified: "+note);
        return out;
    }
    private static void style(Sink out,Map<GearSlot,Item> kit,boolean range,GearCatalog.Levels lv,boolean potion,
                              double uptime,int ticks,Spell spell,Map<Integer,Long> prices,Loadout loadout){
        var w=kit.get(GearSlot.WEAPON);
        int id=w.gear.getId();
        double a=TrainingUpkeep.attacks(ticks,uptime);
        if(range){
            var ammo=kit.get(GearSlot.AMMO);var cape=kit.get(GearSlot.CAPE);
            if(w.selfAmmo()){
                if(w.thrown())out.item(id,w.gear.getName(),a*(w.chin()?1:recovery(cape,lv))).ready(id,w.gear.getName(),a);
                else if(w.revenantBow())out.item(21820,"Revenant ether",a).pool("weapon","Loaded weapon charges",a);
                else if(id==28922)out.item(28924,"Sunfire splinters",a).pool("weapon","Loaded weapon charges",a);
                else if(id==25865||id==23983)out.item(23959,"Enhanced crystal teleport seed equivalent",a/15000).pool("weapon","Loaded crystal weapon charges",a)
                    .caveat("Crystal seed quantity is a prorated exchange valuation, not directly usable ammunition.");
                else if(id!=28919&&id!=25867&&!w.corruptedBow())out.unknown("Weapon resource consumption is not modeled.");
            }else if(ammo!=null){
                double loss=ammo.gear.getId()==4740||w.salamander()?1:recovery(cape,lv);
                boolean hopper=hopperApplies(kit);
                double shots=a*(w.gear.getNormalizedName().equals("dark bow")?2:hopper?1+DpsCalculator.HOPPER_CHANCE:1);
                out.item(ammo.gear.getId(),ammo.gear.getName(),shots*loss);
                if(hopper)out.caveat("Hopper: estimated extra-shot damage/accuracy rounding and one additional bolt per proc; AFK budgets two bolts per cycle. Live verification pending.");
                if(w.blowpipe())out.pool("darts","Loaded darts (expected losses)",a*loss).readyPool("darts","Loaded darts (no recovery credit)",shots);
                else out.ready(ammo.gear.getId(),ammo.gear.getName(),hopper?2*a:shots);
                if(w.blowpipe()&&!w.woodenPipe())out.item(12934,"Zulrah's scales",a*2/3).pool("scales","Loaded scales (expected use)",a*2/3)
                    .readyPool("scales","Loaded scales (no random savings credited)",a);
                if(id==27610||id==30434)out.item(27616,"Ancient essence",a).pool("weapon","Loaded weapon charges",a);
                if(cape!=null&&cape.gear.getId()==28951&&!w.venator()){
                    if(DpsCalculator.quiverApplies(loadout)){double rate=hopper?shots/3:a/3;out.item(28924,"Sunfire splinters",rate).pool("quiver","Loaded quiver splinters",rate);if(hopper)out.readyPool("quiver","Hopper quiver splinters (conservative)",2*a);}
                }
            }
            long pieces=crystalArmourPieces(kit);int hits=lv.extra.getOrDefault("ctl_crystal_hits",-1);
            if(pieces>0){
                if(hits<0&&uptime>0)out.unknown("Crystal armour incoming-hit rate is unknown.");
                else {
                    out.item(23959,"Enhanced crystal teleport seed equivalent",pieces*hits*uptime/15000)
                        .caveat("Crystal armour charge expenditure uses assumed incoming hits; remaining charge pools are separate.");
                    if(hits>0&&uptime>0)for(var piece:kit.values()){
                        String name=piece.gear.getNormalizedName();
                        if(name.startsWith("crystal helm")||name.startsWith("crystal body")||name.startsWith("crystal legs"))
                            out.readyPool("crystal:"+piece.gear.getId(),piece.gear.getName()+" remaining charges (assumed hit rate)",hits*uptime);
                    }
                }
            }
            if(skillCapeRecovery(cape))out.caveat("Ranging / Max cape ammo recovery uses manually selected Vorkath head upgrade (72% default, 80% upgraded).");
            out.caveat("Ammo rates are expected losses after assumed recovery, not guaranteed shot counts. Hidden quiver/blowpipe contents are not counted.");
        }else if(w.salamander()){
            var ammo=kit.get(GearSlot.AMMO);out.item(ammo.gear.getId(),ammo.gear.getName(),a).ready(ammo.gear.getId(),ammo.gear.getName(),a);
        }else if(spell!=null){
            spell(out,spell,w,kit.get(GearSlot.SHIELD),a);
            if(spell.charge(lv,kit))charge(out,w,kit.get(GearSlot.SHIELD),3600.0/420*uptime);
            if(id==12904)out.item(12934,"Zulrah's scales",600*uptime);
            if(w.gear.getNormalizedName().startsWith("iban's staff"))out.pool("weapon","Remaining Iban Blast charges",a)
                .caveat("Free recharge trips and downtime are not modeled.");
        }else{
            out.pool("weapon","Remaining loaded casts",a);
            switch(id){
                case 11905:case 11907:case 22288:case 33326:case 33323:case 33322:
                    runes(out,a,560,1,562,1,554,5);out.gp(a*10).caveat("Trident also requires 10 GP per cast.");break;
                case 12899:case 22292:case 33318:case 33314:
                    runes(out,a,560,1,562,1,554,5,12934,1);break;
                case 22323:case 25731:runes(out,a,565,2);break;
                case 27275:runes(out,a,566,2,562,5);break;
                case 22555:case 27665:runes(out,a,21820,1);break;
                case 28585:runes(out,a,562,2,557,5);break;
                case 34725:runes(out,a,9075,3,561,2);break;
                case 31113:
                    ayak(out,a,prices);
                    out.caveat("Eye uses the cheaper known charge recipe, not an inventory-optimized mixture.");break;
                default:out.unknown("Powered weapon charge recipe is not modeled.");
            }
        }
        if(w.atlatl()&&lv.extra.getOrDefault("ctl_atlatl_boost",0)>0)out.item(23685,"Divine super combat potion(4) equivalent",3);
        if(potion)out.item(range?23733:23745,range?"Divine ranging potion(4) equivalent":"Divine magic potion(4) equivalent",3);
        out.gp(kit.values().stream().filter(i->i.gear.getNormalizedName().startsWith(range?"eclipse moon ":"blue moon ")).filter(i->i.gear.getSlot()!=GearSlot.WEAPON).count()*1500000.0/45*uptime);
        out.gp(barrowsRepair(kit,uptime));
        if(damned(kit))out.unknown("Amulet of the damned degradation is unknown.");
        out.caveat("Replacement materials and loaded charge pools are alternative views, not additive attack capacity. Repairs and other GP-only costs remain in upkeep.");
    }
    static void charge(Sink out,Item staff,Item shield,double casts){
        for(int rune:new int[]{556,554,565})if(rune!=tomeRune(shield)&&!suppliesRune(staff,rune))out.item(rune,runeName(rune),3*casts);
    }
    static void ayak(Sink out,double casts,Map<Integer,Long> prices){
        double tears=price(prices,31111),r=2*price(prices,560)+price(prices,562);
        if(Double.isFinite(tears)&&(!Double.isFinite(r)||tears<=r))runes(out,casts,31111,1);
        else if(Double.isFinite(r))runes(out,casts,560,2,562,1);
        else runes(out,casts,31111,1).caveat("No charge quotes: tear recipe used as a physical-demand fallback; rune alternative not optimized.");
    }
    static void spell(Sink out,Spell spell,Item staff,Item shield,double casts){
        int supplied=tomeRune(shield),id=staff.gear.getId();
        double consume=id==21006?.85:Set.of(11791,12902,12904,22296,24144).contains(id)?.875:1;
        for(var e:spell.runes().entrySet()){
            int rune=e.getKey();
            if(spell.fireSupply==2&&rune==554)out.item(28929,"Sunfire rune",casts*e.getValue()*consume).ready(28929,"Sunfire rune",casts*e.getValue());
            else if(rune!=supplied&&!suppliesRune(staff,rune))out.item(rune,runeName(rune),casts*e.getValue()*consume).ready(rune,runeName(rune),casts*e.getValue());
        }
        if(id==27788||id==27679)out.item(21820,"Revenant ether",casts).pool("weapon","Loaded weapon charges",casts);
        String element=spell.stats.getElement();
        if(supplied!=0&&(supplied==554&&element.equals("fire")||supplied==555&&element.equals("water")||supplied==557&&element.equals("earth")))
            out.item(spell.fireSupply==1?28931:tomePage(shield.gear.getId()),"Tome pages",casts/20).pool("tome","Loaded tome charges",casts);
    }
    static ResourceLedger melee(CrabOptimizer.Result p,double uptime,boolean potion,boolean divine,double doses){
        var out=new ResourceLedger();meleeWeapon(out,p,uptime);
        if(potion)out.item(divine?23685:12695,divine?"Divine super combat potion(4) equivalent":"Super combat potion(4) equivalent",doses/4);
        out.caveat("Replacement materials and loaded charges are separate. Repair and unmodeled degradation remain outside this quantity estimate.");
        return out;
    }
    static double meleeWeaponCost(CrabOptimizer.Result kit,double uptime,TrainingUpkeep.Prices p){
        var cost=new Cost(p.weaponPrices());meleeWeapon(cost,kit,uptime);return cost.total;
    }
    private static void meleeWeapon(Sink out,CrabOptimizer.Result kit,double uptime){
        var w=kit.gear.get(0).entry;
        double a=TrainingUpkeep.attacks(kit.ticks,uptime);
        if(GearCatalog.chargedObligator(w)&&!kit.style.name.equals("Smash")){
            obligator(out,a);out.caveat("Unverified: Obligator Thrust damage rounding and charge consumption require live validation.");
        }
        else if(GearCatalog.chargedScythe(w)){
            double expected=a*CrabOptimizer.scytheChargeProbability(kit.accuracy,kit.maxHit);
            scythe(out,expected);
            out.readyPool("weapon","Loaded Scythe charges (no miss savings credited)",a)
                .caveat("Scythe expected consumption uses independent damage rolls on Gemstone Crab; AFK reserves one charge per attack. Live verification pending.");
        }
        else if(GearCatalog.chargedSaeldor(w)||w.id==23987)out.item(23959,"Enhanced crystal teleport seed equivalent",a/15000)
            .pool("weapon","Loaded crystal weapon charges",a)
            .caveat("Crystal seed equivalent is prorated replacement valuation; progression uses actual whole shards.");
        else if(w.name.toLowerCase(Locale.ROOT).contains("abyssal tentacle"))tentacle(out,a);
        else fuel(out,w,a);
    }
    static void fuel(Sink out,GearCatalog.Entry w,double attacks){
        int tar=GearCatalog.fuel(w);
        if(tar!=0)out.item(tar,runeName(tar),attacks).ready(tar,runeName(tar),attacks);
        else if(GearCatalog.chargedChainmace(w))out.item(21820,"Revenant ether",attacks).pool("weapon","Loaded weapon charges",attacks);
    }
    static void obligator(Sink out,double attacks){
        runes(out,attacks,34669,1.0/30,561,2,560,2).pool("weapon","Loaded weapon charges",attacks);
    }
    static void scythe(Sink out,double attacks){
        runes(out,attacks,565,2,22446,.01).pool("weapon","Loaded weapon charges",attacks);
    }
    static void tentacle(Sink out,double attacks){
        out.item(4151,"Abyssal whip equivalent",attacks/10000).pool("weapon","Remaining tentacle attacks",attacks);
    }
    private static Sink runes(Sink out,double casts,double... pairs){
        for(int j=0;j<pairs.length;j+=2){int id=(int)pairs[j];out.item(id,runeName(id),casts*pairs[j+1]);}
        return out;
    }
    static String runeName(int id){
        switch(id){
            case 554:return "Fire rune";case 555:return "Water rune";case 556:return "Air rune";case 557:return "Earth rune";
            case 558:return "Mind rune";case 560:return "Death rune";case 561:return "Nature rune";case 562:return "Chaos rune";
            case 565:return "Blood rune";case 566:return "Soul rune";case 9075:return "Astral rune";case 21880:return "Wrath rune";
            case 12934:return "Zulrah's scales";case 21820:return "Revenant ether";case 34669:return "Ascension shard";case 22446:return "Vial of blood";
            case 31111:return "Demon tear";case 10142:return "Guam tar";case 10143:return "Marrentill tar";case 10144:return "Tarromin tar";case 10145:return "Harralander tar";case 28837:return "Irit tar";
            default:return "Item "+id;
        }
    }
}
