package com.keida.ctl;

import com.keida.ctl.GearCatalog.Levels;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;

/** Explicit active-casting comparison. Not a member of StyleIndex and
 * never exposed to the automatic, AFK or progression optimizers. */
final class ManualMagicPreview {
    static final Map<Integer,Item> WEAPONS=load("manual-magic-weapons.tsv");
    private ManualMagicPreview(){}
    static boolean supports(Item w,Spell spell,Levels lv){
        return w!=null&&WEAPONS.get(w.gear.getId())==w&&w.eligible(lv,false)
            &&spell!=null&&!spell.manualSupply()&&spell.unlocked(lv)
            &&directSpell(spell);
    }
    private static boolean directSpell(Spell s){
        return s.ancient()||s.arceuus()||!s.stats.getElement().isEmpty();
    }
    static List<Spell> spells(Levels lv){
        var out=new ArrayList<Spell>();
        for(var s:Spell.values())if(!s.manualSupply()&&s.unlocked(lv)&&directSpell(s))out.add(s);
        return List.copyOf(out);
    }
    static final class Result {
        final List<Plan> plans;final List<Integer> omitted;
        final Map<Integer,Integer> removedShields;
        Result(List<Plan> plans,List<Integer> omitted,Map<Integer,Integer> removedShields){this.plans=List.copyOf(plans);this.omitted=List.copyOf(omitted);this.removedShields=Map.copyOf(removedShields);}
    }
    static Result compare(EquipmentSnapshot snap,Levels lv,boolean potion,PrayerBonuses prayers,double uptime,Spell spell,Map<Integer,Long> prices){
        var base=new EnumMap<GearSlot,Item>(GearSlot.class);var omitted=new ArrayList<Integer>();
        for(var entry:snap.wornSlots.entrySet()){
            var slot=GearSlot.valueOf(entry.getKey().name());
            if(slot==GearSlot.WEAPON)continue;
            var item=ITEMS.get(entry.getValue());
            if(item!=null&&item.gear.getSlot()==slot&&item.eligible(lv,false))base.put(slot,item);
            else omitted.add(entry.getValue());
        }
        var plans=new ArrayList<Plan>();var owned=snap.owned();var removedShields=new HashMap<Integer,Integer>();
        for(var w:WEAPONS.values()){
            if(!owned.contains(w.gear.getId())||!supports(w,spell,lv))continue;
            var kit=new EnumMap<>(base);kit.put(GearSlot.WEAPON,w);
            var shield=w.gear.isTwoHanded()?kit.remove(GearSlot.SHIELD):null;
            var p=scoreManual(kit,lv,potion,prayers,uptime,spell,prices);
            if(p!=null){plans.add(p);if(shield!=null)removedShields.put(w.gear.getId(),shield.gear.getId());}
        }
        plans.sort(Comparator.comparingDouble((Plan p)->p.xp).reversed().thenComparingInt(p->p.kit.get(GearSlot.WEAPON).gear.getId()));
        return new Result(plans,omitted,removedShields);
    }
    static String describe(Result result){
        var text=new StringBuilder("Manual casting only — actively select each spell.\nFive-tick casts; normal rune costs; no built-in spell or weapon-charge credit.\nWorn supported accessories only; no bank accessory optimization.\nDirect-hit estimates; live manual casting/charge behavior still needs verification.\n\n");
        for(var p:result.plans){
            var w=p.kit.get(GearSlot.WEAPON);
            text.append(w.gear.getName()).append(" (uncharged #").append(w.gear.getId()).append(")\n")
                .append(String.format(Locale.US,"%,.0f XP/hr · ",p.xp))
                .append(Double.isFinite(p.upkeep)?String.format(Locale.US,"%,.0f GP/hr",p.upkeep):"upkeep unknown").append("\n");
            var removed=result.removedShields.get(w.gear.getId());
            if(removed!=null)text.append("Two-handed: worn shield #").append(removed).append(" removed from this comparison.\n");
            text.append("\n");
        }
        if(result.plans.isEmpty())text.append("No eligible owned supported uncharged staff for this spell.\n");
        if(!result.omitted.isEmpty())text.append("Partial accessory model — omitted IDs: ").append(result.omitted).append("\n");
        return text.toString();
    }
}
