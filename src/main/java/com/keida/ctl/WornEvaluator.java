package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;

/** Pure one-kit path. No bank, price-based equipment selection or global optimizer. */
final class WornEvaluator {
    enum Status { MODELED, PARTIAL, NO_LEGAL_SETUP }
    // Lazy source profile lookup for actually equipped accessories only.
    // This map is never visible to StyleIndex or either recommendation search.
    private static final class Raw {
        static final Map<Integer,Item> ACCESSORIES=load("worn-accessory-stats.tsv");
    }
    private static Item observedAccessory(int id,GearSlot slot){
        var item=Raw.ACCESSORIES.get(id);
        return item!=null&&(slot==null||item.gear.getSlot()==slot)?item:null;
    }
    final Status status;
    final Plan plan;
    final String description;

    private WornEvaluator(Plan plan, List<String> omitted, String detail) {
        this.plan=plan;
        status=plan==null?Status.NO_LEGAL_SETUP:omitted.isEmpty()?Status.MODELED:Status.PARTIAL;
        description=detail+(omitted.isEmpty()?"":"<br>Partial · "+String.join(", ",omitted));
    }

    static WornEvaluator evaluate(EquipmentSnapshot snap, boolean range, GearCatalog.Levels lv,
            boolean potion, PrayerBonuses prayers, double uptime, int choice, Spell selected, Map<Integer,Long> quotes) {
        var kit=new EnumMap<GearSlot,Item>(GearSlot.class);
        var omitted=new ArrayList<String>();
        int primary=snap.ammo;
        if(snap.wornSlots.isEmpty()){
            // Legacy snapshots have only IDs, including the physical ammo.
            for(int id:new TreeSet<>(snap.worn)){
                var item=ITEMS.get(id);
                if(item==null||!item.eligible(lv,range)){
                    var raw=observedAccessory(id,null);
                    if(raw!=null){kit.put(raw.gear.getSlot(),raw);omitted.add("direct stats only #"+id);}
                    else if(!BLESSINGS.containsKey(id))omitted.add("omitted #"+id);
                    continue;
                }
                if(item.gear.getSlot()==GearSlot.AMMO){if(primary==0)primary=id;continue;}
                if(item.eligible(lv,range))kit.put(item.gear.getSlot(),item);
                else omitted.add("#"+id);
            }
        }else{
            for(var entry:snap.wornSlots.entrySet()){
                var slot=GearSlot.valueOf(entry.getKey().name());
                int id=entry.getValue();
                var item=range&&slot==GearSlot.WEAPON?THROWN.getOrDefault(id,ITEMS.get(id)):ITEMS.get(id);
                if(item!=null&&item.gear.getSlot()==slot&&item.eligible(lv,range))kit.put(slot,item);
                else {
                    var raw=observedAccessory(id,slot);
                    if(raw!=null){kit.put(slot,raw);omitted.add("direct stats only #"+id);}
                    else omitted.add("omitted "+slot+" #"+id);
                }
            }
        }
        var w=kit.get(GearSlot.WEAPON);
        if(w==null)return new WornEvaluator(null,omitted,"No eligible worn weapon");
        for(var slot:new ArrayList<>(kit.keySet())){
            var item=kit.get(slot);
            if(supportsWeapon(item,w,range))continue;
            var raw=observedAccessory(item.gear.getId(),slot);
            if(raw!=null){kit.put(slot,raw);omitted.add("direct stats only #"+item.gear.getId());}
            else{kit.remove(slot);omitted.add("omitted "+slot+" #"+item.gear.getId());}
        }
        String supply="";
        if(range&&w.blowpipe()){
            var dart=choice==0?ITEMS.values().stream()
                .filter(a->a.gear.getSlot()==GearSlot.AMMO&&a.eligible(lv,true)&&compatibleAmmo(a,w))
                .max(Comparator.comparingInt(a->a.gear.getBonuses().getRangedStrength())).orElse(null):ITEMS.get(choice);
            if(dart==null||!compatibleAmmo(dart,w))return new WornEvaluator(null,omitted,"No compatible dart");
            kit.put(GearSlot.AMMO,dart);supply="<br>Assumed loaded darts";
        }else if((range||w.salamander())&&!w.selfAmmo()){
            var ammo=wornProjectile(w,kit.get(GearSlot.CAPE),primary,lv.extra.getOrDefault("ctl_quiver_ammo_id",0),choice);
            if(ammo==null)return new WornEvaluator(null,omitted,"Check worn ammo or fuel");
            kit.put(GearSlot.AMMO,ammo);supply=ammo.gear.getId()==primary?"<br>Equipped projectile":"<br>Quiver secondary ammo";
        }
        if(primary!=0&&!BLESSINGS.containsKey(primary)&&!kit.containsKey(GearSlot.AMMO))omitted.add("AMMO #"+primary);
        Plan best=null;
        if(range||w.powered()){
            if(range||selected==null)best=score(kit,range,lv,potion,prayers,uptime,null,0,quotes);
        }else{
            supply="<br>Assumed spell";
            for(var spell:Spell.values()){
                if(selected!=null?spell!=selected:spell.manualSupply()||spell.manualCast(w))continue;
                var next=score(kit,false,lv,potion,prayers,uptime,spell,0,quotes);
                if(better(next,best))best=next;
            }
        }
        return new WornEvaluator(best,omitted,best==null?"No legal worn setup for selection":
            "Worn · modeled estimate"+supply+(potion||prayers!=PrayerBonuses.NONE||lv.extra.getOrDefault("ctl_atlatl_boost",0)>0?"<br>Assumed boosts":""));
    }
}
