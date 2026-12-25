package com.keida.ctl;

/** Partial running costs in GP per elapsed hour. A missing required price is NaN, never free. */
final class TrainingUpkeep {
    static final class Prices {
        final long superCombat,divine,prayer,blood,vial,whip,ascension,nature,death,ether;
        final java.util.Map<Integer,Long> tar;
        private final java.util.Map<Integer,Long> weaponPrices;
        Prices(long s,long d,long p,long b,long v,long w){this(s,d,p,b,v,w,0,0,0);}
        Prices(long s,long d,long p,long b,long v,long w,long a,long n,long de){this(s,d,p,b,v,w,a,n,de,0,java.util.Map.of());}
        Prices(long s,long d,long p,long b,long v,long w,long a,long n,long de,long ether,java.util.Map<Integer,Long> tar){superCombat=s;divine=d;prayer=p;blood=b;vial=v;whip=w;ascension=a;nature=n;death=de;this.ether=ether;this.tar=java.util.Map.copyOf(tar);
            var rates=new java.util.HashMap<Integer,Long>(tar);
            rates.put(565,b);rates.put(22446,v);rates.put(4151,w);rates.put(34669,a);rates.put(561,n);rates.put(560,de);rates.put(21820,ether);
            weaponPrices=java.util.Map.copyOf(rates);}
        java.util.Map<Integer,Long> weaponPrices(){return weaponPrices;}
        boolean same(Prices o){
            return o!=null&&superCombat==o.superCombat&&divine==o.divine&&prayer==o.prayer&&blood==o.blood&&
                vial==o.vial&&whip==o.whip&&ascension==o.ascension&&nature==o.nature&&death==o.death&&ether==o.ether&&tar.equals(o.tar);
        }
    }
    static double doses(long fourDose,double dosesPerHour){
        if(dosesPerHour==0)return 0;
        return fourDose>0?fourDose*dosesPerHour/4:Double.NaN;
    }
    static double attacks(double ticks,double uptime){return ticks>0?6000/ticks*uptime:Double.NaN;}
    static double consumable(long price,double ticks,double uptime){
        return uptime==0?0:price>0?attacks(ticks,uptime)*price:Double.NaN;
    }
    static double meleeFuel(Prices p,GearCatalog.Entry e,double ticks,double uptime){
        var cost=new TrainingResources.Cost(p.weaponPrices());TrainingResources.fuel(cost,e,attacks(ticks,uptime));return cost.total;
    }
    static double scythe(Prices p,double ticks,double uptime){
        var cost=new TrainingResources.Cost(p.weaponPrices());TrainingResources.scythe(cost,attacks(ticks,uptime));return cost.total;
    }
    // 11 November 2026: one shard now supplies 30 charges, not ten.
    static double obligator(Prices p,double ticks,double uptime){
        var cost=new TrainingResources.Cost(p.weaponPrices());TrainingResources.obligator(cost,attacks(ticks,uptime));return cost.total;
    }
    static long obligatorStarter(long shard,long nature,long death){
        if(shard<=0||nature<=0||death<=0)return 0;
        return shard+60*nature+60*death;
    }
    static double tentacle(Prices p,double ticks,double uptime){
        var cost=new TrainingResources.Cost(p.weaponPrices());TrainingResources.tentacle(cost,attacks(ticks,uptime));return cost.total;
    }
    static double barrows(java.util.List<CrabOptimizer.Gear> gear,double uptime){
        int cost=0;for(var g:gear)if(GearCatalog.barrows(g.entry))switch(g.entry.slot){
            case HEAD:cost+=60000;break;case BODY:cost+=90000;break;case LEGS:cost+=80000;break;case WEAPON:cost+=100000;break;default:break;
        }
        return cost/15.0*uptime;
    }
    static final class MeleeCost {
        final double weapon,moon,barrows;
        MeleeCost(double w,double m,double b){weapon=w;moon=m;barrows=b;}
        double total(){return weapon+moon+barrows;}
    }
    static MeleeCost melee(CrabOptimizer.Result kit,Prices p,double uptime){
        var w=kit.gear.get(0).entry;
        double weapon=TrainingResources.meleeWeaponCost(kit,uptime,p);
        int moon=(int)kit.gear.stream().filter(g->g.entry.moon&&g.entry.slot!=GearCatalog.Slot.WEAPON).count();
        return new MeleeCost(weapon,moonArmour(moon,uptime),barrows(kit.gear,uptime));
    }
    static double moonArmour(int pieces,double uptime){return pieces*1500000.0/45*uptime;}
}
