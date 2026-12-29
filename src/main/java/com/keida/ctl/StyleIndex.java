package com.keida.ctl;

import com.bestdps.data.GearSlot;
import java.util.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;

/**
 * Immutable v1 adapter over the two checksummed style tables. Item contains the
 * actual ID, requirements, policy and profile. Thrown weapon and ammo rows can
 * share an ID, so a context row (not an ID or alias) identifies a profile.
 * Prices, player state and unlock decisions never enter this index.
 */
final class StyleIndex {
    static final StyleIndex RANGED=new StyleIndex(true);
    static final StyleIndex MAGIC=new StyleIndex(false);
    static StyleIndex of(boolean range){return range?RANGED:MAGIC;}

    final List<Item> ordered;
    private final Map<GearSlot,List<Item>> slots;
    private final Map<Item,List<Item>> projectiles;

    private StyleIndex(boolean range){
        var rows=new ArrayList<>(ITEMS.values());
        if(range)rows.addAll(THROWN.values());
        rows.removeIf(i->!i.matches(range));
        ordered=List.copyOf(rows);
        var groups=new EnumMap<GearSlot,List<Item>>(GearSlot.class);
        for(var row:rows)groups.computeIfAbsent(row.slot,k->new ArrayList<>()).add(row);
        groups.replaceAll((s,list)->List.copyOf(list));
        slots=Collections.unmodifiableMap(groups);
        var edges=new HashMap<Item,List<Item>>();
        for(var weapon:slot(GearSlot.WEAPON)){
            if(!range&&!weapon.salamander()||weapon.selfAmmo())continue;
            var compatible=new ArrayList<Item>();
            for(var ammo:slot(GearSlot.AMMO))if(compatibleAmmo(ammo,weapon))compatible.add(ammo);
            edges.put(weapon,List.copyOf(compatible));
        }
        projectiles=Map.copyOf(edges);
    }
    List<Item> slot(GearSlot slot){return slots.getOrDefault(slot,List.of());}
    List<Item> projectiles(Item weapon){return projectiles.getOrDefault(weapon,List.of());}

    // Keep equipment-sensitive decisions (Ahrim, charged tome, cape) in score.
    static List<Spell> casts(Item weapon,GearCatalog.Levels lv,Spell selected){
        if(weapon.powered())return List.of();
        if(selected!=null)return selected.unlocked(lv)?List.of(selected):List.of();
        var spells=new ArrayList<Spell>();
        for(var spell:Spell.values()){
            if(spell.manualSupply()||spell.manualCast(weapon)||!spell.unlocked(lv))continue;
            if(spell.ancient()&&!weapon.ancientStaff()&&!weapon.plainName.startsWith("ahrim's "))continue;
            spells.add(spell);
        }
        spells.sort(Comparator.comparingDouble(spell->-spell.stats.getMaxHit()-spell.baseXp));
        return List.copyOf(spells);
    }
}
