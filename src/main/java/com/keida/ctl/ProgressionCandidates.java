package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;
import static com.keida.ctl.StyleAcquisition.*;

/** Adapters for explicit, curated complete kits; not a full-catalog generator.
 * Purchase IDs must be independently confirmed direct, tradeable gear.
 * Recipes, initial charge pools and transformed states are not purchased here.
 */
final class ProgressionCandidates {
    private ProgressionCandidates(){}
    static ProgressionSearch.Rate resourceRate(double xp,ResourceLedger ledger,double extraGp){
        return resourceRate(xp,ledger,extraGp,0);
    }
    static ProgressionSearch.Rate resourceRate(double xp,ResourceLedger ledger,double extraGp,int weaponId){
        var physical=new HashMap<Integer,Double>();
        for(var line:ledger.lines())if(line.physical){
            if(!Double.isFinite(line.rate)||line.rate<0)return new ProgressionSearch.Rate(xp,Double.NaN,Map.of());
            physical.merge(line.itemId,line.rate,Double::sum);
        }
        return new ProgressionSearch.Rate(xp,ledger.gpOnlyRate()+extraGp,physical,PrepaidCharges.use(weaponId,ledger));
    }
    static boolean directStyle(Item item,Set<Integer> ids){
        int id=item.gear.getId();
        return ids.contains(id)&&!item.ownedOnly()&&!CraftingLedger.recipe(id)&&
            (!knownZero(id)||StaffRecipes.supported(id))&&!chargeable(id)&&!etherSceptre(id);
    }
    static boolean acquirableStyle(Item item,Set<Integer> ids){
        return directStyle(item,ids)||ids.contains(item.gear.getId())&&(ProgressionAcquisition.starter(item.gear.getId())!=null||PrepaidCharges.tome(item.gear.getId())||ProgressionAcquisition.sharedRecipe(item.gear.getId()));
    }
    static boolean directMelee(GearCatalog.Entry e,Set<Integer> ids){
        return ids.contains(e.id)&&!ProgressionAcquisition.enhancedCrystal(e.id)&&!ProgressionAcquisition.legacyCrystalWeapon(e.id)&&GearCatalog.purchaseId(e)==e.id&&GearCatalog.voidPiece(e)==0&&
            !GearCatalog.chargedChainmace(e)&&!(e.id>=31091&&e.id<=31097)&&
            !e.name.toLowerCase(Locale.ROOT).contains("abyssal tentacle");
    }
    static boolean acquirableMelee(GearCatalog.Entry e,Set<Integer> ids){
        return directMelee(e,ids)||ids.contains(e.id)&&(GearCatalog.chargedScythe(e)||e.id==34715||ProgressionAcquisition.enhancedCrystal(e.id)||ProgressionAcquisition.legacyCrystalWeapon(e.id)||StyleAcquisition.treadsMask(e.id)>0);
    }
    static final class PrayerScenario {
        static final PrayerScenario NONE=new PrayerScenario(0,0,false);
        final int points,drain;final boolean inventoryBoost;final double manualDoses;
        PrayerScenario(int points,int drain,boolean inventoryBoost){
            this(points,drain,inventoryBoost,0);
        }
        PrayerScenario(int points,int drain,boolean inventoryBoost,double manualDoses){
            if(!Double.isFinite(manualDoses)||manualDoses<0)throw new IllegalArgumentException("prayer doses");
            this.points=points;this.drain=drain;this.inventoryBoost=inventoryBoost;this.manualDoses=manualDoses;
        }
        void add(ResourceLedger ledger,int bonus,boolean equippedBoost){
            if(drain==0&&manualDoses==0)return;
            double doses=manualDoses>0?manualDoses:PrayerSupply.dosesPerHour(points,drain,bonus,inventoryBoost||equippedBoost);
            ledger.item(2434,"Prayer potion(4) equivalent",doses/4);
        }
    }
    static ProgressionSearch.Kit style(String id,Map<GearSlot,Item> kit,Spell spell,RangedStance stance,
            GearCatalog.Levels base,boolean range,boolean potion,PrayerBonuses prayers,double uptime,
            Map<Integer,Long> prices,Set<Integer> directPurchaseIds,double extraGp){
        return style(id,kit,spell,stance,base,range,potion,prayers,uptime,prices,directPurchaseIds,extraGp,PrayerScenario.NONE);
    }
    static ProgressionSearch.Kit style(String id,Map<GearSlot,Item> kit,Spell spell,RangedStance stance,
            GearCatalog.Levels base,boolean range,boolean potion,PrayerBonuses prayers,double uptime,
            Map<Integer,Long> prices,Set<Integer> directPurchaseIds,double extraGp,PrayerScenario restoration){
        var frozen=Map.copyOf(kit);var quotes=Map.copyOf(prices);
        var w=frozen.get(GearSlot.WEAPON);
        if(w==null||w.thrown())throw new IllegalArgumentException("missing weapon or consumable weapon");
        var gear=new HashSet<Integer>();var required=new HashSet<Integer>();
        for(var e:frozen.entrySet()){
            var item=e.getValue();int itemId=item.gear.getId();
            if(item.gear.getSlot()!=e.getKey())throw new IllegalArgumentException("invalid slot");
            if(e.getKey()==GearSlot.AMMO)continue;
            gear.add(itemId);
            if(!acquirableStyle(item,directPurchaseIds))required.add(itemId);
        }
        var skill=defenceTraining(base)?TrainingMath.Skill.DEFENCE:range?TrainingMath.Skill.RANGED:TrainingMath.Skill.MAGIC;
        var starter=w.gear.getId()==12926&&frozen.containsKey(GearSlot.AMMO)?
            Map.of(w.gear.getId(),Map.of(frozen.get(GearSlot.AMMO).gear.getId(),1.0)):
            Map.<Integer,Map<Integer,Double>>of();
        return new ProgressionSearch.Kit(id,gear,required,level->{
            var lv=LevelProjection.at(base,skill,level);
            var plan=score(frozen,range,lv,potion,prayers,uptime,spell,0,quotes,false,stance);
            if(plan==null)return null;
            var ledger=TrainingResources.style(plan,range,lv,potion,uptime,quotes);
            int bonus=frozen.values().stream().mapToInt(i->i.gear.getBonuses().getPrayer()).sum();
            restoration.add(ledger,bonus,frozen.values().stream().anyMatch(i->PrayerSupply.equippedBoost(i.gear.getId())));
            return styleRate(plan,ledger,lv,range,uptime,extraGp);

        },starter);
    }
    static ProgressionSearch.Rate styleRate(Plan plan,ResourceLedger ledger,GearCatalog.Levels lv,boolean range,double uptime,double extraGp){
        int id=plan.kit.get(GearSlot.WEAPON).gear.getId();
        var base=resourceRate(plan.xp,ledger,extraGp,PrepaidCharges.crystal(id)?0:id);
        if(!base.known())return base;
        var physical=new HashMap<>(base.physical);var uses=new ArrayList<ProgressionSearch.ChargeUse>();
        if(range&&PrepaidCharges.pipe(id)){
            var ammo=plan.kit.get(GearSlot.AMMO);
            for(var line:ledger.lines())if(line.key.equals("pool:scales")||line.key.equals("pool:darts")){
                int material=line.key.equals("pool:scales")?12934:ammo.gear.getId();
                if(line.rate>0)uses.add(new ProgressionSearch.ChargeUse(id,PrepaidCharges.key(id,material),line.rate,Map.of(material,1.0),0));
            }
        }
        if(!range){
            var shield=plan.kit.get(GearSlot.SHIELD);
            if(shield!=null&&PrepaidCharges.tome(shield.gear.getId())){
                int tome=shield.gear.getId();
                int page=plan.spell!=null&&plan.spell.fireSupply==1?28931:tomePage(tome);
                for(var line:ledger.lines())if(line.key.equals("pool:tome")&&line.rate>0)
                    uses.add(new ProgressionSearch.ChargeUse(tome,PrepaidCharges.tomeKey(tome,page),line.rate,Map.of(page,.05),0));
            }
        }
        if(range){
            double attacks=TrainingUpkeep.attacks(plan.result.getAttackSpeed(),uptime);
            int hits=lv.extra.getOrDefault("ctl_crystal_hits",-1);
            double shards=0;
            for(var i:plan.kit.values())if(PrepaidCharges.crystal(i.gear.getId())){
                if(lv.extra.getOrDefault("elves",0)<=0)return new ProgressionSearch.Rate(plan.xp,Double.NaN,Map.of());
                double rate=i.gear.getSlot()==GearSlot.WEAPON?attacks:hits*uptime;
                if(rate<0)return new ProgressionSearch.Rate(plan.xp,Double.NaN,Map.of());
                if(rate>0){uses.add(new ProgressionSearch.ChargeUse(i.gear.getId(),rate,Map.of(CraftingLedger.SHARDS,.01),0));shards+=rate/100;}
            }
            // Replace the economic seed-equivalent valuation with real
            // physical shard demand. No fractional seed exchange assumed.
            physical.remove(23959);if(shards>0)physical.put(CraftingLedger.SHARDS,shards);
        }
        return new ProgressionSearch.Rate(plan.xp,base.gpOnly,physical,base.charge,uses);
    }
    static ProgressionSearch.Kit melee(String id,List<CrabOptimizer.Gear> kit,GearCatalog.Style stance,
            GearCatalog.Levels base,TrainingMath.Skill skill,double uptime,CrabOptimizer.Boost boost,
            Set<Integer> directPurchaseIds,boolean divine,double potionDoses,double extraGp){
        return melee(id,kit,stance,base,skill,uptime,boost,directPurchaseIds,divine,potionDoses,extraGp,PrayerScenario.NONE);
    }
    static ProgressionSearch.Kit melee(String id,List<CrabOptimizer.Gear> kit,GearCatalog.Style stance,
            GearCatalog.Levels base,TrainingMath.Skill skill,double uptime,CrabOptimizer.Boost boost,
            Set<Integer> directPurchaseIds,boolean divine,double potionDoses,double extraGp,PrayerScenario restoration){
        var frozen=List.copyOf(kit);
        if(frozen.isEmpty())throw new IllegalArgumentException("missing weapon");
        var weapon=frozen.get(0).entry;
        if(weapon.slot!=GearCatalog.Slot.WEAPON||!weapon.styles.contains(stance)||stance.stance.share(skill)==0)
            throw new IllegalArgumentException("invalid stance");
        var gear=new HashSet<Integer>();var required=new HashSet<Integer>();
        var slots=EnumSet.noneOf(GearCatalog.Slot.class);
        for(var g:frozen){
            var e=g.entry;
            if(!slots.add(e.slot)||weapon.twoHanded&&e.slot==GearCatalog.Slot.SHIELD)
                throw new IllegalArgumentException("invalid slots");
            gear.add(e.id);
            if(!acquirableMelee(e,directPurchaseIds))
                required.add(e.id);
        }
        return new ProgressionSearch.Kit(id,gear,required,level->{
            var lv=LevelProjection.at(base,skill,level);
            if(frozen.stream().anyMatch(g->!lv.permits(g.entry)))return null;
            var result=CrabOptimizer.score(frozen,stance,lv,skill,uptime,boost);
            int moon=(int)frozen.stream().filter(g->g.entry.moon&&g.entry.slot!=GearCatalog.Slot.WEAPON).count();
            double repairs=TrainingUpkeep.moonArmour(moon,uptime)+TrainingUpkeep.barrows(frozen,uptime);
            var ledger=TrainingResources.melee(result,uptime,boost.potion,divine,potionDoses);
            restoration.add(ledger,frozen.stream().mapToInt(g->g.prayer).sum(),frozen.stream().anyMatch(g->PrayerSupply.equippedBoost(g.entry.id)));
            if(GearCatalog.chargedSaeldor(weapon)||weapon.id==23987){
                if(weapon.id==23987&&lv.extra.getOrDefault("elves",0)<=0)return new ProgressionSearch.Rate(result.xp,Double.NaN,Map.of());
                var baseRate=resourceRate(result.xp,ledger,extraGp+repairs,0);
                var physical=new HashMap<>(baseRate.physical);
                double attacks=TrainingUpkeep.attacks(result.ticks,uptime);
                physical.remove(23959);if(attacks>0)physical.put(CraftingLedger.SHARDS,attacks/100);
                return new ProgressionSearch.Rate(result.xp,baseRate.gpOnly,physical,PrepaidCharges.use(weapon.id,ledger));
            }
            return resourceRate(result.xp,ledger,extraGp+repairs,weapon.id);
        });
    }
}
