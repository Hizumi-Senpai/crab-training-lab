package com.keida.ctl;

import java.util.Map;
import java.util.Set;

/** Shared level/unlock rules. Preview relaxes skill levels, not quest or state flags.
 * Requirements remain style-specific source records until each profile is reviewed.
 */
final class EquipmentRequirements {
    private EquipmentRequirements(){}
    private static final Set<String> SKILLS=Set.of("attack","strength","defence","ranged","magic","hitpoints",
        "prayer","agility","slayer","mining","woodcutting","fishing","hunter","thieving","runecraft",
        "herblore","crafting","fletching","construction","smithing","cooking","firemaking","farming","sailing");
    static int actual(GearCatalog.Levels l,String key){
        switch(key){
            case "attack":return l.attack;
            case "strength":return l.strength;
            case "defence":return l.defence;
            case "ranged":return l.ranged;
            case "magic":return l.magic;
            case "hitpoints":return l.hp;
            default:return l.extra.getOrDefault(key,0);
        }
    }
    static boolean permits(GearCatalog.Levels l,int a,int s,int d,int r,int m,int h,Map<String,Integer> extra,boolean preview){
        if(!preview&&(l.attack<a||l.strength<s||l.defence<d||l.ranged<r||l.magic<m||l.hp<h))return false;
        for(var e:extra.entrySet())if(!(preview&&SKILLS.contains(e.getKey()))&&actual(l,e.getKey())<e.getValue())return false;
        return true;
    }
}
