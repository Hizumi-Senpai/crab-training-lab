package com.keida.ctl;

import java.util.*;
import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleScoring.*;

/** Exact bounded search for the four displayed Magic winners only. It is
 * not a frontier: use EconomicSearch when every trade-off is required.
 *
 * Gemstone Crab XP for a fixed attack depends on total Magic accuracy, total
 * Magic damage and a few effects. Capital, prayer and repairs are additive.
 * An Attack fixes everything else that is not additive: weapon, spell, set
 * bonus, tome and Charge. Each goal then needs only the totals it uses.
 *
 * MagicWinnerModelTest compares this projection with the authoritative
 * scorer for every catalog item; a new effect must be represented here.
 * Winners are rescored in full, and any disagreement is reported so the
 * caller can use the reference search. Single-worker; not reusable. */
final class MagicWinnerSearch {
    static final long DEFAULT_LIMIT=1_000_000,EXTENDED_LIMIT=10_000_000;
    static final int DEFAULT_LIVE_KITS=65_536;
    enum Goal { XP,UPKEEP,GP_PER_XP,PRAYER }

    static final class Result {
        final boolean complete,verified;final String limitReason;final long work;
        final Map<Goal,EconomicSearch.Option> winners;
        private Result(boolean complete,boolean verified,String reason,long work,Map<Goal,EconomicSearch.Option> winners){
            this.complete=complete;this.verified=verified;limitReason=reason;this.work=work;this.winners=Collections.unmodifiableMap(winners);
        }
        Optional<EconomicSearch.Option> winner(Goal goal){return Optional.ofNullable(winners.get(goal));}
    }

    // Effect flags that can only help. ELEMENT: matching elemental amulet;
    // CHAOS: chaos gauntlets on a bolt; RESTORE: larger prayer potion doses.
    static final int ELEMENT=1,CHAOS=2,CONFLICTION=4,BRIMSTONE=8,RESTORE=16;
    private static final int XP_FLAGS=15;
    /** Added to repair units when the kit's running cost cannot be priced. */
    private static final int UNPRICED=1<<29;
    enum SetBonus { NONE,VOID,ELITE_VOID,AHRIM }

    /** Which totals can still matter; fewer totals means stronger pruning. */
    private enum Totals {
        XP(false,false),PRAYER(true,false),ALL(true,true);
        final boolean prayer,upkeep;
        Totals(boolean prayer,boolean upkeep){this.prayer=prayer;this.upkeep=upkeep;}
        boolean covers(Sum a,Sum b){
            int flags=upkeep?XP_FLAGS|RESTORE:XP_FLAGS;
            return a.cost<=b.cost&&a.accuracy>=b.accuracy&&a.damage>=b.damage&&(b.flags&~a.flags&flags)==0
                &&(!prayer||a.prayer>=b.prayer)&&(!upkeep||a.repair<=b.repair);
        }
    }
    private static class Sum {
        final long cost;final int accuracy,damage,prayer,repair,flags;
        Sum(long cost,int accuracy,int damage,int prayer,int repair,int flags){
            this.cost=cost;this.accuracy=accuracy;this.damage=damage;this.prayer=prayer;this.repair=repair;this.flags=flags;
        }
    }
    /** One slot choice, or gloves and boots together. */
    static final class Choice extends Sum {
        final Item first,second;
        Choice(Item first,Item second,long cost,int accuracy,int damage,int prayer,int repair,int flags){
            super(cost,accuracy,damage,prayer,repair,flags);this.first=first;this.second=second;
        }
    }
    private static final class Partial extends Sum {
        static final Partial EMPTY=new Partial(null,null,0,0,0,0,0,0);
        final Partial previous;final Choice choice;double[] bound;
        private Partial(Partial previous,Choice choice,long cost,int accuracy,int damage,int prayer,int repair,int flags){
            super(cost,accuracy,damage,prayer,repair,flags);this.previous=previous;this.choice=choice;
        }
        Partial with(Choice c){
            return new Partial(this,c,CraftingLedger.add(cost,c.cost),accuracy+c.accuracy,damage+c.damage,prayer+c.prayer,repair+c.repair,flags|c.flags);
        }
        void into(Map<GearSlot,Item> kit){
            for(var p=this;p.choice!=null;p=p.previous)
                for(var i:new Item[]{p.choice.first,p.choice.second})if(i!=null)kit.put(i.gear.getSlot(),i);
        }
    }
    /** Remaining slots, and what the slots from each depth onward can add. */
    private static final class Slots {
        List<List<Choice>> choices;
        Partial[][] offence;      // best accuracy/damage/effect completions, ignoring budget
        long[][] prayerCost;int[][] prayerBest; // most prayer for at most this capital
        int[] leastRepair,restore;
    }
    private static final class Best {
        double[] key;Attack attack;Map<GearSlot,Item> kit;
        boolean improvedBy(double[] k){return key==null||compare(k,key)<0;}
        void set(double[] k,Attack a,Partial head,Partial tail){
            key=k;attack=a;kit=new EnumMap<>(GearSlot.class);kit.put(GearSlot.WEAPON,a.weapon);
            if(a.ammo!=null)kit.put(GearSlot.AMMO,a.ammo);
            head.into(kit);if(tail!=null)tail.into(kit);
        }
    }
    private static int compare(double[] a,double[] b){
        for(int i=0;i<a.length;i++){int c=Double.compare(a[i]+0.0,b[i]+0.0);if(c!=0)return c;}
        return 0;
    }
    private static final class Stopped extends RuntimeException {
        Stopped(String reason){super(reason,null,false,false);}
    }

