package com.keida.ctl;

import java.util.*;
import static com.keida.ctl.GearCatalog.*;

/** Explain actual model inputs and ownership; never invent a reason for a tie. */
final class GearExplanation {
    private GearExplanation(){}
    private static boolean contains(Set<Integer> ids,int id){
        int canonical=equivalentId(id);
        return ids.stream().anyMatch(i->equivalentId(i)==canonical);
    }
    static String source(int id,EquipmentSnapshot snapshot,List<UpgradePlanner.Quote> purchases){
        for(var q:purchases)if(q.gear.entry.id==id)return "Purchase / charge: "+String.format(Locale.US,"%,d GP",q.price);
        if(contains(snapshot.worn,id))return "Equipped / equivalent owned";
        if(contains(snapshot.inventory,id))return "Inventory / equivalent owned";
        if(contains(snapshot.bank,id))return snapshot.rememberedBank?"Saved bank (may be stale)":"Scanned bank";
        return "Unknown ownership";
    }
    static List<String> missingLevels(Entry e,Levels lv){
        List<String> missing=new ArrayList<>();
        add(missing,"Attack",e.a,lv.attack);add(missing,"Strength",e.s,lv.strength);
        add(missing,"Defence",e.d,lv.defence);add(missing,"Ranged",e.r,lv.ranged);
        add(missing,"Magic",e.m,lv.magic);add(missing,"Hitpoints",e.h,lv.hp);
        for(var req:new TreeMap<>(e.extra).entrySet())add(missing,req.getKey(),req.getValue(),lv.extra.getOrDefault(req.getKey(),0));
        return List.copyOf(missing);
    }
    private static void add(List<String> out,String skill,int required,int actual){
        if(required>actual)out.add(skill+" "+required+" (you: "+actual+")");
    }
    static String catalogReason(String reason){
        switch(reason){
            case "missing-requirements":return "Equip requirement data not verified by CTL";
            case "effect-or-unlock-deferred":return "Special effect or unlock not modeled by CTL";
            default:return "Not supported by this melee model ("+reason.replace('-',' ')+")";
        }
    }
    static String requirements(Entry e){
        List<String> req=new ArrayList<>();
        addReq(req,"Attack",e.a);addReq(req,"Strength",e.s);addReq(req,"Defence",e.d);
        addReq(req,"Ranged",e.r);addReq(req,"Magic",e.m);addReq(req,"Hitpoints",e.h);
        for(var r:new TreeMap<>(e.extra).entrySet())addReq(req,r.getKey(),r.getValue());
        if(e.name.equals("Ultor ring"))req.add("Defeat Vardorvis (DT II)");
        else if(e.name.equals("Bellator ring"))req.add("Defeat the Whisperer (DT II)");
        else if(e.name.startsWith("Ardougne cloak"))req.add("Ardougne Diary reward");
        for(var q:requiredQuests(e))req.add(q.getName());
        return req.isEmpty()?"No modeled equip requirements":String.join(", ",req);
    }
    static Set<net.runelite.api.Quest> requiredQuests(Entry e){
        var quests=new LinkedHashSet<net.runelite.api.Quest>();
        for(String q:com.bestdps.data.QuestUnlocks.forItem(e.id,e.name,""))quests.add(net.runelite.api.Quest.valueOf(q));
        switch(e.name){
            case "Blade of Saeldor": case "Blade of Saeldor (c)": quests.add(net.runelite.api.Quest.SONG_OF_THE_ELVES);break;
            case "Climbing boots": case "Climbing boots (g)": quests.add(net.runelite.api.Quest.DEATH_PLATEAU);break;
            default:break;
        }
        return quests;
    }
    private static void addReq(List<String> out,String name,int value){if(value>0)out.add(value+" "+name);}
    static String tooltip(Entry e,EquipmentSnapshot snapshot,List<UpgradePlanner.Quote> purchases,Levels lv,Map<Integer,String> locks){
        String missing=lv==null?"":String.join(", ",missingLevels(e,lv));
        String lock=locks.get(e.id);
        return "<html><b>"+e.name+"</b><br>"+source(e.id,snapshot,purchases)+"<br>Requires: "+requirements(e)
            +(lv!=null&&e.slot==Slot.WEAPON?"<br>Your Attack "+lv.attack+" / Strength "+lv.strength:"")+(missing.isEmpty()?"":"<br>Missing: "+missing)+(lock==null?"":"<br>Unlock needed: "+lock)
            +"<br>Click to inspect alternatives</html>";
    }
    static String selected(CrabOptimizer.Result result,Slot slot,EquipmentSnapshot snapshot,List<UpgradePlanner.Quote> purchases){
        var g=result.gear.stream().filter(x->x.entry.slot==slot).findFirst().orElse(null);
        if(g==null)return slot==Slot.SHIELD&&result.gear.get(0).entry.twoHanded?"Off-hand blocked by two-handed weapon.":"No item selected in this slot.";
        String out=g.entry.name+" | "+source(g.entry.id,snapshot,purchases)+"\n"+
            result.style.damage+" attack "+signed(g.attack(result.style.damage))+"; melee strength "+signed(g.str);
        if(slot==Slot.WEAPON)out+="; "+g.entry.ticks+" base ticks";
        if(g.entry.moon&&result.gear.get(0).entry.mechanic==Mechanic.MACUAHUITL)
            out+="\nBlood Moon pieces may enable the full-set effect.";
        return out;
    }
    static String signed(int n){return (n>=0?"+":"")+n;}
}
