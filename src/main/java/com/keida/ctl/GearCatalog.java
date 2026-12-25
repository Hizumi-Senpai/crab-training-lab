package com.keida.ctl;

import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import static com.keida.ctl.TrainingMath.Stance.*;
import static net.runelite.api.gameval.ItemID.*;

/** Supported ordinary gear only. IDs are RuneLite gamevals; bonuses supplied by RuneLite ItemManager. */
final class GearCatalog {
    enum Slot { WEAPON, HEAD, BODY, LEGS, SHIELD, CAPE, NECK, HANDS, FEET, RING }
    enum Damage { STAB, SLASH, CRUSH }
    enum Mechanic { NORMAL, MACUAHUITL, FANG, DOUBLE }
    static final class Style {
        final String name; final Damage damage; final TrainingMath.Stance stance;
        Style(String name, Damage damage, TrainingMath.Stance stance) { this.name=name; this.damage=damage; this.stance=stance; }
        public String toString() { return name+" ("+damage+", "+stance+")"; }
    }
    static final class Levels {
        final int attack,strength,defence,ranged,magic,hp;
        final Map<String,Integer> extra;
        Levels(int a,int s,int d,int r,int m,int h) {this(a,s,d,r,m,h,Map.of());}
        Levels(int a,int s,int d,int r,int m,int h,Map<String,Integer> extra) {attack=a;strength=s;defence=d;ranged=r;magic=m;hp=h;this.extra=Map.copyOf(extra);}
        boolean permits(Entry e) {return EquipmentRequirements.permits(this,e.a,e.s,e.d,e.r,e.m,e.h,e.extra,false);}
    }
    static final class Entry {
        final int id; final String name; final Slot slot; final int a,s,d,r,m,h,ticks; final boolean twoHanded,moon;
        final Mechanic mechanic; final List<Style> styles; final Map<String,Integer> extra;
        Entry(int id,String name,Slot slot,int a,int s,int d,int r,int m,int h,int ticks,boolean twoHanded,boolean moon,Mechanic mechanic,List<Style> styles) {
            this(id,name,slot,a,s,d,r,m,h,ticks,twoHanded,moon,mechanic,styles,Map.of());
        }
        Entry(int id,String name,Slot slot,int a,int s,int d,int r,int m,int h,int ticks,boolean twoHanded,boolean moon,Mechanic mechanic,List<Style> styles,Map<String,Integer> extra) {
            this.extra=Map.copyOf(extra);
            this.id=id;this.name=name;this.slot=slot;this.a=a;this.s=s;this.d=d;this.r=r;this.m=m;this.h=h;
            this.ticks=ticks;this.twoHanded=twoHanded;this.moon=moon;this.mechanic=mechanic;this.styles=List.copyOf(styles);
        }
    }
    static Style style(String n,Damage d,TrainingMath.Stance s) {return new Style(n,d,s);}
    static final List<Style> WHIP=List.of(style("Flick",Damage.SLASH,ACCURATE),style("Lash",Damage.SLASH,CONTROLLED),style("Deflect",Damage.SLASH,DEFENSIVE));
    static final List<Style> SCIM=List.of(style("Chop",Damage.SLASH,ACCURATE),style("Slash",Damage.SLASH,AGGRESSIVE),style("Lunge",Damage.STAB,CONTROLLED),style("Block",Damage.SLASH,DEFENSIVE));
    static final List<Style> FANG=List.of(style("Stab",Damage.STAB,ACCURATE),style("Lunge",Damage.STAB,AGGRESSIVE),style("Slash",Damage.SLASH,AGGRESSIVE),style("Block",Damage.STAB,DEFENSIVE));
    static final List<Style> MACS=List.of(style("Pound",Damage.CRUSH,ACCURATE),style("Pummel",Damage.CRUSH,AGGRESSIVE),style("Spike",Damage.STAB,CONTROLLED),style("Block",Damage.CRUSH,DEFENSIVE));
    static final Map<Integer,Entry> ITEMS;
    static final Map<Integer,String> DISCOVERY_REASONS=loadDiscovery();
    static final Set<Integer> DISCOVERED=DISCOVERY_REASONS.keySet();
    static final Map<Integer,Integer> ALIASES=loadAliases();
    static {
        Map<Integer,Entry> m=new LinkedHashMap<>();
        weapons(m,"Abyssal whip",70,0,4,false,Mechanic.NORMAL,WHIP,ABYSSAL_WHIP,ABYSSAL_WHIP_LAVA,ABYSSAL_WHIP_ICE);
        weapons(m,"Dragon scimitar",60,0,4,false,Mechanic.NORMAL,SCIM,DRAGON_SCIMITAR,DRAGON_SCIMITAR_ORNAMENT);
        weapons(m,"Osmumten's fang",82,0,5,false,Mechanic.FANG,FANG,OSMUMTENS_FANG,OSMUMTENS_FANG_ORNAMENT);
        weapons(m,"Dual macuahuitl",70,75,4,true,Mechanic.MACUAHUITL,MACS,DUAL_MACUAHUITL);
        armour(m,"Blood Moon helm",Slot.HEAD,0,75,50,0,0,0,true,BLOOD_MOON_HELM,BLOOD_MOON_HELM_DEGRADED);
        armour(m,"Blood Moon chestplate",Slot.BODY,0,75,50,0,0,0,true,BLOOD_MOON_CHESTPLATE,BLOOD_MOON_CHESTPLATE_DEGRADED);
        armour(m,"Blood Moon tassets",Slot.LEGS,0,75,50,0,0,0,true,BLOOD_MOON_TASSETS,BLOOD_MOON_TASSETS_DEGRADED);
        armour(m,"Bandos chestplate",Slot.BODY,0,0,65,0,0,0,false,BANDOS_CHESTPLATE);
        armour(m,"Bandos tassets",Slot.LEGS,0,0,65,0,0,0,false,BANDOS_SKIRT);
        armour(m,"Helm of neitiznot",Slot.HEAD,0,0,55,0,0,0,false,FRIS_KINGLY_HELM);
        armour(m,"Fire cape",Slot.CAPE,0,0,0,0,0,0,false,TZHAAR_CAPE_FIRE);
        armour(m,"Amulet of torture",Slot.NECK,0,0,0,0,0,75,false,ZENYTE_AMULET_ENCHANTED);
        armour(m,"Amulet of fury",Slot.NECK,0,0,0,0,0,0,false,ENCHANTED_ONYX_AMULET);
        armour(m,"Berserker ring (i)",Slot.RING,0,0,0,0,0,0,false,NZONE_BERZERKER_RING,SW_BERZERKER_RING);
        armour(m,"Berserker ring",Slot.RING,0,0,0,0,0,0,false,BERZERKER_RING);
        armour(m,"Combat bracelet",Slot.HANDS,0,0,0,0,0,0,false,JEWL_BRACELET_OF_COMBAT,JEWL_BRACELET_OF_COMBAT_1,JEWL_BRACELET_OF_COMBAT_2,JEWL_BRACELET_OF_COMBAT_3,JEWL_BRACELET_OF_COMBAT_4,JEWL_BRACELET_OF_COMBAT_5,JEWL_BRACELET_OF_COMBAT_6);
        armour(m,"Regen bracelet",Slot.HANDS,0,0,0,0,0,0,false,JEWL_BRACELET_REGEN);
        armour(m,"Barrows gloves",Slot.HANDS,0,0,0,0,0,0,false,HUNDRED_GAUNTLETS_LEVEL_10);
        armour(m,"Dragon boots",Slot.FEET,0,0,60,0,0,0,false,DRAGON_BOOTS);
        armour(m,"Primordial boots",Slot.FEET,0,75,75,0,0,0,false,PRIMORDIAL_BOOTS);
        armour(m,"Avernic treads (max)",Slot.FEET,0,80,80,80,80,0,false,AVERNIC_TREADS_MAX);
        armour(m,"Dragon defender",Slot.SHIELD,60,0,60,0,0,0,false,DRAGON_PARRYINGDAGGER);
        armour(m,"Avernic defender",Slot.SHIELD,70,0,70,0,0,0,false,INFERNAL_DEFENDER);
        armour(m,"Inquisitor's great helm",Slot.HEAD,0,70,30,0,0,0,false,24419);
        armour(m,"Inquisitor's hauberk",Slot.BODY,0,70,30,0,0,0,false,24420);
        armour(m,"Inquisitor's plateskirt",Slot.LEGS,0,70,30,0,0,0,false,24421);
        armour(m,"Avernic treads",Slot.FEET,0,80,80,80,80,0,false,31088);
        armour(m,"Avernic treads (pr)",Slot.FEET,0,80,80,80,80,0,false,31091);
        armour(m,"Avernic treads (pe)",Slot.FEET,0,80,80,80,80,0,false,31092);
        armour(m,"Avernic treads (et)",Slot.FEET,0,80,80,80,80,0,false,31093);
        armour(m,"Avernic treads (pr)(pe)",Slot.FEET,0,80,80,80,80,0,false,31094);
        armour(m,"Avernic treads (pr)(et)",Slot.FEET,0,80,80,80,80,0,false,31095);
        armour(m,"Avernic treads (pe)(et)",Slot.FEET,0,80,80,80,80,0,false,31096);
        weapons(m,"Soulreaper axe",80,80,5,true,Mechanic.NORMAL,categoryStyles("Axe"),28338,33335);
        // Diary capes have no combat level requirement; owning the reward is sufficient.
        for(int i=1;i<=4;i++)armour(m,"Ardougne cloak "+i,Slot.CAPE,0,0,0,0,0,0,false,13120+i);
        armour(m,"Mixed hide cape",Slot.CAPE,0,0,50,60,0,0,false,29289);
        weapons(m,"Burning claws",60,0,4,true,Mechanic.NORMAL,categoryStyles("Claw"),29577);
        weapons(m,"Ancient godsword",75,0,6,true,Mechanic.NORMAL,categoryStyles("2h Sword"),26233);
        armour(m,"Aranea boots",Slot.FEET,0,0,0,0,0,0,false,29806);
        armour(m,"Antler guard",Slot.SHIELD,0,0,0,0,0,0,false,31081);
        // Preserve the Prayer requirement on this tribrid shield.
        var antler=m.get(31081);m.put(31081,new Entry(antler.id,antler.name,antler.slot,0,0,0,0,0,0,0,false,false,Mechanic.NORMAL,List.of(),Map.of("prayer",50)));
        armour(m,"Amulet of blood fury",Slot.NECK,0,0,0,0,0,0,false,24780);
        armour(m,"Mixed hide top",Slot.BODY,0,0,50,60,0,0,false,29280);
        armour(m,"Mixed hide legs",Slot.LEGS,0,0,0,60,0,0,false,29283);
        armour(m,"Mixed hide boots",Slot.FEET,0,0,50,60,0,0,false,29286);
        armour(m,"Rondache",Slot.SHIELD,0,0,80,0,0,0,false,34719);
        for(int id:new int[]{11665,8839,8840,8842,13072,13073}){
            Slot slot=id==11665?Slot.HEAD:id==8839||id==13072?Slot.BODY:id==8842?Slot.HANDS:Slot.LEGS;
            String name=id==11665?"Void melee helm":id==8839?"Void knight top":id==8840?"Void knight robe":id==8842?"Void knight gloves":id==13072?"Elite void top":"Elite void robe";
            m.put(id,new Entry(id,name,slot,42,42,42,42,42,42,0,false,false,Mechanic.NORMAL,List.of(),Map.of("prayer",22)));
        }
        var obligatorStyles=List.of(style("Thrust (accurate)",Damage.CRUSH,ACCURATE),style("Thrust",Damage.CRUSH,AGGRESSIVE),style("Smash",Damage.CRUSH,AGGRESSIVE));
        weapons(m,"Obligator (charged)",85,0,5,true,Mechanic.NORMAL,obligatorStyles,34715);
        weapons(m,"Obligator (uncharged)",85,0,5,true,Mechanic.NORMAL,obligatorStyles,34717);
        weapons(m,"Dharok's greataxe",70,70,7,true,Mechanic.NORMAL,categoryStyles("Axe"),4718,4886,4887,4888,4889);
        armour(m,"Dharok's helm",Slot.HEAD,0,0,70,0,0,0,false,4716,4880,4881,4882,4883);
        armour(m,"Dharok's platebody",Slot.BODY,0,0,70,0,0,0,false,4720,4892,4893,4894,4895);
        armour(m,"Dharok's platelegs",Slot.LEGS,0,0,70,0,0,0,false,4722,4898,4899,4900,4901);
        weapons(m,"Guthan's warspear",70,0,5,true,Mechanic.NORMAL,categoryStyles("Spear"),4726,4910,4911,4912,4913);
        weapons(m,"Torag's hammers",70,70,5,true,Mechanic.NORMAL,categoryStyles("Blunt"),4747,4958,4959,4960,4961);
        weapons(m,"Verac's flail",70,0,5,true,Mechanic.NORMAL,categoryStyles("Spiked"),4755,4982,4983,4984,4985);
        armour(m,"Guthan's helm",Slot.HEAD,0,0,70,0,0,0,false,4724,4904,4905,4906,4907);
        armour(m,"Guthan's platebody",Slot.BODY,0,0,70,0,0,0,false,4728,4916,4917,4918,4919);
        armour(m,"Guthan's chainskirt",Slot.LEGS,0,0,70,0,0,0,false,4730,4922,4923,4924,4925);
        armour(m,"Torag's helm",Slot.HEAD,0,0,70,0,0,0,false,4745,4952,4953,4954,4955);
        armour(m,"Torag's platebody",Slot.BODY,0,0,70,0,0,0,false,4749,4964,4965,4966,4967);
        armour(m,"Torag's platelegs",Slot.LEGS,0,0,70,0,0,0,false,4751,4970,4971,4972,4973);
        armour(m,"Verac's helm",Slot.HEAD,0,0,70,0,0,0,false,4753,4976,4977,4978,4979);
        armour(m,"Verac's brassard",Slot.BODY,0,0,70,0,0,0,false,4757,4988,4989,4990,4991);
        armour(m,"Verac's plateskirt",Slot.LEGS,0,0,70,0,0,0,false,4759,4994,4995,4996,4997);
        loadExpansion(m,"melee-catalog.tsv");
        loadExpansion(m,"melee-generated.tsv");
        // Only aliases of already supported gear can become active. Preserve
        // actual item ID for bank/worn/price matching and inherit base mechanics.
        for(var pair:ALIASES.entrySet()){
            Entry base=m.get(pair.getValue());
            Entry existing=m.get(pair.getKey());
            if(base!=null && pair.getKey()!=34715&&pair.getKey()!=34717 && (existing==null || sameRequirements(existing,base))){

                int id=pair.getKey();
                m.put(id,new Entry(id,base.name,base.slot,base.a,base.s,base.d,base.r,base.m,base.h,
                    base.ticks,base.twoHanded,base.moon,base.mechanic,base.styles,base.extra));
            }
        }
        ITEMS=Collections.unmodifiableMap(m);
    }
    private static List<Style> categoryStyles(String category) {
        switch(category) {
            case "Bulwark": return List.of(style("Pummel",Damage.CRUSH,ACCURATE));
            case "Salamander": return List.of(style("Scorch",Damage.SLASH,AGGRESSIVE));
            case "Slash Sword": case "Claw": return SCIM;
            case "Stab Sword": return FANG;
            case "Whip": return WHIP;
            case "Spiked": return MACS;
            case "Bludgeon": return List.of(style("Pound",Damage.CRUSH,AGGRESSIVE),style("Pummel",Damage.CRUSH,AGGRESSIVE),style("Smash",Damage.CRUSH,AGGRESSIVE));
            case "Unarmed": return List.of(style("Punch",Damage.CRUSH,ACCURATE),style("Kick",Damage.CRUSH,AGGRESSIVE),style("Block",Damage.CRUSH,DEFENSIVE));
            case "Staff": return List.of(style("Bash",Damage.CRUSH,ACCURATE),style("Pound",Damage.CRUSH,AGGRESSIVE),style("Focus",Damage.CRUSH,DEFENSIVE));
            case "Polestaff": return List.of(style("Bash",Damage.CRUSH,ACCURATE),style("Pound",Damage.CRUSH,AGGRESSIVE),style("Block",Damage.CRUSH,DEFENSIVE));
            case "Scythe": return List.of(style("Reap",Damage.SLASH,ACCURATE),style("Chop",Damage.SLASH,AGGRESSIVE),style("Jab",Damage.CRUSH,AGGRESSIVE),style("Block",Damage.SLASH,DEFENSIVE));
            case "Flail": return List.of(style("Chop",Damage.SLASH,ACCURATE),style("Slash",Damage.SLASH,AGGRESSIVE),style("Block",Damage.SLASH,DEFENSIVE));
            case "Banner": return List.of(style("Lunge",Damage.STAB,ACCURATE),style("Swipe",Damage.SLASH,AGGRESSIVE),style("Pound",Damage.CRUSH,CONTROLLED),style("Block",Damage.STAB,DEFENSIVE));
            case "Bladed Staff": return List.of(style("Jab",Damage.STAB,ACCURATE),style("Swipe",Damage.SLASH,AGGRESSIVE),style("Fend",Damage.CRUSH,DEFENSIVE));
            case "Multi-Melee": return List.of(style("Poke",Damage.STAB,ACCURATE),style("Slash",Damage.SLASH,AGGRESSIVE),style("Pound",Damage.CRUSH,AGGRESSIVE),style("Block",Damage.SLASH,DEFENSIVE));
            case "Partisan": return List.of(style("Stab",Damage.STAB,ACCURATE),style("Lunge",Damage.STAB,AGGRESSIVE),style("Pound",Damage.CRUSH,AGGRESSIVE),style("Block",Damage.STAB,DEFENSIVE));
            case "Pickaxe": return List.of(style("Spike",Damage.STAB,ACCURATE),style("Impale",Damage.STAB,AGGRESSIVE),style("Smash",Damage.CRUSH,AGGRESSIVE),style("Block",Damage.STAB,DEFENSIVE));
            case "Blunt": return List.of(style("Pound",Damage.CRUSH,ACCURATE),style("Pummel",Damage.CRUSH,AGGRESSIVE),style("Block",Damage.CRUSH,DEFENSIVE));
            case "Axe": return List.of(style("Chop",Damage.SLASH,ACCURATE),style("Hack",Damage.SLASH,AGGRESSIVE),style("Smash",Damage.CRUSH,AGGRESSIVE),style("Block",Damage.SLASH,DEFENSIVE));
            case "2h Sword": return List.of(style("Chop",Damage.SLASH,ACCURATE),style("Slash",Damage.SLASH,AGGRESSIVE),style("Smash",Damage.CRUSH,AGGRESSIVE),style("Block",Damage.SLASH,DEFENSIVE));
            case "Spear": return List.of(style("Lunge",Damage.STAB,CONTROLLED),style("Swipe",Damage.SLASH,CONTROLLED),style("Pound",Damage.CRUSH,CONTROLLED),style("Block",Damage.STAB,DEFENSIVE));
            case "Polearm": return List.of(style("Jab",Damage.STAB,CONTROLLED),style("Swipe",Damage.SLASH,AGGRESSIVE),style("Fend",Damage.STAB,DEFENSIVE));
            default: throw new IllegalArgumentException("Unsupported category "+category);
        }
    }
    private static Map<Integer,Integer> loadAliases() {
        Map<Integer,Integer> result=new TreeMap<>();
        try(InputStream in=GearCatalog.class.getResourceAsStream("equipment-aliases.tsv")){
            if(in==null)throw new IOException("Missing alias index");
            try(var reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
                String line;
                while((line=reader.readLine())!=null){
                    if(line.isEmpty()||line.startsWith("#"))continue;
                    String[] row=line.split("\\t");
                    result.put(Integer.parseInt(row[0]),Integer.parseInt(row[1]));
                }
            }
        }catch(IOException|RuntimeException ex){throw new IllegalStateException("Cannot load equipment aliases",ex);}
        return Collections.unmodifiableMap(result);
    }
    static int dharokPiece(Entry e){
        if(!e.name.startsWith("Dharok's ")&&!e.name.startsWith("Verac's "))return 0;
        return e.slot==Slot.HEAD?16:e.slot==Slot.BODY?32:e.slot==Slot.LEGS?64:0;
    }
    static boolean barrows(Entry e){return e.name.startsWith("Dharok's ")||e.name.startsWith("Guthan's ")||e.name.startsWith("Torag's ")||e.name.startsWith("Verac's ");}
    static boolean verac(Entry e){return e.name.startsWith("Verac's ");}
    static int relevantBarrowsPiece(Entry e,int family){return family==1&&dharok(e)||family==2&&verac(e)?dharokPiece(e):0;}
    static boolean dharok(Entry e){return e.name.startsWith("Dharok's ");}
    static int dharokHp(Levels l){int assumed=l.extra.getOrDefault("dharok_hp",0);return assumed<=0?l.hp:Math.max(1,Math.min(l.hp,assumed));}
    static Levels withDharokHp(Levels l,int hp){
        if(l==null)return null;var extra=new HashMap<>(l.extra);if(hp>0)extra.put("dharok_hp",hp);else extra.remove("dharok_hp");
        return new Levels(l.attack,l.strength,l.defence,l.ranged,l.magic,l.hp,extra);
    }
    static int voidPiece(Entry e){
        switch(e.id){case 11665:case 26477:return 1;case 26463:case 8839:case 13072:case 26469:return 2;case 26465:case 8840:case 13073:case 26471:return 4;case 26467:case 8842:return 8;default:return 0;}
    }
    static int soulreaperStacks(Levels lv){return Math.max(0,Math.min(5,lv.extra.getOrDefault("ctl_soulreaper_stacks",5)));}
    static Levels withSoulreaperStacks(Levels lv,int stacks){
        if(lv==null)return null;var extra=new HashMap<>(lv.extra);extra.put("ctl_soulreaper_stacks",Math.max(0,Math.min(5,stacks)));
        return new Levels(lv.attack,lv.strength,lv.defence,lv.ranged,lv.magic,lv.hp,extra);
    }
    static boolean soulreaper(Entry e){return e.id==28338||e.id==33335;}
    static boolean bulwark(Entry e){return e.id==21015||e.id==28682;}
    static boolean chargedChainmace(Entry e){return e.id==22545||e.id==27660;}
    static int fuel(Entry e){switch(e.id){case 10149:return 10142;case 10146:return 10143;case 10147:return 10144;case 10148:return 10145;case 28834:return 28837;default:return 0;}}
    static boolean chargedSaeldor(Entry e){return e.id==23995;}
    static boolean chargedScythe(Entry e){return e.id==22325||e.id==25736||e.id==25739;}
    static boolean obligator(Entry e){return e.id==34715||e.id==34717;}
    static boolean chargedObligator(Entry e){return e.id==34715;}
    static int purchaseId(Entry e){return e.id==25736?25738:e.id==25739?25741:e.id==22325?22486:chargedObligator(e)?34717:e.id==22981?22983:e.id;}
    static int equivalentId(int id){
        if(id==33335)return 28338;
        if(id==34715||id==34717)return id;
        // Only supported equivalents; never canonicalize broken/unsupported gear.
        int base=ALIASES.getOrDefault(id,id);
        Entry a=ITEMS.get(id),b=ITEMS.get(base);
        return a!=null&&b!=null&&sameRequirements(a,b)?base:id;
    }
    private static boolean sameRequirements(Entry a,Entry b){
        return a.a==b.a&&a.s==b.s&&a.d==b.d&&a.r==b.r&&a.m==b.m&&a.h==b.h&&a.extra.equals(b.extra);
    }
    private static Map<Integer,String> loadDiscovery() {
        Map<Integer,String> result=new TreeMap<>();
        try(InputStream in=GearCatalog.class.getResourceAsStream("equipment-discovery.tsv")) {
            if(in==null)throw new IOException("Missing discovery index");
            try(var r=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))) {
                String line;
                while((line=r.readLine())!=null)if(!line.isEmpty()&&!line.startsWith("#")){String[] row=line.split("\\t",2);result.put(Integer.parseInt(row[0]),row[1]);}
            }
        } catch(IOException|RuntimeException ex){throw new IllegalStateException("Cannot load equipment discovery index",ex);}
        return Map.copyOf(result);
    }
    private static void loadExpansion(Map<Integer,Entry> into,String resource) {
        try (InputStream in=GearCatalog.class.getResourceAsStream(resource)) {
            if(in==null)throw new IOException("Missing melee catalog");
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))) {
                String line;
                while((line=reader.readLine())!=null) {
                    if(line.isEmpty()||line.startsWith("#"))continue;
                    String[] x=line.split("\\t",-1);
                    if(x.length!=13&&x.length!=14)throw new IOException("Bad catalog row");
                    Map<String,Integer> extra=new HashMap<>();
                    if(x.length==14&&!x[13].isEmpty()&&!x[13].equals("-"))for(String term:x[13].split(",")){
                        String[] rq=term.split("=",2);extra.put(rq[0],Integer.parseInt(rq[1]));
                    }
                    int id=Integer.parseInt(x[0]); Slot slot=Slot.valueOf(x[2]);
                    Entry e=new Entry(id,x[1],slot,Integer.parseInt(x[7]),Integer.parseInt(x[8]),Integer.parseInt(x[9]),
                        Integer.parseInt(x[10]),Integer.parseInt(x[11]),Integer.parseInt(x[12]),Integer.parseInt(x[4]),
                        Boolean.parseBoolean(x[5]),false,Mechanic.valueOf(x[6]),slot==Slot.WEAPON?categoryStyles(x[3]):List.of(),extra);
                    into.putIfAbsent(id,e); // preserve hand-reviewed Moon and baseline definitions
                }
            }
        } catch(IOException|RuntimeException ex) {throw new IllegalStateException("Cannot load CTL gear metadata",ex);}
    }
    private static void weapons(Map<Integer,Entry> m,String n,int a,int s,int t,boolean two,Mechanic mech,List<Style> styles,int... ids) {
        for(int id:ids)m.put(id,new Entry(id,n,Slot.WEAPON,a,s,0,0,0,0,t,two,false,mech,styles));
    }
    private static void armour(Map<Integer,Entry> m,String n,Slot slot,int a,int s,int d,int r,int magic,int hp,boolean moon,int... ids) {
        for(int id:ids)m.put(id,new Entry(id,n,slot,a,s,d,r,magic,hp,0,false,moon,Mechanic.NORMAL,List.of()));
    }
    /** Half-percentage units of crush damage/accuracy from Inquisitor armour. */
    static int inquisitorUnits(Entry e) {
        return e.id==24419?1:e.id==24420||e.id==24421?2:0;
    }
    static boolean obsidianWeapon(Entry e){
        String n=e.name.toLowerCase(Locale.ROOT);
        return List.of("tzhaar-ket-em","tzhaar-ket-om","toktz-xil-ak","toktz-xil-ek","toktz-mej-tal").stream().anyMatch(n::contains);
    }
    static int berserkerEffect(Entry e){
        return e.id==11128||e.id==23240?128:0;
    }
    static int obsidianPiece(Entry e) {
        String n=e.name.toLowerCase(Locale.ROOT);
        return n.equals("obsidian helmet")||n.equals("obsidian platebody")||n.equals("obsidian platelegs")?1:0;
    }
    private GearCatalog() { }
}
