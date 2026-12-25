package com.keida.ctl;

import java.util.*;
import java.util.function.*;
import java.util.regex.Pattern;
import com.bestdps.data.StatBlock;

/** Narrow, explicit ordinary armour equivalence for economic search only.
 * Not a general name/stats alias rule. Only explicitly reviewed owned
 * special variants may share a key; charged pieces and unknown effects do not. Actual
 * eligible ID and acquisition price are preserved on the retained witness.
 */
final class EconomicCompression {
    private static final Pattern PLAIN=Pattern.compile(
        "(?:(?:bronze|iron|steel|black|mithril|adamant|rune) (?:full helm|med helm|platebody|platelegs|plateskirt|chainbody)|(?:green|blue|red|black) d'hide (?:body|chaps|vambraces))(?: \\([gt]\\))?");
    // Explicit ordinary stat-only accessories in the current crab model.
    // Excludes sets, charge/degrade effects, prayer restoration boosters,
    // recovery capes, salve/berserker necklaces, special rings and shields.
    private static final Set<String> SIMPLE=Set.of(
        "amulet of power","amulet of glory","amulet of fury","amulet of torture",
        "necklace of anguish","occult necklace","holy symbol","unholy symbol",
        "tormented bracelet","barrows gloves","dragon gloves","rune gloves",
        "adamant gloves","mithril gloves","black gloves","steel gloves","iron gloves","bronze gloves",
        "ranger boots","wizard boots","infinity boots","devout boots",
        "archers ring","archers ring (i)","venator ring","magus ring",
        "berserker ring","berserker ring (i)","warrior ring","warrior ring (i)",
        "seers ring","seers ring (i)","tyrannical ring","tyrannical ring (i)",
        "brimstone boots","dragon boots","climbing boots");
    // Reviewed R/M stat-only armour rows; exact IDs avoid accidental
    // inclusion of similarly named charged or set-effect equipment.
    private static final Set<Integer> STYLE_ARMOUR=Set.of(
        4089,4091,4093,4095,4097,4099,4101,4103,4105,4107,4109,4111,4113,4115,4117,
        23047,23050,23053,23056,23059,26531,26533,26535,26537,26539,
        6916,6918,6920,6924,12419,12420,12421,12457,12458,12459,
        11826,11828,11830,21018,21021,21024,24664,24666,24668,
        24288,24291,24294,27226,27229,27232,27235,27238,27241,
        // Reviewed stat-only for the economic objectives (not health/AFK):
        // prayer robes, ordinary hats/leather, third age, god rune/d'hide,
        // ceremonial robes, ordinary accessories and non-tome offhands.
        426,428,538,540,542,544,546,548,577,579,581,656,658,660,662,664,1017,1033,1035,
        1063,1095,1129,1167,1169,2581,2900,2910,2920,2930,2940,
        2655,2657,2663,2665,2671,2673,3478,3479,3480,12462,12464,12466,12472,12474,12476,12482,12484,12486,
        7390,7392,7394,7396,12449,12451,12453,12455,23258,23381,23384,
        10330,10332,10334,10336,10338,10340,10342,10344,10364,10366,
        20199,20202,23336,23339,26221,26223,26225,26227,26229,28933,28936,28939,
        10370,10378,10386,12492,12500,12508,19921,19924,19927,19930,19933,19936,
        3385,3387,3389,3391,3393,13385,13387,13389,20517,20520,20595,27115,27117,27119,
        5574,5575,5576,9672,9674,9676,9678,1725,1727,19707,22249,23354,
        778,10077,11126,19997,12598,13235,13237,13239,26235,4129,4131,12391,22234,
        2659,2667,2675,12468,12478,12488,6889,11924,11926,12806,12807,12829,12831,
        21000,22275,22278,22281,22284,25985,12437,23345);
    private EconomicCompression(){}
    static boolean ordinary(String name){return family(name)!=null||SIMPLE.contains(name.toLowerCase(Locale.ROOT));}
    static int[] styleStats(OtherStyleOptimizer.Item i){
        if(i==null||(!ordinary(i.gear.getName())&&!STYLE_ARMOUR.contains(i.gear.getId()))||i.gear.getSlot()==com.bestdps.data.GearSlot.WEAPON||
            i.gear.getSlot()==com.bestdps.data.GearSlot.AMMO||
            (i.gear.getSlot()==com.bestdps.data.GearSlot.CAPE||i.gear.getSlot()==com.bestdps.data.GearSlot.SHIELD)&&!STYLE_ARMOUR.contains(i.gear.getId())||
            PrayerSupply.equippedBoost(i.gear.getId()))return null;
        var o=i.gear.getOffensive();var b=i.gear.getBonuses();
        return new int[]{o.getRanged(),o.getMagic(),b.getRangedStrength(),b.getMagicDamage(),b.getStrength(),b.getPrayer()};
    }
    /** Only the selected attack model consumes these ordinary stats.
     * Ranged retains melee strength for atlatl/hunter weapons; prayer is
     * always retained. No special-effect rows enter this projection. */
    static int[] styleStats(OtherStyleOptimizer.Item i,boolean range){
        int[] all=styleStats(i);
        if(all==null)return null;
        return range?new int[]{all[0],all[2],all[4],all[5]}:
            new int[]{all[1],all[3],all[5]};
    }
    static int[] styleStats(OtherStyleOptimizer.Item i,boolean range,OtherStyleOptimizer.Item weapon){
        var all=styleStats(i,range);
        if(all==null||!range)return all;
        String name=weapon.gear.getNormalizedName();
        return weapon.atlatl()||name.contains("hunter's spear")?all:new int[]{all[0],all[1],all[3]};
    }
    /** Model-specific accessory projection. Nonzero token preserves an
     * effect family; null projection preserves the exact unknown identity.
     * The last coordinate is negative repair cost per 45 active hours.
     * No shared recipe or hypothetical level may use this projection. */
    static final class Projection {
        final int[] stats;final int token;
        Projection(int[] stats,int token){this.stats=stats;this.token=token;}
    }
    private static final Set<Integer> INERT=Set.of(
        6922,11128,11133,11832,11834,12601,12817,12821,20716,22326,22327,22328,
        22557,23246,25576,29280,29283,29286,29289,29801,29806,30066,30073,30076,30079,30082,
        30750,30753,30756,31081,31088,31091,31092,31093,31094,31095,31096,31097,33639);
    static int dimensions(boolean range,OtherStyleOptimizer.Item w){
        return range&&(w.atlatl()||w.gear.getNormalizedName().contains("hunter's spear"))?5:4;
    }
    static Projection projection(OtherStyleOptimizer.Item i,boolean range,OtherStyleOptimizer.Item w,
                                  List<OtherStyleOptimizer.Spell> spells){
        int id=i.gear.getId();var slot=i.gear.getSlot();
        var ordinary=styleStats(i,range,w);
        if(ordinary!=null)return new Projection(Arrays.copyOf(ordinary,ordinary.length+1),0);
        if(slot==com.bestdps.data.GearSlot.WEAPON||slot==com.bestdps.data.GearSlot.AMMO)return null;
        int token=0,repair=0;
        String name=i.gear.getNormalizedName(),weapon=w.gear.getNormalizedName();
        int family=specialFamily(id);
        if(family!=0&&slot!=com.bestdps.data.GearSlot.CAPE)token=-family;
        else if(OtherStyleOptimizer.skillCapeRecovery(i)){
            token=range?-200099:0;
        }else if(Set.of(10498,10499,13337,22109,21898,27374,27363).contains(id)){
            // Identical recovery behavior, but never merge a prayer booster.
            token=range?-200000-(int)Math.round(OtherStyleOptimizer.recovery(i)*100):0;
        }else if(Set.of(2412,2413,2414,21791,21793,21795,21776,21784,21780).contains(id)){
            token=spells.stream().anyMatch(x->x.god()!=0)?-210000-OtherStyleOptimizer.godCape(i):0;
        }else if(Set.of(26241,26243,26245,30437,30439,30441).contains(id)){
            token=spells.stream().anyMatch(OtherStyleOptimizer.Spell::ancient)?-220000:0;
        }else if(Set.of(4708,4712,4714,4732,4736,4738,4856,4857,4858,4859,
                   4868,4869,4870,4871,4874,4875,4876,4877,4928,4929,4930,4931,
                   4940,4941,4942,4943,4946,4947,4948,4949,30445,30447,30449,
                   30519,30521,30523,30525,30527,30529,30531,30533,30535,30537,30539,30541).contains(id)){
            repair=slot==com.bestdps.data.GearSlot.HEAD?180000:slot==com.bestdps.data.GearSlot.BODY?270000:240000;
            if(weapon.startsWith("ahrim's ")&&name.startsWith("ahrim's "))token=-230001;
            if(weapon.startsWith("karil's ")&&name.startsWith("karil's "))token=-230002;
        }else if(Set.of(29004,29007,29010,29013,29016,29019,29031,29033,29035,29037,29039,29041).contains(id)){
            repair=name.startsWith(range?"eclipse moon ":"blue moon ")?1500000:0;
            // Sustained Magic direct-hit model has no Blue Moon set proc.
            // Preserve Ranged Moon identity for separate effect review.
            token=range?(name.startsWith("eclipse moon ")?-240001:-240002):0;
        }else if(Set.of(34407,34413,34419,34425,34428).contains(id)&&!range){
            int mask=0;
            for(var spell:spells){
                String element=spell.stats.getElement();
                if(element.isEmpty())continue;
                if(id==34428||name.equals("amulet of "+element)){
                    mask|=element.equals("air")?1:element.equals("water")?2:element.equals("earth")?4:element.equals("fire")?8:0;
                }
            }
            token=mask==0?0:-250000-mask;
        }else if(!range&&OtherStyleOptimizer.tomeRune(id)!=0){
            int rune=OtherStyleOptimizer.tomeRune(id);
            // A charged tome cannot affect direct casts that neither use
            // its supplied rune nor match its elemental damage effect.
            String element=rune==554?"fire":rune==555?"water":"earth";
            if(spells.stream().anyMatch(spell->spell.runes().containsKey(rune)||
                spell.stats.getElement().equals(element)))return null;
        }else if(!range&&id==777){
            if(spells.stream().anyMatch(spell->spell.stats.getName().endsWith("Bolt")))return null;
        }else if(!range&&id==31106&&w.gear.isTwoHanded()){
            // Accuracy reroll requires one-handed weapon.
        }else if(INERT.contains(id)){
            // These effects do not enter the current XP/capital/upkeep/prayer model.
            // In particular, this is not AFK or defensive/health equivalence.
        }else return null;
        if(PrayerSupply.equippedBoost(id))return null;
        var a=i.gear.getOffensive();var b=i.gear.getBonuses();
        int[] v=range?(dimensions(range,w)==5?new int[]{a.getRanged(),b.getRangedStrength(),b.getStrength(),b.getPrayer(),-repair}:
            new int[]{a.getRanged(),b.getRangedStrength(),b.getPrayer(),-repair}):
            new int[]{a.getMagic(),b.getMagicDamage(),b.getPrayer(),-repair};
        return new Projection(v,token);
    }
    static int[] meleeStats(BudgetOptimizer.Choice c){
        if(c==null||c.assembly)return null;
        var g=c.gear;var e=g.entry;
        if(!ordinary(e.name)||e.slot==GearCatalog.Slot.WEAPON||e.slot==GearCatalog.Slot.CAPE||
            e.slot==GearCatalog.Slot.SHIELD||e.moon||e.mechanic!=GearCatalog.Mechanic.NORMAL)return null;
        return new int[]{g.stab,g.slash,g.crush,g.str,g.defence,g.prayer};
    }
    /** Damage-dependent hourly costs are not monotone in accuracy.
     * Preserve all four offensive axes exactly, while still compressing
     * defence, prayer and capital. Also safe across low-max-hit thresholds. */
    static int[] chargeSensitiveMelee(int[] stats){
        if(stats==null)return null;
        var v=Arrays.copyOf(stats,stats.length+4);
        for(int i=0;i<4;i++)v[stats.length+i]=-stats[i];
        return v;
    }
    static boolean covers(int[] better,int[] worse){
        if(better==null||worse==null||better.length!=worse.length)return false;
        for(int i=0;i<better.length;i++)if(better[i]<worse[i])return false;
        return true;
    }
    static <T> List<T> ordinaryFront(List<T> values,Function<T,int[]> stats,Function<T,Object> partition,ToLongFunction<T> cost,ToIntFunction<T> id){
        var kept=new ArrayList<T>();
        for(T x:values){
            var xs=stats.apply(x);
            boolean dominated=false;
            if(xs!=null)for(T y:values){
                if(x==y||!Objects.equals(partition.apply(x),partition.apply(y)))continue;
                long xc=cost.applyAsLong(x),yc=cost.applyAsLong(y);
                var ys=stats.apply(y);
                if(yc<=xc&&covers(ys,xs)&&(yc<xc||!covers(xs,ys)||id.applyAsInt(y)<id.applyAsInt(x))){
                    dominated=true;break;
                }
            }
            if(!dominated)kept.add(x);
        }
        return List.copyOf(kept);
    }
    /** Within one weapon/depth, only compare prefixes with the exact same
     * effect-bearing IDs. Reviewed ordinary pieces contribute additive stats;
     * all other choices remain identity-sensitive. Lower/equal cost and
     * componentwise higher stats preserve the current four objectives. */
    static final class PrefixFront {
        private static final class Point {
            final int[] stats;final long cost;
            Point(int[] stats,long cost){this.stats=stats;this.cost=cost;}
        }
        private final List<Map<List<Integer>,List<Point>>> layers=new ArrayList<>();
        PrefixFront(int depth){for(int n=0;n<=depth;n++)layers.add(new HashMap<>());}
        boolean accept(int depth,List<Integer> effects,int[] stats,long cost){
            var front=layers.get(depth).computeIfAbsent(List.copyOf(effects),k->new ArrayList<>());
            for(var p:front)if(p.cost<=cost&&covers(p.stats,stats))return false;
            front.removeIf(p->cost<=p.cost&&covers(stats,p.stats));
            front.add(new Point(stats,cost));return true;
        }
    }
    static void accumulate(int[] total,int[] stats){for(int i=0;i<total.length;i++)total[i]+=stats[i];}
    static boolean freeNonnegative(int[] stats,long cost){return cost==0&&stats!=null&&covers(stats,new int[stats.length]);}

