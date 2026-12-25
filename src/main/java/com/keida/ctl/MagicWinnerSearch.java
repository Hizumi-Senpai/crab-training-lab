package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleScoring.*;

/** Magic attacks for WinnerSearch: weapon, spell, set bonus, tome and Charge.
 * XP depends on total Magic accuracy, total Magic damage and a few effects.
 * MagicWinnerModelTest compares this projection with the authoritative
 * scorer for every catalog item; a new effect must be represented here. */
final class MagicWinnerSearch extends WinnerSearch<OtherStyleOptimizer.Item,EconomicSearch.Option> {
    // ELEMENT: matching elemental amulet; CHAOS: chaos gauntlets on a bolt.
    static final int ELEMENT=1,CHAOS=2,CONFLICTION=4,BRIMSTONE=8;
    private static final int EFFECTS=15;
    enum SetBonus { NONE,VOID,ELITE_VOID,AHRIM }

    private final GearCatalog.Levels lv;
    private final Set<Integer> owned;
    private final Map<Integer,Long> prices;
    private final PrayerBonuses prayers;
    private final double uptime;
    private final boolean potion,allowLevels,autoPrayer,inventoryRestore,ledger;
    private final int prayerPoints,drain,blessing,selectedWeapon;
    private final Spell selectedSpell;
    private final StyleCandidates.Candidates candidates;
    private final SpellCeiling.Roll scratch=new SpellCeiling.Roll();

    MagicWinnerSearch(GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,
            PrayerBonuses prayers,double uptime,Spell selectedSpell,boolean allowLevels,int prayerPoints,int drain,
            long limit,int liveKits,boolean autoPrayer,boolean inventoryRestore,int selectedWeapon){
        super(budget,limit,liveKits);
        this.lv=lv;this.owned=Set.copyOf(owned);this.prices=scenarioPrices(prices,owned,selectedSpell,lv);
        this.potion=potion;this.prayers=prayers;this.uptime=uptime;this.selectedSpell=selectedSpell;this.allowLevels=allowLevels;
        this.prayerPoints=prayerPoints;this.drain=drain;this.autoPrayer=autoPrayer;
        this.inventoryRestore=inventoryRestore;this.selectedWeapon=selectedWeapon;
        ledger=CraftingLedger.active(lv);blessing=blessingPrayer(bestBlessing(this.owned,0));
        candidates=StyleCandidates.eligibleCandidates(false,lv,this.owned,this.prices,budget,allowLevels);
    }

    // ---- Attacks -------------------------------------------------------

    /** A legal weapon/spell with fixed set bonus, tome and Charge state. */
    final class Cast extends Attack {
        final Item weapon,ammo,tome;final Spell spell;final SetBonus set;final boolean charged,twoHanded;
        final Map<GearSlot,Item> fixed;
        private final SpellCeiling direct;
        private final int accuracy,damage,prayer;
        private double upkeep;
        private final Map<Long,Double> scored=new HashMap<>();
        private final List<EnumMap<GearSlot,Item>> effectKits=new ArrayList<>(Collections.nCopies(EFFECTS+1,null));
        private Cast(Item weapon,Item ammo,Spell spell,SetBonus set,Item tome,Item cape,Map<GearSlot,Item> pieces){
            super(candidates.costs.get(weapon),false);
            this.weapon=weapon;this.ammo=ammo;this.spell=spell;this.set=set;this.tome=tome;charged=cape!=null;
            twoHanded=weapon.gear.isTwoHanded();
            fixed=new EnumMap<>(GearSlot.class);fixed.putAll(pieces);fixed.put(GearSlot.WEAPON,weapon);
            if(ammo!=null)fixed.put(GearSlot.AMMO,ammo);
            if(tome!=null)fixed.put(GearSlot.SHIELD,tome);
            if(cape!=null)fixed.put(GearSlot.CAPE,cape);
            accuracy=weapon.gear.getOffensive().getMagic();damage=weapon.gear.getBonuses().getMagicDamage();
            prayer=weapon.gear.getBonuses().getPrayer()+(weapon.salamander()?0:blessing);
            direct=set!=SetBonus.AHRIM&&EconomicAttackFront.ordinary(weapon,spell,lv)?SpellCeiling.create(weapon,spell,lv,potion,prayers,uptime):null;
        }
        private String element(){return spell==null?"":spell.stats.getElement();}
        private boolean bolt(){return spell!=null&&spell.stats.getName().endsWith("Bolt");}
        private boolean ancient(){return spell!=null&&spell.ancient();}

