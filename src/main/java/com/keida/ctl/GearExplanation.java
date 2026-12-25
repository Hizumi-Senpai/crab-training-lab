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
        for(var q:purchases)if(q.gear.entry.id==id)return (q.assembly?"Assemble from owned materials: ":"Purchase / charge: ")+String.format(Locale.US,"%,d GP",q.price);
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
        for(var req:new TreeMap<>(e.extra).entrySet())add(missing,req.getKey(),req.getValue(),EquipmentRequirements.actual(lv,req.getKey()));
        return List.copyOf(missing);
    }
    private static void add(List<String> out,String skill,int required,int actual){
        if(required>actual)out.add(skill.equals("collection_rank")?CollectionRank.requirement(required):skill.equals("western_hard")?"Complete Hard Western Provinces Diary":skill.equals("rfd_equip_stage")?kitchenRequirement(required):skill+" "+required+" (you: "+actual+")");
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
        String n=e.name.toLowerCase(Locale.ROOT);
        if(e.extra.containsKey("final_dawn"))quests.add(net.runelite.api.Quest.THE_FINAL_DAWN);
        if(e.extra.containsKey("wanted"))quests.add(net.runelite.api.Quest.WANTED);
        if(n.startsWith("dragon sq shield"))quests.add(net.runelite.api.Quest.LEGENDS_QUEST);
        if(n.endsWith("platebody")&&Set.of("rune","gilded","ancient","armadyl","bandos","guthix","saradomin","zamorak").contains(n.split(" ")[0]))quests.add(net.runelite.api.Quest.DRAGON_SLAYER_I);
        switch(e.name){
            case "Blade of Saeldor": case "Blade of Saeldor (c)": quests.add(net.runelite.api.Quest.SONG_OF_THE_ELVES);break;
            case "Ferocious gloves": quests.add(net.runelite.api.Quest.DRAGON_SLAYER_II);break;
            case "Climbing boots": case "Climbing boots (g)": quests.add(net.runelite.api.Quest.DEATH_PLATEAU);break;
            default:break;
        }
        return quests;
    }
    private static String kitchenRequirement(int stage){
        return stage>=9?"Complete Recipe for Disaster final battle":"Recipe for Disaster: "+stage+" confirmed eligible subquests";
    }
    private static void addReq(List<String> out,String name,int value){if(value>0)out.add(name.equals("collection_rank")?CollectionRank.requirement(value):name.equals("western_hard")?"Hard Western Provinces Diary":name.equals("rfd_equip_stage")?kitchenRequirement(value):value+" "+name);}
    static String scopeNote(int id){
        if(id==33722)return "Normal attacks only; no vampyre affinity or Seeking Lunge credit at Gemstone Crab.";
        if(id==34027)return "Single-target primary hit only; no secondary cleave XP.";
        if(id==28945)return "Assumes recoil disabled; no recoil damage, charges or XP credited.";
        return "";
    }
    static String tooltip(Entry e,EquipmentSnapshot snapshot,List<UpgradePlanner.Quote> purchases,Levels lv,Map<Integer,String> locks){
        String missing=lv==null?"":String.join(", ",missingLevels(e,lv));
        String lock=locks.get(e.id);
        return "<html><b>"+e.name+"</b><br>"+source(e.id,snapshot,purchases)+"<br>Requires: "+requirements(e)
            +(GearCatalog.fuel(e)!=0?"<br>Compatible tar required (one per attack); supply quantity unverified":"")+(GearCatalog.chargedChainmace(e)?"<br>One revenant ether per attack; no Wilderness bonus at crab":"")+(GearCatalog.chargedObligator(e)?"<br>Acquisition: uncharged weapon + 30 initial charges":"")+(e.id==22981?"<br>Acquisition: Hydra leather at Lithkren Vault":"")+(lv!=null&&e.slot==Slot.WEAPON?"<br>Your Attack "+lv.attack+" / Strength "+lv.strength:"")+(missing.isEmpty()?"":"<br>Missing: "+missing)+(lock==null?"":"<br>Unlock needed: "+lock)
            +(scopeNote(e.id).isEmpty()?"":"<br>"+scopeNote(e.id))+"<br>Click to inspect alternatives</html>";
    }
    static String selected(CrabOptimizer.Result result,Slot slot,EquipmentSnapshot snapshot,List<UpgradePlanner.Quote> purchases){
        var g=result.gear.stream().filter(x->x.entry.slot==slot).findFirst().orElse(null);
        if(g==null)return slot==Slot.SHIELD&&result.gear.get(0).entry.twoHanded?"Off-hand blocked by two-handed weapon.":"No item selected in this slot.";
        String out=g.entry.name+" | "+source(g.entry.id,snapshot,purchases)+"\n"+
            result.style.damage+" attack "+signed(g.attack(result.style.damage))+"; melee strength "+signed(g.str);
        if(slot==Slot.WEAPON)out+="; "+g.entry.ticks+" base ticks";
        if(g.entry.moon&&result.gear.get(0).entry.mechanic==Mechanic.MACUAHUITL)
            out+="\nBlood Moon pieces may enable the full-set effect.";
        if(!scopeNote(g.entry.id).isEmpty())out+="\n"+scopeNote(g.entry.id);
        return out;
    }
    static String signed(int n){return (n>=0?"+":"")+n;}
}