    private final GearCatalog.Levels lv;
    private final Set<Integer> owned;
    private final Map<Integer,Long> prices;
    private final long budget,limit;
    private final int liveKits;
    private final PrayerBonuses prayers;
    private final double uptime;
    private final boolean potion,allowLevels,autoPrayer,inventoryRestore,ledger;
    private final int prayerPoints,drain,blessing,selectedWeapon;
    private final Spell selectedSpell;
    private final StyleCandidates.Candidates candidates;
    private final SpellCeiling.Roll scratch=new SpellCeiling.Roll();
    private final Map<List<Object>,Optional<Slots>> slotCache=new HashMap<>();
    private long work;

    MagicWinnerSearch(GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,
            PrayerBonuses prayers,double uptime,Spell selectedSpell,boolean allowLevels,int prayerPoints,int drain,
            long limit,int liveKits,boolean autoPrayer,boolean inventoryRestore,int selectedWeapon){
        if(limit<=0||liveKits<=0||budget<0)throw new IllegalArgumentException("invalid search limits");
        this.lv=lv;this.owned=Set.copyOf(owned);this.prices=scenarioPrices(prices,owned,selectedSpell,lv);this.budget=budget;
        this.potion=potion;this.prayers=prayers;this.uptime=uptime;this.selectedSpell=selectedSpell;this.allowLevels=allowLevels;
        this.prayerPoints=prayerPoints;this.drain=drain;this.limit=limit;this.liveKits=liveKits;this.autoPrayer=autoPrayer;
        this.inventoryRestore=inventoryRestore;this.selectedWeapon=selectedWeapon;
        ledger=CraftingLedger.active(lv);blessing=blessingPrayer(bestBlessing(this.owned,0));
        candidates=StyleCandidates.eligibleCandidates(false,lv,this.owned,this.prices,budget,allowLevels);
    }

    Result run(){
        try{
            var attacks=attacks();
            var winners=new EnumMap<Goal,EconomicSearch.Option>(Goal.class);
            for(var goal:Goal.values()){
                var best=solve(attacks,goal);
                if(best.key==null)continue;
                var option=confirm(goal,best);
                if(option==null)return new Result(false,false,"winner verification failed",work,Map.of());
                winners.put(goal,option);
            }
            return new Result(true,true,"",work,winners);
        }catch(Stopped stop){
            // Never expose a partial winner as optimal.
            return new Result(false,true,stop.getMessage(),work,Map.of());
        }
    }
    private void work(long units){
        checkCancelled();
        work+=units;if(work>limit){work=limit;throw new Stopped("work limit");}
    }

    // ---- Attacks -------------------------------------------------------