        @Override double xp(int flags,int extraAccuracy,int extraDamage,int guard){
            flags&=EFFECTS;int a=accuracy+extraAccuracy,d=damage+extraDamage;
            if(direct!=null)return direct.evaluate(new State(effects(flags),a,d,0),scratch);
            long key=(long)flags<<48|(long)(a+(1<<20))<<24|d+(1<<20);
            var known=scored.get(key);
            if(known==null){
                // Totals are independent of which slot supplies them, so the
                // real scorer can price them through one stat-only item.
                var kit=new EnumMap<>(effects(flags));int ha=0,hd=0;
                for(var i:kit.values()){ha+=i.gear.getOffensive().getMagic();hd+=i.gear.getBonuses().getMagicDamage();}
                kit.put(GearSlot.FEET,statsOnly(a-ha,d-hd));
                var plan=score(kit,false,lv,potion,prayers,uptime,spell,0,prices,allowLevels);
                known=plan==null||!(plan.xp>0)?Double.NaN:plan.xp;scored.put(key,known);
            }
            return known;
        }
        private EnumMap<GearSlot,Item> effects(int flags){
            var kit=effectKits.get(flags);
            if(kit==null){
                kit=new EnumMap<>(fixed);
                for(var slot:List.of(GearSlot.NECK,GearSlot.HANDS,GearSlot.RING))for(var i:available(slot)){
                    int f=MagicWinnerSearch.this.flags(i,this)&EFFECTS;
                    if(f!=0&&(flags&f)==f){kit.put(slot,i);break;}
                }
                effectKits.set(flags,kit);
            }
            return kit;
        }
        @Override double upkeep(int repair,int extraPrayer,int flags,int accuracy,int damage){
            if(repair>=UNPRICED||!Double.isFinite(upkeep))return Double.POSITIVE_INFINITY;
            double restore=!autoPrayer?0:PrayerSupply.gpPerHour(prices.getOrDefault(2434,0L),prayerPoints,drain,prayer+extraPrayer,
                inventoryRestore||(flags&RESTORE)!=0||PrayerSupply.equippedBoost(weapon.gear.getId()));
            double total=upkeep+repair/45.0*uptime+restore;
            return Double.isFinite(total)?total:Double.POSITIVE_INFINITY;
        }
        @Override double minutes(int extraPrayer){return PrayerSustain.minutes(prayerPoints,drain,prayer+extraPrayer);}
        @Override List<Object> slotKey(){
            return Arrays.asList(twoHanded,set,tomeRune(tome),spell==null?0:spell.god(),charged,element(),bolt(),ancient(),ledger&&weapon.gear.getId()==31113);
        }
        @Override List<List<Choice<Item>>> choices(){return MagicWinnerSearch.this.choices(this);}
    }
    private static Item statsOnly(int accuracy,int damage){
        return new Item(("M\t999999\tstats only\tfeet\t\t0\t0\t\t0\t0\t0\t0\t0\t0\t0\t"+accuracy+"\t"+damage+"\t-\tbuy\t0\t0").split("\t",-1));
    }
    private List<Item> available(GearSlot slot){return candidates.by.getOrDefault(slot,List.of());}