    static String family(String name){
        String n=name.toLowerCase(Locale.ROOT);
        return PLAIN.matcher(n).matches()?n.replaceFirst(" \\([gt]\\)$",""):null;
    }
    // Explicit model-equivalent owned variants. Keep regular/elite Void
    // distinct, and do not merge god capes, quiver states or charge recipes.
    private static int specialFamily(int id){
        switch(id){
            case 26463:return 8839;case 26465:return 8840;case 26467:return 8842;
            case 26469:return 13072;case 26471:return 13073;
            case 26473:return 11663;case 26475:return 11664;case 26477:return 11665;
            case 8839:case 8840:case 8842:case 13072:case 13073:
            case 11663:case 11664:case 11665:return id;
            case 21898:case 27363:case 27374:case 22109:return 22109;
            case 10499:case 13337:return 10499;
            default:return 0;
        }
    }
    static Object ownedStyleEffectKey(OtherStyleOptimizer.Item i){
        int group=specialFamily(i.gear.getId());
        if(group==0||!i.ownedOnly()||PrayerSupply.equippedBoost(i.gear.getId()))return null;
        return List.of(group,i.mode,i.gear.getSlot(),stats(i.gear.getOffensive()),
            stats(i.gear.getDefensive()),stats(i.gear.getBonuses()),OtherStyleOptimizer.recovery(i));
    }
    static Object ownedMeleeEffectKey(BudgetOptimizer.Choice c){
        var g=c.gear;var e=g.entry;int group=specialFamily(e.id);
        if(group==0||GearCatalog.voidPiece(e)==0||c.assembly||c.price!=0||
            e.mechanic!=GearCatalog.Mechanic.NORMAL||PrayerSupply.equippedBoost(e.id))return null;
        return List.of(group,e.name,e.slot,g.stab,g.slash,g.crush,g.str,g.defence,g.prayer);
    }
    private static List<Integer> stats(StatBlock s){
        return List.of(s.getStab(),s.getSlash(),s.getCrush(),s.getMagic(),s.getRanged(),s.getStrength(),s.getRangedStrength(),s.getMagicDamage(),s.getPrayer());
    }
    static Object styleKey(OtherStyleOptimizer.Item i){
        String family=family(i.gear.getName());
        if(family==null)return null;
        return List.of(family,i.mode,i.gear.getSlot(),stats(i.gear.getOffensive()),stats(i.gear.getDefensive()),stats(i.gear.getBonuses()));
    }
    static Object meleeKey(BudgetOptimizer.Choice c){
        var g=c.gear;String family=family(g.entry.name);
        if(family==null||c.assembly||g.entry.mechanic!=GearCatalog.Mechanic.NORMAL)return null;
        return List.of(family,g.entry.slot,g.stab,g.slash,g.crush,g.str,g.defence,g.prayer);
    }
    static <T> List<T> equivalent(List<T> values,Function<T,Object> key,ToLongFunction<T> cost,ToIntFunction<T> id){
        var by=new LinkedHashMap<Object,T>();var other=new ArrayList<T>();
        for(var value:values){
            Object k=key.apply(value);
            if(k==null){other.add(value);continue;}
            by.merge(k,value,(a,b)->cost.applyAsLong(a)<cost.applyAsLong(b)||
                cost.applyAsLong(a)==cost.applyAsLong(b)&&id.applyAsInt(a)<=id.applyAsInt(b)?a:b);
        }
        other.addAll(by.values());return List.copyOf(other);
    }
}