    /** A legal weapon/spell with fixed set bonus, tome and Charge state. */
    final class Attack {
        final Item weapon,ammo,tome;final Spell spell;final SetBonus set;final boolean charged,twoHanded;
        final long cost;
        final Map<GearSlot,Item> fixed;
        private final SpellCeiling direct;
        private final int accuracy,damage,prayer;
        private double upkeep;private Slots slots;private double[] bound;
        private final Map<Long,Double> scored=new HashMap<>();
        private final List<EnumMap<GearSlot,Item>> effectKits=new ArrayList<>(Collections.nCopies(XP_FLAGS+1,null));
        private Attack(Item weapon,Item ammo,Spell spell,SetBonus set,Item tome,Item cape,Map<GearSlot,Item> pieces){
            this.weapon=weapon;this.ammo=ammo;this.spell=spell;this.set=set;this.tome=tome;charged=cape!=null;
            twoHanded=weapon.gear.isTwoHanded();cost=candidates.costs.get(weapon);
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

        /** XP/hr for accessory totals, or NaN if the attack cannot award XP. */
        double xp(int flags,int extraAccuracy,int extraDamage){
            flags&=XP_FLAGS;int a=accuracy+extraAccuracy,d=damage+extraDamage;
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
                    int f=MagicWinnerSearch.this.flags(i,this)&XP_FLAGS;
                    if(f!=0&&(flags&f)==f){kit.put(slot,i);break;}
                }
                effectKits.set(flags,kit);
            }
            return kit;
        }
        /** GP/hr; infinite when any part of the kit cannot be priced. */
        double upkeep(int repair,int extraPrayer,int flags){
            if(repair>=UNPRICED||!Double.isFinite(upkeep))return Double.POSITIVE_INFINITY;
            double restore=!autoPrayer?0:PrayerSupply.gpPerHour(prices.getOrDefault(2434,0L),prayerPoints,drain,prayer+extraPrayer,
                inventoryRestore||(flags&RESTORE)!=0||PrayerSupply.equippedBoost(weapon.gear.getId()));
            double total=upkeep+repair/45.0*uptime+restore;
            return Double.isFinite(total)?total:Double.POSITIVE_INFINITY;
        }
        double minutes(int extraPrayer){return PrayerSustain.minutes(prayerPoints,drain,prayer+extraPrayer);}
    }
    private static Item statsOnly(int accuracy,int damage){
        return new Item(("M\t999999\tstats only\tfeet\t\t0\t0\t\t0\t0\t0\t0\t0\t0\t0\t"+accuracy+"\t"+damage+"\t-\tbuy\t0\t0").split("\t",-1));
    }
    private List<Item> available(GearSlot slot){return candidates.by.getOrDefault(slot,List.of());}

    List<Attack> attacks(){
        var tomes=new ArrayList<Item>();tomes.add(null);var runes=new HashSet<Integer>();
        for(var i:available(GearSlot.SHIELD))if(tomeRune(i)!=0&&runes.add(tomeRune(i)))tomes.add(i);
        var sets=new EnumMap<SetBonus,Map<GearSlot,Item>>(SetBonus.class);
        for(var set:SetBonus.values()){var pieces=representative(set);if(pieces!=null)sets.put(set,pieces);}
        var out=new ArrayList<Attack>();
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
                        var attack=new Attack(weapon,a,spell,set.getKey(),tome,cape,set.getValue());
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
    private int ticks(Attack attack){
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
    private int flags(Item i,Attack attack){
        int id=i.gear.getId(),f=PrayerSupply.equippedBoost(id)?RESTORE:0;
        String element=attack.element();
        if(!element.isEmpty()&&i.gear.getSlot()==GearSlot.NECK&&(id==34428||i.gear.getNormalizedName().equals("amulet of "+element)))f|=ELEMENT;
        if(id==777&&attack.bolt())f|=CHAOS;
        if(id==31106&&!attack.twoHanded)f|=CONFLICTION;
        if(id==22975)f|=BRIMSTONE;
        return f;
    }
    private Choice choice(Item first,Item second,long cost,Attack attack){
        int a=0,d=0,p=0,r=0,f=0;
        for(var i:new Item[]{first,second})if(i!=null){
            a+=i.gear.getOffensive().getMagic();d+=i.gear.getBonuses().getMagicDamage();p+=i.gear.getBonuses().getPrayer();
            r+=repair(i);f|=flags(i,attack);
            // Virtus adds its Ancient bonus per piece, so it is additive too.
            if(attack.ancient()&&i.gear.getNormalizedName().startsWith("virtus "))d+=virtus(i)?30:0;
        }
        return new Choice(first,second,cost,a,d,p,r,f);
    }
    private static boolean virtus(Item i){
        String n=i.gear.getNormalizedName();return n.contains("virtus mask")||n.contains("virtus robe top")||n.contains("virtus robe bottom");
    }
    private long capital(Item... items){
        var kit=new EnumMap<GearSlot,Item>(GearSlot.class);
        for(var i:items)if(i!=null)kit.put(i.gear.getSlot(),i);
        return kitCost(kit,owned,prices,lv);
    }
    private boolean fits(Item i,GearSlot slot,Attack attack){
        if(!inSet(i,attack.set))return false;
        if(slot==GearSlot.SHIELD)return !attack.twoHanded&&tomeRune(i)==tomeRune(attack.tome);
        // Real capes must agree with the attack on Charge XP and rune cost.
        return slot!=GearSlot.CAPE||charges(attack.spell,i)==attack.charged;
    }
    private boolean mayBeEmpty(GearSlot slot,Attack attack){
        return !SET_SLOTS.get(attack.set).contains(slot)&&!(slot==GearSlot.SHIELD&&attack.tome!=null)&&!(slot==GearSlot.CAPE&&attack.charged);
    }
    /** Every legal choice before dominance; the model test checks these. */
    List<List<Choice>> choices(Attack attack){
        var out=new ArrayList<List<Choice>>();var pair=new EnumMap<GearSlot,List<Item>>(GearSlot.class);
        for(var slot:List.of(GearSlot.HEAD,GearSlot.BODY,GearSlot.LEGS,GearSlot.NECK,GearSlot.CAPE,GearSlot.RING,GearSlot.SHIELD,GearSlot.HANDS,GearSlot.FEET)){
            var items=new ArrayList<Item>();if(mayBeEmpty(slot,attack))items.add(null);
            for(var i:available(slot))if(fits(i,slot,attack))items.add(i);
            if(slot==GearSlot.HANDS||slot==GearSlot.FEET){pair.put(slot,items);continue;}
            var row=new ArrayList<Choice>();
            for(var i:items){long c=i==null?0:capital(i);if(c<=budget&&c!=Long.MAX_VALUE)row.add(choice(i,null,c,attack));}
            out.add(row);
        }
        // Confliction gauntlets, Avernic treads and Eye of Ayak can share
        // demon tears. Price them together, never as independent discounts.
        boolean eye=ledger&&attack.weapon.gear.getId()==31113;long weapon=eye?capital(attack.weapon):0;
        var row=new ArrayList<Choice>();
        for(var h:pair.get(GearSlot.HANDS))for(var f:pair.get(GearSlot.FEET)){
            long c;
            if(eye){c=capital(attack.weapon,h,f);if(c!=Long.MAX_VALUE)c-=weapon;}
            else if(ledger&&h!=null&&f!=null&&CraftingLedger.recipe(h.gear.getId())&&CraftingLedger.recipe(f.gear.getId()))c=capital(h,f);
            else c=CraftingLedger.add(h==null?0:capital(h),f==null?0:capital(f));
            if(c>=0&&c<=budget&&c!=Long.MAX_VALUE)row.add(choice(h,f,c,attack));
        }
        out.add(row);return out;
    }
    private Slots slots(Attack attack,Totals totals){
        // Everything that can change a choice list or its effect flags.
        var key=Arrays.<Object>asList(totals,attack.twoHanded,attack.set,tomeRune(attack.tome),attack.spell==null?0:attack.spell.god(),attack.charged,
            attack.element(),attack.bolt(),attack.ancient(),ledger&&attack.weapon.gear.getId()==31113);
        var known=slotCache.get(key);
        if(known==null){known=Optional.ofNullable(build(attack,totals));slotCache.put(key,known);}
        return known.orElse(null);
    }
    private Slots build(Attack attack,Totals totals){
        var s=new Slots();s.choices=new ArrayList<>();
        for(var row:choices(attack)){
            work(row.size());
            var kept=undominated(row,totals);
            if(kept.isEmpty())return null;
            s.choices.add(kept);
        }
        s.choices.sort(Comparator.comparingInt((List<Choice> row)->row.size()).reversed());
        int n=s.choices.size();
        s.offence=new Partial[n+1][];s.offence[n]=new Partial[]{Partial.EMPTY};
        s.prayerCost=new long[n+1][];s.prayerCost[n]=new long[]{0};s.prayerBest=new int[n+1][];s.prayerBest[n]=new int[]{0};
        s.leastRepair=new int[n+1];s.restore=new int[n+1];
        for(int depth=n-1;depth>=0;depth--){
            var row=s.choices.get(depth);var next=new ArrayList<Partial>();var prayer=new TreeMap<Long,Integer>();int least=Integer.MAX_VALUE;
            for(var c:row){
                work(1+s.offence[depth+1].length);
                for(var tail:s.offence[depth+1])next.add(tail.with(c));
                for(int i=0;i<s.prayerCost[depth+1].length;i++)
                    prayer.merge(CraftingLedger.add(c.cost,s.prayerCost[depth+1][i]),c.prayer+s.prayerBest[depth+1][i],Math::max);
                least=Math.min(least,c.repair);s.restore[depth]|=c.flags&RESTORE;
            }
            s.restore[depth]|=s.restore[depth+1];s.leastRepair[depth]=Math.min(UNPRICED,least+s.leastRepair[depth+1]);
            next.sort(Comparator.comparingInt((Partial p)->-p.accuracy).thenComparingInt(p->-p.damage)
                .thenComparingInt(p->-Integer.bitCount(p.flags&XP_FLAGS)).thenComparingLong(p->p.cost));
            var kept=new ArrayList<Partial>();
            next:for(var p:next){
                for(var q:kept)if(q.damage>=p.damage&&(p.flags&~q.flags&XP_FLAGS)==0)continue next;
                kept.add(p);
            }
            s.offence[depth]=kept.toArray(new Partial[0]);
            var costs=new ArrayList<Long>();var most=new ArrayList<Integer>();int high=Integer.MIN_VALUE;
            for(var e:prayer.entrySet())if(e.getKey()<=budget&&e.getValue()>high){high=e.getValue();costs.add(e.getKey());most.add(high);}
            s.prayerCost[depth]=costs.stream().mapToLong(Long::longValue).toArray();s.prayerBest[depth]=most.stream().mapToInt(Integer::intValue).toArray();
        }
        return s;
    }
    private static final Comparator<Sum> CHEAPEST=Comparator.comparingLong((Sum s)->s.cost).thenComparingInt(s->-s.accuracy).thenComparingInt(s->-s.damage);
    private <T extends Sum> List<T> undominated(List<T> rows,Totals totals){
        rows.sort(CHEAPEST);var kept=new ArrayList<T>();
        next:for(var row:rows){
            checkCancelled();
            for(var better:kept)if(totals.covers(better,row))continue next;
            kept.add(row);
        }
        return kept;
    }

    // ---- Search --------------------------------------------------------

    /** Lexicographic goal, smaller is better. Every goal ends with running
     * cost, so equal winners prefer the cheaper kit to train with. */
    private static double[] key(Goal goal,double xp,double cost,double upkeep,double minutes){
        switch(goal){
            case XP:return new double[]{-xp,cost,upkeep};
            case UPKEEP:return new double[]{upkeep,-xp,cost};
            case GP_PER_XP:return new double[]{TrainingEconomics.costPerMillion(xp,upkeep),-xp,cost};
            default:return new double[]{-minutes,-xp,cost,upkeep};
        }
    }
    private static Totals totals(Goal goal){
        return goal==Goal.XP?Totals.XP:goal==Goal.PRAYER?Totals.PRAYER:Totals.ALL;
    }
    private Best solve(List<Attack> attacks,Goal goal){
        var best=new Best();
        pass(attacks,goal,totals(goal),false,best);
        // Break exact XP/capital or prayer ties by running cost. Only kits
        // equal to the winner survive the bound, so this pass is small.
        if(best.key!=null&&totals(goal)!=Totals.ALL)pass(attacks,goal,Totals.ALL,true,best);
        return best;
    }
    private void pass(List<Attack> attacks,Goal goal,Totals totals,boolean ties,Best best){
        var open=new ArrayList<Attack>();
        for(var attack:attacks){
            attack.slots=slots(attack,totals);
            if(attack.slots==null)continue;
            attack.bound=bound(attack,Partial.EMPTY,0,goal,ties,best);
            if(attack.bound!=null)open.add(attack);
        }
        open.sort((a,b)->compare(a.bound,b.bound));
        if(!ties){
            // A narrow first look finds a strong winner that lets the
            // exact pass skip most attacks. It never decides the result.
            int tried=0;
            for(var attack:open)if(best.improvedBy(attack.bound)){extend(attack,goal,false,best,40);if(++tried==12)break;}
        }
        for(var attack:open)if(best.improvedBy(attack.bound))extend(attack,goal,ties,best,0);
    }
    /** Best conceivable key for any completion of this partial kit, or null
     * when none can improve on the current winner. */
    private double[] bound(Attack attack,Partial kit,int depth,Goal goal,boolean ties,Best best){
        var s=attack.slots;long left=budget-attack.cost-kit.cost;
        int more=mostPrayer(s,depth,left);
        if(more==Integer.MIN_VALUE)return null;
        // Unpriced until the tie pass, so any known running cost improves on it.
        double minutes=0,upkeep=Double.POSITIVE_INFINITY;
        if(goal==Goal.PRAYER){minutes=attack.minutes(kit.prayer+more);if(Double.isNaN(minutes))return null;}
        if(ties||totals(goal)==Totals.ALL){
            upkeep=attack.upkeep(Math.min(UNPRICED,kit.repair+s.leastRepair[depth]),kit.prayer+more,kit.flags|s.restore[depth]);
            if(!ties&&upkeep==Double.POSITIVE_INFINITY)return null;
        }
        if(best.key!=null&&(goal==Goal.PRAYER&&-minutes>best.key[0]||goal==Goal.UPKEEP&&upkeep>best.key[0]))return null;
        work(1+s.offence[depth].length);
        double xp=Double.NEGATIVE_INFINITY;
        for(var tail:s.offence[depth]){
            double value=attack.xp(kit.flags|tail.flags,kit.accuracy+tail.accuracy,kit.damage+tail.damage);
            if(value>xp)xp=value;
            // Each completion is a real kit. When affordable, it is a result.
            if(goal==Goal.XP&&!ties&&value>0&&tail.cost<=left){
                var k=key(goal,value,attack.cost+kit.cost+tail.cost,Double.POSITIVE_INFINITY,0);
                if(best.improvedBy(k))best.set(k,attack,kit,tail);
            }
        }
        if(!(xp>0))return null;
        var k=key(goal,xp,attack.cost+kit.cost,upkeep,minutes);
        return best.improvedBy(k)?k:null;
    }
    private static int mostPrayer(Slots s,int depth,long left){
        int i=Arrays.binarySearch(s.prayerCost[depth],left);if(i<0)i=-i-2;
        return i<0?Integer.MIN_VALUE:s.prayerBest[depth][i];
    }
    private void extend(Attack attack,Goal goal,boolean ties,Best best,int width){
        var totals=ties?Totals.ALL:totals(goal);var s=attack.slots;int slots=s.choices.size();
        List<Partial> layer=List.of(Partial.EMPTY);
        for(int depth=0;depth<slots;depth++){
            var next=new ArrayList<Partial>();
            for(var kit:layer){
                if(kit.bound!=null&&!best.improvedBy(kit.bound))continue;
                for(var c:s.choices.get(depth)){
                    if(c.cost>budget-attack.cost-kit.cost)break; // cheapest first
                    var made=kit.with(c);made.bound=bound(attack,made,depth+1,goal,ties,best);
                    if(made.bound==null)continue;
                    next.add(made);if(next.size()>liveKits)throw new Stopped("partial-kit memory limit");
                }
            }
            if(width>0){
                next.sort((a,b)->compare(a.bound,b.bound));
                layer=next.size()>width?new ArrayList<>(next.subList(0,width)):next;
            }else{
                next.removeIf(kit->!best.improvedBy(kit.bound));
                layer=undominated(next,totals);
            }
        }
        // With no slots left the bound is the kit's own exact value.
        for(var kit:layer)if(best.improvedBy(kit.bound))best.set(kit.bound,attack,kit,null);
    }

    /** Full scoring and settlement of the winner, or null on disagreement. */
    private EconomicSearch.Option confirm(Goal goal,Best best){
        long cost=kitCost(best.kit,owned,prices,lv);
        if(cost==Long.MAX_VALUE||cost>budget)return null;
        var plan=score(best.kit,false,lv,potion,prayers,uptime,best.attack.spell,cost,prices,allowLevels);
        if(plan==null)return null;
        int prayer=freeAmmoSlot(plan,false)?blessing:0;boolean restore=inventoryRestore;
        for(var i:best.kit.values()){prayer+=i.gear.getBonuses().getPrayer();restore|=PrayerSupply.equippedBoost(i.gear.getId());}
        double upkeep=plan.upkeep+(autoPrayer?PrayerSupply.gpPerHour(prices.getOrDefault(2434,0L),prayerPoints,drain,prayer,restore):0);
        double minutes=PrayerSustain.minutes(prayerPoints,drain,prayer);
        var actual=key(goal,plan.xp,cost,Double.isFinite(upkeep)?upkeep:Double.POSITIVE_INFINITY,minutes);
        for(int i=0;i<actual.length;i++)if(!near(actual[i],best.key[i]))return null;
        return new EconomicSearch.Option(plan,minutes,upkeep);
    }
    static boolean near(double a,double b){return a==b||Math.abs(a-b)<=1e-9*Math.max(1,Math.max(Math.abs(a),Math.abs(b)));}
}