    @Override List<Cast> attacks(){
        var tomes=new ArrayList<Item>();tomes.add(null);var runes=new HashSet<Integer>();
        for(var i:available(GearSlot.SHIELD))if(tomeRune(i)!=0&&runes.add(tomeRune(i)))tomes.add(i);
        var sets=new EnumMap<SetBonus,Map<GearSlot,Item>>(SetBonus.class);
        for(var set:SetBonus.values()){var pieces=representative(set);if(pieces!=null)sets.put(set,pieces);}
        var out=new ArrayList<Cast>();
        for(var weapon:available(GearSlot.WEAPON)){
            int id=weapon.gear.getId();
            if(selectedWeapon!=0&&id!=selectedWeapon||candidates.costs.get(weapon)>budget||ManualMagicPreview.WEAPONS.containsKey(id)
                ||defenceTraining(lv)&&weapon.salamander()||weapon.powered()&&selectedSpell!=null)continue;
            var spells=weapon.powered()?Collections.<Spell>singletonList(null):StyleIndex.casts(weapon,lv,selectedSpell);
            var ammo=Collections.<Item>singletonList(null);
            if(weapon.salamander()){
                ammo=new ArrayList<>(StyleIndex.of(false).projectiles(weapon));ammo.removeIf(a->!candidates.costs.containsKey(a));
            }
            for(var a:ammo)for(var spell:spells)for(var set:sets.entrySet()){
                if(set.getKey()==SetBonus.AHRIM&&!weapon.gear.getNormalizedName().startsWith("ahrim's "))continue;
                work(1);
                int ticks=0;
                for(var tome:tomes){
                    if(tome!=null&&weapon.gear.isTwoHanded())continue;
                    for(var cape:capes(spell)){
                        var attack=new Cast(weapon,a,spell,set.getKey(),tome,cape,set.getValue());
                        if(spell!=null&&!spell.allowed(weapon,lv,attack.fixed))continue;
                        if(ticks==0)ticks=ticks(attack);
                        if(ticks<=0)continue;
                        attack.upkeep=TrainingResources.styleCost(attack.fixed,false,lv,potion,uptime,ticks,spell,prices,null);
                        for(var i:attack.fixed.values())if(i!=weapon)attack.upkeep-=repair(i)/45.0*uptime;
                        out.add(attack);
                    }
                }
            }
        }
        return out;
    }
    /** Attack speed never depends on accessories. Ample stats keep a poor
     * bare weapon from looking unusable; xp() still decides real totals. */
    private int ticks(Cast attack){
        var kit=new EnumMap<>(attack.fixed);kit.put(GearSlot.FEET,statsOnly(300,100));
        var plan=score(kit,false,lv,potion,prayers,uptime,attack.spell,0,prices,allowLevels);
        return plan==null?-1:plan.result.getAttackSpeed();
    }
    /** null: any cape that does not trigger Charge, or none. */
    private List<Item> capes(Spell spell){
        var out=new ArrayList<Item>();out.add(null);
        if(spell!=null&&spell.god()!=0)for(var i:available(GearSlot.CAPE))if(charges(spell,i)){out.add(i);break;}
        return out;
    }
    private boolean charges(Spell spell,Item cape){return spell!=null&&spell.charge(lv,Map.of(GearSlot.CAPE,cape));}

    // ---- Set bonuses ---------------------------------------------------

