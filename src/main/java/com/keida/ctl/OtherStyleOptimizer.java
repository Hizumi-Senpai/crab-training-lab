package com.keida.ctl;
import net.runelite.api.gameval.ItemID;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.bestdps.calc.*;
import com.bestdps.data.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleCandidates.eligibleCandidates;
import static com.keida.ctl.StyleScoring.*;

/** Curated additive gear preview. Supplies are modeled separately from acquisition. */
final class OtherStyleOptimizer {
    static final Map<Integer,Item> ITEMS=load("ranged-magic-preview.tsv");
    static final Map<Integer,Item> THROWN=load("thrown-weapons.tsv");
    static final Set<Integer> SUPPLIES=Set.of(2434,556,558,562,560,565,21880,566,554,557,555,12934,23733,23745,23959,23956,25859,4207,24511,24514,24517,31111,13239,13237,13235,23685,561,9075,20718,25578,30068,21820,28929,28931,28924,27616,31115,11908,12932,13256);
    static final Set<Integer> OWNED_QUEST_PROJECTILES=Set.of(78,598,942,2532,2533,2534,2535,2536,2537,2538,2539,2540,2541,21328,21330,11217,11222);
    static final class Item {
        final String mode;final GearItem gear;final int r,m,d,a,h;final Map<String,Integer> extra;final String policy;
        Item(String[] v){
            mode=v[0];r=Integer.parseInt(v[8]);m=Integer.parseInt(v[9]);d=Integer.parseInt(v[10]);a=Integer.parseInt(v[11]);h=Integer.parseInt(v[12]);
            int id=Integer.parseInt(v[1]);
            var ex=new HashMap<String,Integer>();if(v.length>17&&!v[17].equals("-"))for(String part:v[17].split(",")){String[] kv=part.split("=");ex.put(kv[0],Integer.parseInt(kv[1]));}
            extra=Map.copyOf(ex);policy=v.length>18?v[18]:"legacy";
            gear=new GearItem(id,v[2],v[7],GearSlot.fromJson(v[3]),v[4],Integer.parseInt(v[5]),v[6].equals("1"),true,false,0,
                new StatBlock(0,0,0,Integer.parseInt(v[15]),Integer.parseInt(v[13]),0,0,0,0),StatBlock.ZERO,
                new StatBlock(0,0,0,0,0,v.length>19?Integer.parseInt(v[19]):0,Integer.parseInt(v[14]),Integer.parseInt(v[16]),v.length>20?Integer.parseInt(v[20]):0),GearRequirements.NONE);
        }
        boolean matches(boolean range){return mode.equals("B")||mode.equals(range?"R":"M")||range&&mode.equals("A")||mode.equals("AM");}
        // Items are shared by concurrent workers. Both caches are safe under
        // races: the mask is one int derived from immutable names/IDs, and a
        // permit pairs an immutable Levels with its answer in final fields.
        private int runeMask=-1;
        private Permit permit;
        private static final class Permit {
            final GearCatalog.Levels levels;final boolean allowed;
            Permit(GearCatalog.Levels levels,boolean allowed){this.levels=levels;this.allowed=allowed;}
        }
        boolean eligible(GearCatalog.Levels l,boolean range){
            if(!matches(range))return false;
            var p=permit;
            if(p==null||p.levels!=l)permit=p=new Permit(l,EquipmentRequirements.permits(l,a,0,d,r,m,h,extra,false));
            return p.allowed;
        }
        // Level previews do not raise the player's damage-calculation stats.
        boolean previewEligible(GearCatalog.Levels l,boolean range,boolean allowLevels){
            if(!allowLevels)return eligible(l,range);
            return matches(range)&&EquipmentRequirements.permits(l,a,0,d,r,m,h,extra,true);
        }
        private static int actual(GearCatalog.Levels l,String key){return EquipmentRequirements.actual(l,key);}
        private static void missing(List<String> out,String name,int required,int actual){
            if(required>actual)out.add(required+" "+name+" (you: "+actual+")");
        }
        String missingRequirements(GearCatalog.Levels l){
            var out=new ArrayList<String>();
            missing(out,"Ranged",r,l.ranged);missing(out,"Magic",m,l.magic);missing(out,"Defence",d,l.defence);
            missing(out,"Attack",a,l.attack);missing(out,"Hitpoints",h,l.hp);
            extra.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->{
                if(actual(l,e.getKey())>=e.getValue())return;
                if(e.getKey().equals("leviathan"))out.add("Defeat the Leviathan");
                else if(e.getKey().equals("duke"))out.add("Defeat Duke Sucellus");
                else if(e.getKey().equals("ancient"))out.add("Complete Desert Treasure I");
                else if(e.getKey().equals("elves"))out.add("Complete Song of the Elves");
                else if(e.getKey().equals("roving"))out.add("Complete Roving Elves");
                else if(e.getKey().equals("secrets"))out.add("Complete Secrets of the North");
                else if(e.getKey().equals("monkey2"))out.add("Complete Monkey Madness II and required combat training");
                else if(e.getKey().equals("wanted"))out.add("Complete Wanted!");
                else if(e.getKey().equals("ward_access"))out.add("Ward access unconfirmed (Dragon Slayer I completion or worn ward)");
                else missing(out,e.getKey(),e.getValue(),actual(l,e.getKey()));
            });
            return String.join(", ",out);
        }
        String requirements(){
            var out=new ArrayList<String>();
            if(r>0)out.add(r+" Ranged");if(m>0)out.add(m+" Magic");if(d>0)out.add(d+" Defence");if(a>0)out.add(a+" Attack");if(h>0)out.add(h+" Hitpoints");
            extra.forEach((key,value)->out.add(key.equals("wanted")?"Complete Wanted!":key.equals("ward_access")?"Ward access (Dragon Slayer I completion or worn ward)":key.equals("leviathan")?"Defeat the Leviathan":key.equals("duke")?"Defeat Duke Sucellus":key.equals("ancient")?"Complete Desert Treasure I":key.equals("elves")?"Complete Song of the Elves":key.equals("roving")?"Complete Roving Elves":key.equals("secrets")?"Complete Secrets of the North":key.equals("monkey2")?"Complete Monkey Madness II and required combat training":value+" "+key));
            return out.isEmpty()?"No modeled level requirement":String.join(", ",out);
        }
        boolean ancientStaff(){return Set.of(30070,28988,4675,6914,21006,24422,24424,24425,27624,28260,28262,28264,28266,27788,27679,27785,27676).contains(gear.getId());}
        boolean rewardCape(){return gear.getSlot()==GearSlot.CAPE&&ownedOnly();}
        String capeUnlock(){
            int id=gear.getId();
            if(id>=13121&&id<=13124)return "Ardougne diary tier "+(id-13120);
            if(id==10498||id==10499)return "Animal Magnetism";
            if(id==22109)return "Dragon Slayer II and Vorkath head";
            if(Set.of(28947,28951,28955,28902).contains(id))return "Fortis Colosseum; charge/bless separately";
            if(Set.of(21791,21793,21795).contains(id))return "Mage Arena II";
            if(id==34633)return "Mage Arena II and Pete Kayer final challenge";
            if(id==ItemID.SOUL_CAPE_RED||id==ItemID.SOUL_CAPE_BLUE)return "Soul Wars reward · 70 Prayer";
            if(id==27374)return "Ava’s assembler and Masori crafting materials";
            if(Set.of(2412,2413,2414).contains(id))return "Mage Arena I";
            return requirements();
        }
        boolean salamander(){return gear.getCategory().equalsIgnoreCase("Salamander");}
        boolean chin(){return gear.getCategory().equalsIgnoreCase("Chinchompas");}
        boolean powered(){return salamander()||gear.getCategory().equals("Powered Staff")||gear.getCategory().equals("Powered Book");}
        boolean thrown(){return gear.getSlot()==GearSlot.WEAPON&&(gear.getCategory().equals("Thrown")||chin())&&!blowpipe()&&!ralos();}
        boolean atlatl(){return gear.getId()==29000||gear.getId()==29305;}
        boolean ralos(){return gear.getId()==28919||gear.getId()==28922;}
        boolean revenantBow(){return gear.getId()==22550||gear.getId()==27655;}
        boolean venator(){return Set.of(27610,27612,30434,30436).contains(gear.getId());}
        boolean corruptedBow(){return gear.getNormalizedName().startsWith("bow of faerdhinen (c)");}
        boolean selfAmmo(){return thrown()||ralos()||revenantBow()||corruptedBow()||Set.of(25865,25867,23983).contains(gear.getId());}
        boolean woodenPipe(){int id=gear.getId();return id==31575||id==31579||id==31583;}
        boolean blowpipe(){return gear.getId()==12926||gear.getId()==28688||woodenPipe();}
        boolean ownedOnly(){if(policy.equals("buy"))return false;if(policy.equals("owned")||policy.equals("worn"))return true;return powered()||blowpipe()||Set.of(10499,22109,12788,11771,11770,21791,21793,21795,1135,31097).contains(gear.getId());}
    }
    static GearCatalog.Levels futureLevels(GearCatalog.Levels real,boolean include){
        if(!include)return real;
        var extra=new HashMap<>(real.extra);extra.put("leviathan",1);extra.put("duke",1);extra.put("elves",1);extra.put("roving",1);
        return new GearCatalog.Levels(real.attack,real.strength,real.defence,real.ranged,real.magic,real.hp,extra);
    }
    static boolean manualCape(Plan p,Set<Integer> owned){
        var cape=p.kit.get(GearSlot.CAPE);return cape!=null&&cape.rewardCape()&&!owns(owned,cape.gear.getId());
    }
    // Ordinary prayer blessings occupy the physical ammo slot, not the damage engine's projectile slot.
    static final Map<Integer,String> BLESSINGS=Map.ofEntries(
        Map.entry(20235,"Ancient blessing"),Map.entry(20220,"Holy blessing"),Map.entry(20229,"Honourable blessing"),
        Map.entry(20226,"Peaceful blessing"),Map.entry(20223,"Unholy blessing"),Map.entry(20232,"War blessing"),
        Map.entry(22941,"Rada's blessing 1"),Map.entry(22943,"Rada's blessing 2"),Map.entry(22945,"Rada's blessing 3"),Map.entry(22947,"Rada's blessing 4"));
    static int blessingPrayer(int id){return id==22947?2:id==22941?0:BLESSINGS.containsKey(id)?1:0;}
    static int bestBlessing(Set<Integer> owned,int worn){
        return owned.stream().filter(BLESSINGS::containsKey).sorted(Comparator.comparingInt((Integer id)->blessingPrayer(id)).reversed().thenComparingInt(id->id==worn?0:1).thenComparingInt(Integer::intValue)).findFirst().orElse(0);
    }
    static boolean internalAmmo(Plan p){return p!=null&&p.kit.get(GearSlot.WEAPON).blowpipe();}
    static boolean freeAmmoSlot(Plan p,boolean range){return p!=null&&(!range&&!p.kit.get(GearSlot.WEAPON).salamander()||internalAmmo(p)||p.kit.get(GearSlot.WEAPON).selfAmmo());}
    static boolean capeImproves(Plan base,Plan candidate,boolean range){
        if(base==null||candidate==null)return false;
        if(Math.round(candidate.xp)>Math.round(base.xp))return true;
        if(Math.round(candidate.xp)<Math.round(base.xp))return false;
        if(Double.isFinite(base.upkeep)&&Double.isFinite(candidate.upkeep)&&Math.round(candidate.upkeep)<Math.round(base.upkeep))return true;
        // Even without cached ammo prices, verified recovery can improve running cost.
        return range&&!base.kit.get(GearSlot.WEAPON).chin()&&!base.kit.get(GearSlot.WEAPON).salamander()&&!base.kit.get(GearSlot.WEAPON).gear.getNormalizedName().startsWith("karil's ")&&(!base.kit.get(GearSlot.WEAPON).selfAmmo()||base.kit.get(GearSlot.WEAPON).thrown())&&recovery(candidate.kit.get(GearSlot.CAPE))<recovery(base.kit.get(GearSlot.CAPE))
            && !quiver(base.kit.get(GearSlot.CAPE))&&!quiver(candidate.kit.get(GearSlot.CAPE))
            && !skillCapeRecovery(base.kit.get(GearSlot.CAPE))&&!skillCapeRecovery(candidate.kit.get(GearSlot.CAPE));
    }
    static boolean supportsWeapon(Item i,Item w,boolean range){return !range||(!i.mode.equals("A")&&!i.mode.equals("AM"))||w.atlatl();}
    static boolean supportsWeapon(Item i,Item w){return supportsWeapon(i,w,true);}
    static Item wornProjectile(Item w,Item cape,int primary,int secondary,int choice){
        if(w==null||w.selfAmmo()||w.blowpipe())return null;
        Item a=ITEMS.get(primary),b=quiver(cape)?ITEMS.get(secondary):null;
        // Actual ammo-slot priority takes precedence over a hypothetical manual supply choice.
        if(b!=null&&(!b.gear.getNormalizedName().contains("arrow")&&!b.gear.getNormalizedName().contains("bolt")))b=null;
        Item fired=compatibleAmmo(a,w)?a:compatibleAmmo(b,w)?b:null;
        return fired!=null&&(choice==0||fired.gear.getId()==choice)?fired:null;
    }
    static boolean compatibleAmmo(Item ammo,Item weapon){return ammo!=null&&weapon!=null&&RangedAmmo.strengthApplies(ammo.gear,weapon.gear);}
    static boolean notableLocked(Item item){return Set.of(20997,28310,28313,24423,27275,33639,34681,26235,34725,31113,30634,25865,25867).contains(item.gear.getId());}
    static boolean improves(Plan base,List<Plan> alternatives){return base!=null&&alternatives.stream().anyMatch(p->Math.round(p.xp)>Math.round(base.xp));}
    static List<Plan> slotAlternatives(Plan base,GearSlot slot,boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime){return slotAlternatives(base,slot,range,lv,owned,prices,budget,potion,prayers,uptime,false);}
    static List<Plan> slotAlternatives(Plan base,GearSlot slot,boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,boolean allowLevels){
        if(base==null||slot==GearSlot.WEAPON||slot==GearSlot.AMMO&&base.kit.get(GearSlot.WEAPON).selfAmmo()||slot==GearSlot.SHIELD&&base.kit.get(GearSlot.WEAPON).gear.isTwoHanded())return List.of();
        var out=new ArrayList<Plan>();
        for(var item:StyleIndex.of(range).slot(slot)){
            if(OWNED_QUEST_PROJECTILES.contains(item.gear.getId())&&!owns(owned,item.gear.getId()))continue;
            if(!supportsWeapon(item,base.kit.get(GearSlot.WEAPON),range)||item.gear.getSlot()!=slot||item==base.kit.get(slot)||!item.previewEligible(lv,range,allowLevels))continue;
            var kit=new EnumMap<GearSlot,Item>(GearSlot.class);kit.putAll(base.kit);kit.put(slot,item);
            var costKit=new EnumMap<GearSlot,Item>(kit);
            if(slot!=GearSlot.CAPE&&manualCape(base,owned))costKit.remove(GearSlot.CAPE);
            long cost=kitCost(costKit,owned,scenarioPrices(prices,owned,base.spell,lv),lv);
            if(cost==Long.MAX_VALUE||cost>budget||budget==0&&!owns(owned,item.gear.getId())&&item.gear.getSlot()!=GearSlot.AMMO)continue;
            var result=score(kit,range,lv,potion,prayers,uptime,base.spell,cost,prices,allowLevels);
            if(result!=null)out.add(result);
        }
        out.sort(Comparator.comparingDouble((Plan q)->q.xp).reversed().thenComparingLong(q->q.cost));
        return List.copyOf(out);
    }
    static List<Plan> rewardCapeAlternatives(Plan base,boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime){return rewardCapeAlternatives(base,range,lv,owned,prices,budget,potion,prayers,uptime,false);}
    static List<Plan> rewardCapeAlternatives(Plan base,boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,boolean allowLevels){
        var out=new ArrayList<Plan>();
        if(base==null)return out;
        for(var item:StyleIndex.of(range).slot(GearSlot.CAPE)){
            if(!supportsWeapon(item,base.kit.get(GearSlot.WEAPON),range)||!item.rewardCape()||!item.previewEligible(lv,range,allowLevels)||owns(owned,item.gear.getId())||item==base.kit.get(GearSlot.CAPE))continue;
            var kit=new EnumMap<GearSlot,Item>(GearSlot.class);kit.putAll(base.kit);kit.remove(GearSlot.CAPE);
            long cost=kitCost(kit,owned,scenarioPrices(prices,owned,base.spell,lv),lv);
            if(cost==Long.MAX_VALUE||cost>budget)continue;
            kit.put(GearSlot.CAPE,item);
            var plan=score(kit,range,lv,potion,prayers,uptime,base.spell,cost,prices,allowLevels);
            if(plan!=null)out.add(plan);
        }
        out.sort(Comparator.comparingDouble((Plan p)->p.xp).reversed().thenComparing(p->p.kit.get(GearSlot.CAPE).gear.getName()));
        return out;
    }
    static void insert(Map<Integer,Item> rows,Item item){
        var gear=item.gear;
        if(gear.getId()<=0||!Set.of("R","M","A","AM","B").contains(item.mode)||
            !Set.of("owned","buy","legacy","worn").contains(item.policy)||gear.getSlot()==null||
            gear.getSlot()==GearSlot.WEAPON&&gear.getSpeed()<=0||rows.putIfAbsent(gear.getId(),item)!=null)
            throw new IllegalArgumentException("Invalid or duplicate style row "+gear.getId());
    }
    static Map<Integer,Item> load(String resource){
        Map<Integer,Item> out=new LinkedHashMap<>();
        try(var in=OtherStyleOptimizer.class.getResourceAsStream(resource);var rd=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
            for(String line;(line=rd.readLine())!=null;)if(!line.startsWith("#")&&!line.isBlank()){
                Item i=new Item(line.split("\t",-1));insert(out,i);
            }
        }catch(IOException ex){throw new IllegalStateException(ex);}
        return Collections.unmodifiableMap(out);
    }
    static int godCape(Item cape){
        if(cape==null)return 0;
        switch(cape.gear.getId()){
            case 2412:case 21791:case 21776:return 1;
            case 2413:case 21793:case 21784:return 2;
            case 2414:case 21795:case 21780:return 3;
            default:return 0;
        }
    }
    static boolean godStaff(Item staff){return staff!=null&&Set.of(2415,22296,2416,8841,24144,2417,11791,12902,12904,27788,27679,27785,27676).contains(staff.gear.getId());}
    static GearCatalog.Levels godScenario(GearCatalog.Levels lv,boolean sara,boolean guthix,boolean zam,boolean charge){
        if(lv==null)return null;
        var extra=new HashMap<>(lv.extra);
        extra.put("ctl_god_1",sara?1:0);extra.put("ctl_god_2",guthix?1:0);extra.put("ctl_god_3",zam?1:0);
        extra.put("ctl_god_charge",charge?1:0);
        return new GearCatalog.Levels(lv.attack,lv.strength,lv.defence,lv.ranged,lv.magic,lv.hp,extra);
    }
    static final class State {
        final Map<GearSlot,Item> kit;final int accuracy,damage,repair;final long cost;
        State(Map<GearSlot,Item> k,int a,int d,long c){this(k,a,d,c,0);}
        State(Map<GearSlot,Item> k,int a,int d,long c,int repair){
            kit=k;accuracy=a;damage=d;cost=c;this.repair=repair;
        }
        // Lower three bits count Moon pieces. Above them, one bit per
        // Barrows slot and one for unknown degradation. A subset cannot cost
        // more, even if an unknown supply makes both totals unavailable.
        boolean noMoreRepairsThan(State s){
            return (repair&7)<=(s.repair&7)&&(repair&~7&~s.repair)==0;
        }
        private static int repair(Item item){
            String n=item.gear.getNormalizedName();
            if(n.startsWith("blue moon ")||n.startsWith("eclipse moon "))return 1;
            if(n.startsWith("ahrim's ")||n.startsWith("karil's "))return 1<<(3+item.gear.getSlot().ordinal());
            if(n.contains("amulet of the damned"))return 1<<16;
            return 0;
        }
        State add(Item i,long price,boolean range){
            var k=new EnumMap<GearSlot,Item>(GearSlot.class);k.putAll(kit);k.put(i.gear.getSlot(),i);
            return new State(k,accuracy+(range?i.gear.getOffensive().getRanged():i.gear.getOffensive().getMagic()),damage+(range?(k.get(GearSlot.WEAPON).atlatl()?i.gear.getBonuses().getStrength():i.gear.getBonuses().getRangedStrength()):i.gear.getBonuses().getMagicDamage()),cost+price,repair+repair(i));
        }
    }
    static List<State> prune(List<State> states){
        return prune(states,false,Set.of(),false);
    }
    private static List<State> prune(List<State> states,boolean materialAware,Set<Integer> owned,boolean setsClosed){
        states.sort(Comparator.comparingLong((State s)->s.cost)
            .thenComparing(Comparator.comparingInt((State s)->s.accuracy).reversed())
            .thenComparing(Comparator.comparingInt((State s)->s.damage).reversed()));
        var kept=new ArrayList<State>();
        if(states.isEmpty())return kept;
        int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE;
        for(var s:states){low=Math.min(low,s.accuracy);high=Math.max(high,s.accuracy);}
        var groups=new HashMap<Long,Dominance>();
        int width=high-low+1;
        for(var s:states){
            checkCancelled();
            var group=groups.computeIfAbsent(frontierKey(s,materialAware,owned,setsClosed),k->new Dominance(width));
            if(group.keep(s,high-s.accuracy+1))kept.add(s);
        }
        return kept;
    }
    // Descending integer accuracy ranks are dense and small in this catalog.
    // A cheaper prefix wins regardless of upkeep. Equal cost needs no worse
    // repair/degradation terms because rounded max hits can tie.
    private static final class Dominance {
        final int[] cheaper;
        final List<State> tied=new ArrayList<>();
        long cost=-1;
        Dominance(int width){cheaper=new int[width+1];Arrays.fill(cheaper,Integer.MIN_VALUE);}
        boolean keep(State s,int pos){
            if(cost!=s.cost){
                for(var prior:tied){
                    int rank=pos+s.accuracy-prior.accuracy;
                    for(int i=rank;i<cheaper.length;i+=i&-i)cheaper[i]=Math.max(cheaper[i],prior.damage);
                }
                tied.clear();cost=s.cost;
            }
            for(int i=pos;i>0;i-=i&-i)if(cheaper[i]>=s.damage)return false;
            for(var prior:tied)if(prior.accuracy>=s.accuracy&&prior.damage>=s.damage&&prior.noMoreRepairsThan(s))return false;
            tied.add(s);return true;
        }
    }
    private static long frontierKey(State s,boolean materialAware,Set<Integer> owned,boolean setsClosed){
        long key=Integer.toUnsignedLong(effectKey(s,setsClosed));
        if(godStaff(s.kit.get(GearSlot.WEAPON)))key|=(long)godCape(s.kit.get(GearSlot.CAPE))<<36;
        if(!materialAware)return key;
        var feet=s.kit.get(GearSlot.FEET);
        // Crystal set mask and Confliction flag already distinguish their material demands.
        int mask=feet==null?0:Math.max(0,treadsMask(feet.gear.getId()));
        key|=(long)mask<<32;
        int shift=40;
        for(var slot:List.of(GearSlot.HEAD,GearSlot.BODY,GearSlot.LEGS)){
            var piece=s.kit.get(slot);
            if(piece!=null&&crystalComponent(piece.gear.getId())&&!owns(owned,piece.gear.getId()))
                key|=(long)(owned.contains(inactiveCrystal(piece.gear.getId()))?1:2)<<shift;
            shift+=2;
        }
        return key;
    }
    private static int effectKey(State s,boolean setsClosed){
        var cape=s.kit.get(GearSlot.CAPE);
        int key=cape==null?0:cape.gear.getId()==28955||cape.gear.getId()==28902?7:cape.gear.getId()==28951?5:cape.gear.getId()==28947?6:recovery(cape)==.20?4:recovery(cape)==.28?3:recovery(cape)==.40?2:1;
        int virtus=0;for(var i:s.kit.values())if(i.gear.getNormalizedName().startsWith("virtus "))virtus++;
        int set=0;
        for(var i:s.kit.values())switch(i.gear.getId()){
            case 26473:case 26475:case 11663:case 11664:set|=1;break;
            case 26463:case 8839:set|=2;break;case 26469:case 13072:set|=2|16;break;
            case 26465:case 8840:set|=4;break;case 26471:case 13073:set|=4|32;break;
            case 26467:case 8842:set|=8;break;
            case 23971:set|=64;break;case 23975:set|=128;break;case 23979:set|=256;break;
            default:break;
        }
        for(var i:s.kit.values()){
            String n=i.gear.getNormalizedName();
            if(n.startsWith("crystal helm"))set|=64;
            if(n.startsWith("crystal body"))set|=128;
            if(n.startsWith("crystal legs"))set|=256;
        }
        var weapon=s.kit.get(GearSlot.WEAPON);
        String family=weapon==null?"":weapon.gear.getNormalizedName().startsWith("ahrim's ")?"ahrim's":weapon.gear.getNormalizedName().startsWith("karil's ")?"karil's":"";
        if(!family.isEmpty())for(var e:s.kit.entrySet())if(e.getValue().gear.getNormalizedName().startsWith(family+" ")){
            if(e.getKey()==GearSlot.HEAD)set|=512;if(e.getKey()==GearSlot.BODY)set|=1024;if(e.getKey()==GearSlot.LEGS)set|=2048;
        }
        if(!family.isEmpty()&&damned(s.kit))set|=4096;
        // After HEAD, NECK, BODY, LEGS and HANDS no later slot can complete
        // a missing Void or Barrows piece. Repairs remain separate in State.
        if(setsClosed){
            if((set&15)!=15)set&=~63;
            else if((set&48)!=48)set&=~48;
            if((set&7680)!=7680)set&=~7680;
        }
        // Keep spell-dependent flat damage equipment even if ordinary stats are dominated.
        var neck=s.kit.get(GearSlot.NECK);
        int elemental=neck==null?0:List.of(34407,34413,34419,34425,34428).indexOf(neck.gear.getId())+1;
        var hands=s.kit.get(GearSlot.HANDS);
        int chaos=hands!=null&&hands.gear.getId()==777?1:0;
        return 256*set+key+8*virtus+(s.kit.values().stream().anyMatch(i->i.gear.getId()==31106)?64:0)+(s.kit.values().stream().anyMatch(i->i.gear.getId()==22975)?128:0)
            +(elemental<<22)+(chaos<<25)+(tomeKey(s.kit.get(GearSlot.SHIELD))<<26)
            +(hopper(s.kit)?1<<28:0)+(skillCapeRecovery(cape)?1<<29:0);
    }
    static boolean hopper(Map<GearSlot,Item> kit){
        var shield=kit.get(GearSlot.SHIELD);return shield!=null&&shield.gear.getId()==32879;
    }
    static boolean hopperApplies(Map<GearSlot,Item> kit){
        var w=kit.get(GearSlot.WEAPON);
        return hopper(kit)&&w!=null&&!w.gear.isTwoHanded()&&w.gear.getCategory().equalsIgnoreCase("Crossbow");
    }
    static double recovery(Item cape){
        if(cape==null)return 1;
        int id=cape.gear.getId();
        if(Set.of(22109,21898,27374,27363).contains(id))return .20;
        if(Set.of(10499,13337,9756,9757,13342).contains(id))return .28;
        if(id==10498)return .40;
        return 1;
    }
    static boolean quiver(Item cape){return cape!=null&&Set.of(28947,28951,28955,28902).contains(cape.gear.getId());}
    static boolean skillCapeRecovery(Item cape){return cape!=null&&Set.of(9756,9757,13342).contains(cape.gear.getId());}
    static GearCatalog.Levels skillCapeRecoveryScenario(GearCatalog.Levels lv,boolean upgraded){
        if(lv==null)return null;
        var extra=new HashMap<>(lv.extra);extra.put("ctl_skillcape_vorkath",upgraded?1:0);
        return new GearCatalog.Levels(lv.attack,lv.strength,lv.defence,lv.ranged,lv.magic,lv.hp,extra);
    }
    static double recovery(Item cape,GearCatalog.Levels lv){
        if(skillCapeRecovery(cape)&&lv.extra.getOrDefault("ctl_skillcape_vorkath",0)>0)return .20;
        if(!quiver(cape))return recovery(cape);
        int rate=lv.extra.getOrDefault("ctl_quiver_recovery",0);
        return rate==80?.20:rate==72?.28:1;
    }
    static long crystalArmourPieces(Map<GearSlot,Item> kit){
        return kit.values().stream().filter(i->{String n=i.gear.getNormalizedName();return n.startsWith("crystal helm")||n.startsWith("crystal body")||n.startsWith("crystal legs");}).count();
    }
    static GearCatalog.Levels upkeepScenario(GearCatalog.Levels lv,int recovery,int hits){
        if(lv==null)return null;
        var extra=new HashMap<>(lv.extra);extra.put("ctl_quiver_recovery",recovery);extra.put("ctl_crystal_hits",hits);
        return new GearCatalog.Levels(lv.attack,lv.strength,lv.defence,lv.ranged,lv.magic,lv.hp,extra);
    }
    static double crystalArmourUpkeep(Map<GearSlot,Item> kit,GearCatalog.Levels lv,Map<Integer,Long> prices,double uptime){
        long pieces=crystalArmourPieces(kit);
        int hits=lv.extra.getOrDefault("ctl_crystal_hits",-1);
        if(pieces==0||hits==0||uptime==0)return 0;
        if(hits<0)return Double.NaN;
        return pieces*hits*uptime*price(prices,23959)/15000;
    }
    static boolean defenceTraining(GearCatalog.Levels lv){return lv.extra.getOrDefault("ctl_defence_training",0)>0;}
    static GearCatalog.Levels defenceTraining(GearCatalog.Levels lv,boolean enabled){
        if(lv==null)return null;
        var extra=new HashMap<>(lv.extra);
        if(enabled)extra.put("ctl_defence_training",1);else extra.remove("ctl_defence_training");
        return new GearCatalog.Levels(lv.attack,lv.strength,lv.defence,lv.ranged,lv.magic,lv.hp,extra);
    }
    static PrayerBonuses prayers(boolean range,int prayer,int defence,boolean rigour,boolean augury,boolean deadeye,boolean vigour,boolean on){
        if(!on)return PrayerBonuses.NONE;
        double r=rigour&&prayer>=74&&defence>=70?1.20:deadeye&&prayer>=62?1.18:prayer>=44&&!deadeye?1.15:prayer>=26?1.10:prayer>=8?1.05:1;
        double m=augury&&prayer>=77&&defence>=70?1.25:vigour&&prayer>=63?1.18:prayer>=45&&!vigour?1.15:prayer>=27?1.10:prayer>=9?1.05:1;
        return range?new PrayerBonuses(1,1,r,r==1.20?1.23:r,1,0):new PrayerBonuses(1,1,1,1,m,m==1.25?4:m==1.18?3:m==1.15?2:m==1.10?1:0);
    }
    static boolean barrowsSet(Map<GearSlot,Item> kit,String family){
        for(var slot:List.of(GearSlot.WEAPON,GearSlot.HEAD,GearSlot.BODY,GearSlot.LEGS)){
            var i=kit.get(slot);if(i==null||!i.gear.getNormalizedName().startsWith(family+" "))return false;
        }
        return true;
    }
    static boolean damned(Map<GearSlot,Item> kit){var n=kit.get(GearSlot.NECK);return n!=null&&Set.of(12851,12853).contains(n.gear.getId());}
    static double barrowsRepair(Map<GearSlot,Item> kit,double uptime){
        double sum=0;for(var i:kit.values())if(i.gear.getNormalizedName().startsWith("ahrim's ")||i.gear.getNormalizedName().startsWith("karil's ")){
            switch(i.gear.getSlot()){case WEAPON:sum+=100000;break;case HEAD:sum+=60000;break;case BODY:sum+=90000;break;case LEGS:sum+=80000;break;default:break;}
        }
        return sum/15*uptime;
    }
    static GearCatalog.Levels atlatlBoost(GearCatalog.Levels lv,boolean on){
        if(!on)return lv;var extra=new HashMap<>(lv.extra);extra.put("ctl_atlatl_boost",1);
        return new GearCatalog.Levels(lv.attack,lv.strength,lv.defence,lv.ranged,lv.magic,lv.hp,extra);
    }
    // Compare known alternative charge methods; missing quotes never imply free charges.
    static double ayakCharge(Map<Integer,Long> prices){
        var cost=new TrainingResources.Cost(prices);TrainingResources.ayak(cost,1,prices);return cost.total;
    }
    // Cached bits: air, water, earth, fire. No other rune is ever supplied.
    static boolean suppliesRune(Item staff,int rune){
        int bit=rune==556?1:rune==555?2:rune==557?4:rune==554?8:0;
        if(bit==0)return false;
        int mask=staff.runeMask;
        if(mask<0){
            mask=(resolveRuneSupply(staff,556)?1:0)|(resolveRuneSupply(staff,555)?2:0)|(resolveRuneSupply(staff,557)?4:0)|(resolveRuneSupply(staff,554)?8:0);
            staff.runeMask=mask;
        }
        return (mask&bit)!=0;
    }
    private static boolean resolveRuneSupply(Item staff,int rune){
        String n=staff.gear.getNormalizedName();
        if(staff.gear.getId()==30634)return rune==554||rune==555;
        if(staff.gear.getId()==21006)return rune==555;
        for(String family:List.of("air","water","earth","fire","mist","dust","mud","smoke","steam","lava")){
            if(!(n.equals("staff of "+family)||n.startsWith(family+" battlestaff")||n.startsWith("mystic "+family+" staff")))continue;
            switch(family){
                case "air":return rune==556;case "water":return rune==555;case "earth":return rune==557;case "fire":return rune==554;
                case "mist":return rune==556||rune==555;case "dust":return rune==556||rune==557;case "mud":return rune==555||rune==557;
                case "smoke":return rune==556||rune==554;case "steam":return rune==555||rune==554;case "lava":return rune==557||rune==554;
                default:return false;
            }
        }
        return false;
    }
    static double chargeCost(Item staff,Item shield,Map<Integer,Long> prices){
        var cost=new TrainingResources.Cost(prices);TrainingResources.charge(cost,staff,shield,1);return cost.total;
    }
    static int tomeRune(int id){return id==20714?554:id==25574?555:id==30064?557:0;}
    static int tomeRune(Item i){return i==null?0:tomeRune(i.gear.getId());}
    static int tomeKey(Item i){int r=tomeRune(i);return r==554?1:r==555?2:r==557?3:0;}
    static int tomePage(int id){return id==20714?20718:id==25574?25578:id==30064?30068:0;}
    static double spellCost(Spell spell,Item staff,Map<Integer,Long> prices){return spellCost(spell,staff,null,prices);}
    static double spellCost(Spell spell,Item staff,Item shield,Map<Integer,Long> prices){
        var cost=new TrainingResources.Cost(prices);TrainingResources.spell(cost,spell,staff,shield,1);return cost.total;
    }
    static double price(Map<Integer,Long> prices,int id){long p=prices.getOrDefault(id,0L);return p>0?p:Double.NaN;}
    static List<Plan> search(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime){
        return search(range,lv,owned,prices,budget,potion,prayers,uptime,0,null);
    }
    static List<Plan> search(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell){return search(range,lv,owned,prices,budget,potion,prayers,uptime,selectedAmmo,selectedSpell,false);}
    static List<Plan> search(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell,boolean allowLevels){
        return search(range,lv,owned,prices,budget,potion,prayers,uptime,selectedAmmo,selectedSpell,allowLevels,null);
    }
    static List<Plan> search(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell,boolean allowLevels,SearchStats stats){
        return search(range,lv,owned,prices,budget,potion,prayers,uptime,selectedAmmo,selectedSpell,allowLevels,stats,true);
    }
    static List<Plan> search(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell,boolean allowLevels,SearchStats stats,boolean share){
        return frontier(range,lv,owned,prices,budget,potion,prayers,uptime,selectedAmmo,selectedSpell,allowLevels,stats,share).at(budget);
    }
    static StyleFrontier frontier(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell,boolean allowLevels,SearchStats stats,boolean share){
        return frontier(range,lv,owned,prices,budget,potion,prayers,uptime,selectedAmmo,selectedSpell,allowLevels,stats,share,null);
    }
    static StyleFrontier frontier(boolean range,GearCatalog.Levels lv,Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean potion,PrayerBonuses prayers,double uptime,int selectedAmmo,Spell selectedSpell,boolean allowLevels,SearchStats stats,boolean share,XpSearchGuard guard){
        long start=stats==null?0:System.nanoTime();
        prices=scenarioPrices(prices,owned,selectedSpell,lv);
        var candidates=eligibleCandidates(range,lv,owned,prices,budget,allowLevels);
        var by=candidates.by;
        var unitCosts=candidates.costs;
        var index=StyleIndex.of(range);
        boolean ledger=CraftingLedger.active(lv);
        if(stats!=null)stats.candidatesNs=System.nanoTime()-start;
        var out=new ArrayList<List<Plan>>();
        var fronts=new HashMap<AccessoryContext,List<State>>();
        for(var w:by.getOrDefault(GearSlot.WEAPON,List.of())){
            if(defenceTraining(lv)&&w.salamander())continue;
            long wc=unitCosts.getOrDefault(w,Long.MAX_VALUE);
            if(wc>budget)continue;
            var ammoOptions=new ArrayList<Item>();
            for(var ammo:index.projectiles(w)){
                if(unitCosts.containsKey(ammo)&&(!range||selectedAmmo==0||ammo.gear.getId()==selectedAmmo))ammoOptions.add(ammo);
            }
            var spells=range?List.<Spell>of():StyleIndex.casts(w,lv,selectedSpell);
            if(range?(w.selfAmmo()?selectedAmmo!=0:ammoOptions.isEmpty()):
                w.powered()?(selectedSpell!=null||w.salamander()&&ammoOptions.isEmpty()):spells.isEmpty())continue;
            checkCancelled();
            var context=new AccessoryContext(w,range,ledger,owned);
            boolean reserved=!share||context.recipeWeapon!=0;
            var states=fronts.get(context);
            if(states==null){
                states=accessories(w,wc,reserved,range,lv,owned,prices,budget,ledger,by,unitCosts,stats,guard);
                checkCancelled();
                if(guard!=null&&share)guard.retain(states.size());
                if(share)fronts.put(context,states);
            }else if(stats!=null)stats.hits++;
            if(stats!=null)start=System.nanoTime();
            var missile=range&&share?ProjectileCeiling.create(w,lv,potion,prayers,uptime):null;
            var scratch=new SpellCeiling.Roll();
            var limits=new SpellCeiling[spells.size()];
            if(share)for(int j=0;j<limits.length;j++)
                limits[j]=SpellCeiling.create(w,spells.get(j),lv,potion,prayers,uptime);
            var changes=new ArrayList<Plan>();
            Plan best=null;
            for(var accessory:states){
                checkCancelled();
                // Sorted by cost. More expensive states cannot remove a prefix witness.
                if(!reserved&&accessory.cost>budget-wc)break;
                var st=accessory.add(w,reserved?0:wc,range);
                boolean projectile=(range&&!w.selfAmmo())||w.salamander();
                int count=projectile?ammoOptions.size():spells.isEmpty()?1:spells.size();
                if(guard!=null)guard.attacks(count);
                for(int j=0;j<count;j++){
                    if((j&31)==0)checkCancelled();
                    if(best!=null&&((missile!=null&&missile.upper(st,ammoOptions.get(j))<best.xp-1e-8)||
                        (limits.length>0&&limits[j]!=null&&limits[j].upper(st)<best.xp-1e-8))){
                        if(stats!=null)stats.bounded++;
                        continue;
                    }
                    if(best!=null&&limits.length>0&&limits[j]!=null&&limits[j].evaluate(st,scratch)<best.xp-1e-8){
                        if(stats!=null)stats.compact++;
                        continue;
                    }
                    var spell=spells.isEmpty()?null:spells.get(j);
                    if(spell!=null&&!spell.allowed(w,lv,st.kit))continue;
                    var kit=projectile?st.add(ammoOptions.get(j),0,range).kit:st.kit;
                    if(guard!=null)guard.score();
                    var p=score(kit,range,lv,potion,prayers,uptime,spell,st.cost,prices,allowLevels);
                    if(stats!=null){stats.attempts++;if(p!=null)stats.accepted++;}
                    if(better(p,best)){
                        best=p;
                        StyleFrontier.append(changes,p);
                    }
                }
            }
            if(stats!=null)stats.scoreNs+=System.nanoTime()-start;
            if(best!=null)out.add(changes);
        }
        checkCancelled();
        return new StyleFrontier(budget,out);
    }
    static void checkCancelled(){
        if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
    }
    private static List<State> accessories(Item w,long wc,boolean reserved,boolean range,GearCatalog.Levels lv,
            Set<Integer> owned,Map<Integer,Long> prices,long budget,boolean ledger,
            Map<GearSlot,List<Item>> by,Map<Item,Long> unitCosts,SearchStats stats,XpSearchGuard guard){
        if(stats!=null)stats.builds++;
        long start=0;
        // The representative selects effect partitions only. Constant weapon
        // bonuses do not affect dominance. Reserve recipe weapons in full.
        List<State> states=List.of(new State(Map.of(GearSlot.WEAPON,w),0,0,reserved?wc:0));
        for(var slot:GearSlot.values()){
            if(slot==GearSlot.WEAPON||slot==GearSlot.AMMO||slot==GearSlot.SHIELD&&w.gear.isTwoHanded())continue;
            if(stats!=null)start=System.nanoTime();
            if(guard!=null)guard.batch(states.size());
            var next=new ArrayList<>(states);
            var options=by.getOrDefault(slot,List.of());
            if(options.isEmpty())continue;
            var local=new ArrayList<State>();
            var seed=new State(Map.of(GearSlot.WEAPON,w),0,0,0);
            for(var i:options)if(supportsWeapon(i,w,range))
                local.add(seed.add(i,unitCosts.get(i),range));
            var choices=prune(local,ledger,owned,false);
            for(var st:states)for(var choice:choices){
                checkCancelled();
                if(guard!=null)guard.expansion();
                var i=choice.kit.get(slot);
                long c=unitCosts.getOrDefault(i,Long.MAX_VALUE);
                if(ledger&&CraftingLedger.recipe(i.gear.getId())&&!owns(owned,i.gear.getId())){
                    var candidate=st.add(i,0,range);
                    var priced=new EnumMap<GearSlot,Item>(candidate.kit);
                    if(!reserved)priced.remove(GearSlot.WEAPON);
                    long total=kitCost(priced,owned,prices,lv);
                    if(total!=Long.MAX_VALUE&&total<=budget)next.add(new State(candidate.kit,candidate.accuracy,candidate.damage,total,candidate.repair));
                }else if(c!=Long.MAX_VALUE&&c<=budget-st.cost)next.add(st.add(i,c,range));
                if(guard!=null)guard.batch(next.size());
            }
            if(stats!=null){
                stats.expandNs+=System.nanoTime()-start;
                stats.expanded+=next.size();stats.peak=Math.max(stats.peak,next.size());start=System.nanoTime();
            }
            // Boots are the last accessory with a shared recipe. Only a ring
            // and non-capital supplies remain. Totals already include the
            // complete ledger, so its internal allocation no longer matters.
            boolean settled=slot==GearSlot.FEET||slot==GearSlot.RING;
            states=prune(next,ledger&&!settled,owned,slot==GearSlot.HANDS||settled);
            if(stats!=null){stats.pruneNs+=System.nanoTime()-start;stats.retained+=states.size();}
            if(Thread.currentThread().isInterrupted())return List.of();
        }
        return List.copyOf(states);
    }

    static GearCatalog.Levels chinDistance(GearCatalog.Levels lv,int distance){
        if(lv==null)return null;
        var ex=new HashMap<>(lv.extra);ex.put("ctl_chin_distance",Math.max(1,Math.min(7,distance)));
        return new GearCatalog.Levels(lv.attack,lv.strength,lv.defence,lv.ranged,lv.magic,lv.hp,ex);
    }
    static boolean better(Plan p,Plan old){
        if(p==null)return false;
        if(old==null||p.xp>old.xp+1e-8)return true;
        if(Math.abs(p.xp-old.xp)>=1e-8)return false;
        if(p.cost!=old.cost)return p.cost<old.cost;
        if(Double.isFinite(p.upkeep)&&(!Double.isFinite(old.upkeep)||p.upkeep<old.upkeep))return true;
        if(Double.isFinite(old.upkeep)&&(!Double.isFinite(p.upkeep)||old.upkeep<p.upkeep))return false;
        return p.kit.containsKey(GearSlot.CAPE)&&!old.kit.containsKey(GearSlot.CAPE);
    }
}
