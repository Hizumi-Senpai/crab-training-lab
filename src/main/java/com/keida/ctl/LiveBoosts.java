package com.keida.ctl;

import java.util.*;
import net.runelite.api.Prayer;

/** Observed player levels and standard melee prayer multipliers, not a potion identity detector. */
final class LiveBoosts {
    final int attack,strength,defence;
    final double accuracy,multiplier;
    final String prayer;
    LiveBoosts(int a,int s,int d,double accuracy,double multiplier,String prayer){
        attack=a;strength=s;defence=d;this.accuracy=accuracy;this.multiplier=multiplier;this.prayer=prayer;
    }
    static LiveBoosts read(int a,int s,int d,Set<Prayer> prayers){
        double acc=1,str=1;
        if(prayers.contains(Prayer.ZEAL)){acc=1.25;str=1.28;}
        else if(prayers.contains(Prayer.PIETY)){acc=1.20;str=1.23;}
        else if(prayers.contains(Prayer.CHIVALRY)){acc=1.15;str=1.18;}
        else{
            if(prayers.contains(Prayer.INCREDIBLE_REFLEXES))acc=1.15;
            else if(prayers.contains(Prayer.IMPROVED_REFLEXES))acc=1.10;
            else if(prayers.contains(Prayer.CLARITY_OF_THOUGHT))acc=1.05;
            if(prayers.contains(Prayer.ULTIMATE_STRENGTH))str=1.15;
            else if(prayers.contains(Prayer.SUPERHUMAN_STRENGTH))str=1.10;
            else if(prayers.contains(Prayer.BURST_OF_STRENGTH))str=1.05;
        }
        return new LiveBoosts(a,s,d,acc,str,prayers.isEmpty()?"None":String.join(", ",prayers.stream().map(p->p.name().replace('_',' ')).collect(java.util.stream.Collectors.toList())));
    }
    @Override public boolean equals(Object other){
        if(!(other instanceof LiveBoosts))return false;
        LiveBoosts b=(LiveBoosts)other;return attack==b.attack&&strength==b.strength&&defence==b.defence&&accuracy==b.accuracy&&multiplier==b.multiplier&&prayer.equals(b.prayer);
    }
    @Override public int hashCode(){return Objects.hash(attack,strength,defence,accuracy,multiplier,prayer);}
}