    private static final Map<SetBonus,Set<GearSlot>> SET_SLOTS=Map.of(SetBonus.NONE,Set.of(),
        SetBonus.VOID,Set.of(GearSlot.HEAD,GearSlot.BODY,GearSlot.LEGS,GearSlot.HANDS),
        SetBonus.ELITE_VOID,Set.of(GearSlot.HEAD,GearSlot.BODY,GearSlot.LEGS,GearSlot.HANDS),
        SetBonus.AHRIM,Set.of(GearSlot.HEAD,GearSlot.BODY,GearSlot.LEGS,GearSlot.NECK));
    /** SetBonus.NONE never credits a bonus, even for a kit that has one: that kit
     * is valued exactly by its own set case and cannot be lost. */
    static boolean inSet(Item i,SetBonus set){
        var slot=i.gear.getSlot();
        if(!SET_SLOTS.get(set).contains(slot))return true;
        String n=i.gear.getNormalizedName();
        if(set==SetBonus.AHRIM)return slot==GearSlot.NECK?damnedAmulet(i):n.startsWith("ahrim's ");
        switch(slot){
            case HEAD:return n.contains("void mage helm");
            case HANDS:return n.contains("void knight gloves");
            case BODY:return n.contains("elite void top")||set==SetBonus.VOID&&n.contains("void knight top");
            default:return n.contains("elite void robe")||set==SetBonus.VOID&&n.contains("void knight robe");
        }
    }
    private static boolean damnedAmulet(Item i){return i.gear.getId()==12851||i.gear.getId()==12853;}
    /** Real wearable pieces that complete the set, or null if impossible. */
    private Map<GearSlot,Item> representative(SetBonus set){
        var pieces=new EnumMap<GearSlot,Item>(GearSlot.class);
        for(var slot:SET_SLOTS.get(set)){
            Item found=null;
            // Ordinary Void must not use two elite pieces: that is elite Void.
            for(var i:available(slot))if(inSet(i,set)&&(found==null||set==SetBonus.VOID&&inSet(found,SetBonus.ELITE_VOID)&&!inSet(i,SetBonus.ELITE_VOID)))found=i;
            if(found==null)return null;
            pieces.put(slot,found);
        }
        if(set==SetBonus.VOID&&inSet(pieces.get(GearSlot.BODY),SetBonus.ELITE_VOID)&&inSet(pieces.get(GearSlot.LEGS),SetBonus.ELITE_VOID))return null;
        return pieces;
    }

    // ---- Slot choices --------------------------------------------------

