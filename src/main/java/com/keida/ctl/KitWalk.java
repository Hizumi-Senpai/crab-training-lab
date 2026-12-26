package com.keida.ctl;

import com.bestdps.data.GearSlot;
import com.keida.ctl.CrabOptimizer.Gear;
import com.keida.ctl.GearCatalog.Slot;
import com.keida.ctl.OtherStyleOptimizer.Item;
import java.util.*;
import java.util.function.*;

/** Visits every affordable kit of a prepared pool, up to a work limit.
 * Once exhausted, results are incomplete and must not be shown as winners. */
abstract class KitWalk {
    final long limit,capital;
    long visited;
    boolean exhausted;
    KitWalk(long limit,long capital){
        if(limit<=0||capital<0)throw new IllegalArgumentException("invalid generation bounds");
        this.limit=limit;this.capital=capital;
    }
    final boolean visit(){
        OtherStyleOptimizer.checkCancelled();
        if(visited>=limit){exhausted=true;return false;}
        visited++;return true;
    }
    /** @param kit starts with the weapon; a null choice leaves its slot empty */
    private <T> void walk(List<T> kit,List<List<T>> slots,int depth,long cost,ToLongFunction<T> price,ObjLongConsumer<List<T>> leaf){
        if(!visit())return;
        if(depth==slots.size()){leaf.accept(kit,cost);return;}
        for(T item:slots.get(depth)){
            if(exhausted)return;
            long next=item==null?cost:CraftingLedger.add(cost,price.applyAsLong(item));
            if(item!=null&&(next==Long.MAX_VALUE||next>capital))continue;
            if(item!=null)kit.add(item);
            walk(kit,slots,depth+1,next,price,leaf);
            if(item!=null)kit.remove(kit.size()-1);
        }
    }
    final void melee(Map<Slot,List<Gear>> slots,ToLongFunction<Gear> price,ObjLongConsumer<List<Gear>> leaf){
        for(var w:slots.getOrDefault(Slot.WEAPON,List.of())){
            if(!visit())return;
            var rows=new ArrayList<List<Gear>>();
            slots.forEach((slot,row)->{if(slot!=Slot.WEAPON&&!(slot==Slot.SHIELD&&w.entry.twoHanded))rows.add(row);});
            walk(new ArrayList<>(List.of(w)),rows,0,price.applyAsLong(w),price,leaf);
            if(exhausted)return;
        }
    }
    interface Attack {void visit(Map<GearSlot,Item> kit,Spell spell,long cost);}
    /** @param usable which projectile a weapon may use @param choices the worthwhile items of a slot for a weapon */
    final void style(Map<GearSlot,List<Item>> slots,boolean range,GearCatalog.Levels lv,int selectedAmmo,Spell selectedSpell,BiPredicate<Item,Item> usable,
            BiFunction<Item,List<Item>,List<Item>> choices,ToLongFunction<Item> price,Attack attack){
        for(var w:slots.getOrDefault(GearSlot.WEAPON,List.of())){
            if(!visit())return;
            if(OtherStyleOptimizer.defenceTraining(lv)&&w.salamander()||range&&w.selfAmmo()&&selectedAmmo!=0)continue;
            var ammo=new ArrayList<Item>();
            if(range&&!w.selfAmmo()||w.salamander()){
                for(var a:StyleIndex.of(range).projectiles(w))if((!range||selectedAmmo==0||selectedAmmo==a.id)&&usable.test(w,a))ammo.add(a);
                if(ammo.isEmpty())continue;
            }
            var spells=range?List.<Spell>of():StyleIndex.casts(w,lv,selectedSpell);
            if(!range&&(w.powered()?selectedSpell!=null:spells.isEmpty()))continue;
            var rows=new ArrayList<List<Item>>();
            slots.forEach((slot,all)->{
                if(slot==GearSlot.WEAPON||slot==GearSlot.AMMO||slot==GearSlot.SHIELD&&w.gear.isTwoHanded())return;
                var row=new ArrayList<Item>();for(var i:all)if(OtherStyleOptimizer.supportsWeapon(i,w,range))row.add(i);
                rows.add(choices.apply(w,row));
            });
            walk(new ArrayList<>(List.of(w)),rows,0,price.applyAsLong(w),price,(items,cost)->{
                var kit=new EnumMap<GearSlot,Item>(GearSlot.class);for(var i:items)kit.put(i.slot,i);
                if(ammo.isEmpty()&&spells.isEmpty())attack.visit(kit,null,cost);
                for(var a:ammo)if(!exhausted){kit.put(GearSlot.AMMO,a);attack.visit(kit,null,cost);}
                if(ammo.isEmpty())for(var spell:spells)if(!exhausted)attack.visit(kit,spell,cost);
            });
            if(exhausted)return;
        }
    }
}