    /** Repair units: GP per 45 active hours. */
    private static int repair(Item i){
        String n=i.gear.getNormalizedName();var slot=i.gear.getSlot();
        if(n.startsWith("blue moon ")&&slot!=GearSlot.WEAPON)return 1_500_000;
        if(n.startsWith("ahrim's ")||n.startsWith("karil's "))switch(slot){
            case HEAD:return 180_000;case BODY:return 270_000;case LEGS:return 240_000;default:return 0;
        }
        return damnedAmulet(i)?UNPRICED:0;
    }
    private int flags(Item i,Cast attack){
        int id=i.gear.getId(),f=PrayerSupply.equippedBoost(id)?RESTORE:0;
        String element=attack.element();
        if(!element.isEmpty()&&i.gear.getSlot()==GearSlot.NECK&&(id==34428||i.gear.getNormalizedName().equals("amulet of "+element)))f|=ELEMENT;
        if(id==777&&attack.bolt())f|=CHAOS;
        if(id==31106&&!attack.twoHanded)f|=CONFLICTION;
        if(id==22975)f|=BRIMSTONE;
        return f;
    }
    private Choice<Item> choice(Item first,Item second,long cost,Cast attack){
        int a=0,d=0,p=0,r=0,f=0;
        for(var i:new Item[]{first,second})if(i!=null){
            a+=i.gear.getOffensive().getMagic();d+=i.gear.getBonuses().getMagicDamage();p+=i.gear.getBonuses().getPrayer();
            r+=repair(i);f|=flags(i,attack);
            // Virtus adds its Ancient bonus per piece, so it is additive too.
            if(attack.ancient()&&i.gear.getNormalizedName().startsWith("virtus "))d+=virtus(i)?30:0;
        }
        return new Choice<>(first,second,cost,a,d,0,p,r,f);
    }
    private static boolean virtus(Item i){
        String n=i.gear.getNormalizedName();return n.contains("virtus mask")||n.contains("virtus robe top")||n.contains("virtus robe bottom");
    }
    private long capital(Item... items){
        var kit=new EnumMap<GearSlot,Item>(GearSlot.class);
        for(var i:items)if(i!=null)kit.put(i.gear.getSlot(),i);
        return kitCost(kit,owned,prices,lv);
    }
    private boolean fits(Item i,GearSlot slot,Cast attack){
        if(!inSet(i,attack.set))return false;
        if(slot==GearSlot.SHIELD)return !attack.twoHanded&&tomeRune(i)==tomeRune(attack.tome);
        // Real capes must agree with the attack on Charge XP and rune cost.
        return slot!=GearSlot.CAPE||charges(attack.spell,i)==attack.charged;
    }
    private boolean mayBeEmpty(GearSlot slot,Cast attack){
        return !SET_SLOTS.get(attack.set).contains(slot)&&!(slot==GearSlot.SHIELD&&attack.tome!=null)&&!(slot==GearSlot.CAPE&&attack.charged);
    }
    private List<List<Choice<Item>>> choices(Cast attack){
        var out=new ArrayList<List<Choice<Item>>>();var pair=new EnumMap<GearSlot,List<Item>>(GearSlot.class);
        for(var slot:List.of(GearSlot.HEAD,GearSlot.BODY,GearSlot.LEGS,GearSlot.NECK,GearSlot.CAPE,GearSlot.RING,GearSlot.SHIELD,GearSlot.HANDS,GearSlot.FEET)){
            var items=new ArrayList<Item>();if(mayBeEmpty(slot,attack))items.add(null);
            for(var i:available(slot))if(fits(i,slot,attack))items.add(i);
            if(slot==GearSlot.HANDS||slot==GearSlot.FEET){pair.put(slot,items);continue;}
            var row=new ArrayList<Choice<Item>>();
            for(var i:items){long c=i==null?0:capital(i);if(c<=budget&&c!=Long.MAX_VALUE)row.add(choice(i,null,c,attack));}
            out.add(row);
        }
        // Confliction gauntlets, Avernic treads and Eye of Ayak can share
        // demon tears. Price them together, never as independent discounts.
        boolean eye=ledger&&attack.weapon.gear.getId()==31113;long weapon=eye?capital(attack.weapon):0;
        var row=new ArrayList<Choice<Item>>();
        for(var h:pair.get(GearSlot.HANDS))for(var f:pair.get(GearSlot.FEET)){
            long c;
            if(eye){c=capital(attack.weapon,h,f);if(c!=Long.MAX_VALUE)c-=weapon;}
            else if(ledger&&h!=null&&f!=null&&CraftingLedger.recipe(h.gear.getId())&&CraftingLedger.recipe(f.gear.getId()))c=capital(h,f);
            else c=CraftingLedger.add(h==null?0:capital(h),f==null?0:capital(f));
            if(c>=0&&c<=budget&&c!=Long.MAX_VALUE)row.add(choice(h,f,c,attack));
        }
        out.add(row);return out;
    }
    @Override EconomicSearch.Option confirm(Goal goal,Best<Item> best){
        var cast=(Cast)best.attack;var kit=new EnumMap<GearSlot,Item>(GearSlot.class);
        kit.put(GearSlot.WEAPON,cast.weapon);if(cast.ammo!=null)kit.put(GearSlot.AMMO,cast.ammo);
        for(var i:best.accessories)kit.put(i.gear.getSlot(),i);
        long cost=kitCost(kit,owned,prices,lv);
        if(cost==Long.MAX_VALUE||cost>budget)return null;
        var plan=score(kit,false,lv,potion,prayers,uptime,cast.spell,cost,prices,allowLevels);
        if(plan==null)return null;
        int prayer=freeAmmoSlot(plan,false)?blessing:0;boolean restore=inventoryRestore;
        for(var i:kit.values()){prayer+=i.gear.getBonuses().getPrayer();restore|=PrayerSupply.equippedBoost(i.gear.getId());}
        double upkeep=plan.upkeep+(autoPrayer?PrayerSupply.gpPerHour(prices.getOrDefault(2434,0L),prayerPoints,drain,prayer,restore):0);
        double minutes=PrayerSustain.minutes(prayerPoints,drain,prayer);
        if(!confirms(goal,best,plan.xp,cost,upkeep,minutes))return null;
        return new EconomicSearch.Option(plan,minutes,upkeep);
    }
}
