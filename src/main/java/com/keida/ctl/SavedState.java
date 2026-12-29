package com.keida.ctl;

import com.keida.ctl.TrainingMath.Skill;
import com.keida.ctl.CrabOptimizer.Boost;
import java.util.*;
import net.runelite.client.config.ConfigManager;

/** Uses RuneLite's configuration storage, including its existing sync policy. */
final class SavedState {
    static final String GROUP="combattraininglab", BANK="bankV1", PREFS="preferencesV1", PINS="pinsV1";
    static final int MAX_IDS=4096, MAX_TEXT=40000;
    static final class Bank {
        final long timestamp;
        final Set<Integer> ids;
        Bank(long timestamp,Set<Integer> ids){this.timestamp=timestamp;this.ids=Set.copyOf(ids);}
        String encode(){
            return "1|"+timestamp+"|"+ids.stream().sorted().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        }
    }
    static Bank readBank(String text){
        if(text==null||text.length()>MAX_TEXT)return null;
        try{
            String[] p=text.split("\\|",-1);
            if(p.length!=3||!p[0].equals("1"))return null;
            long ts=Long.parseLong(p[1]);if(ts<=0||ts>System.currentTimeMillis()+60_000)return null;
            Set<Integer> ids=new HashSet<>();
            if(!p[2].isEmpty()){
                String[] raw=p[2].split(",",-1);if(raw.length>MAX_IDS)return null;
                for(String x:raw){int id=Integer.parseInt(x);if(id<=0)return null;ids.add(id);}
            }
            return new Bank(ts,ids);
        }catch(IllegalArgumentException ex){return null;}
    }
    static boolean matchesProfile(List<net.runelite.client.config.RuneScapeProfile> profiles,String key,long hash,net.runelite.client.config.RuneScapeProfileType type){
        return key!=null&&profiles.stream().anyMatch(p->key.equals(p.getKey())&&p.getAccountHash()==hash&&p.getType()==type);
    }
    static Bank loadBank(ConfigManager config,String profile){
        return profile==null?null:readBank(config.getConfiguration(GROUP,profile,BANK));
    }
    static void saveBank(ConfigManager config,String profile,Bank bank){
        if(profile!=null&&bank.ids.size()<=MAX_IDS)config.setConfiguration(GROUP,profile,BANK,bank.encode());
    }
    static final class Preferences {
        final Skill skill;
        final int target,uptime,manualXp;
        final boolean live,shared,fullKit,advanced,details,questGear;
        final Boost boost;
        final long budget;
        final String view;
        /** Which "What to bring" time: 0 for one hour, then 2, 4 and half an hour. */
        final int bring;
        Preferences(Skill skill,int target,int uptime,int manualXp,boolean live,boolean shared,
                Boost boost,long budget,String view,boolean fullKit,boolean advanced,boolean details,int bring){
            this(skill,target,uptime,manualXp,live,shared,boost,budget,view,fullKit,advanced,details,bring,false);
        }
        Preferences(Skill skill,int target,int uptime,int manualXp,boolean live,boolean shared,Boost boost,long budget,String view,boolean fullKit,boolean advanced,boolean details,int bring,boolean questGear){
            this.skill=skill;this.target=target;this.uptime=uptime;this.manualXp=manualXp;this.live=live;this.shared=shared;
            this.boost=boost;this.budget=budget;this.view=view;this.fullKit=fullKit;this.advanced=advanced;this.details=details;this.bring=bring;this.questGear=questGear;
        }
        static Preferences defaults(){return new Preferences(Skill.STRENGTH,99,90,0,true,false,Boost.NONE,20_000_000,"OWNED",true,false,false,0);}
        String encode(){return String.join("|","1",skill.name(),""+target,""+uptime,""+manualXp,""+live,""+shared,boost.name(),""+budget,view,""+fullKit,""+advanced,""+details,""+bring,""+questGear);}
        static Preferences decode(String text){
            if(text==null||text.length()>512)return defaults();
            try{
                String[] p=text.split("\\|",-1);if((p.length!=14&&p.length!=15)||!p[0].equals("1"))return defaults();
                int target=Integer.parseInt(p[2]),uptime=Integer.parseInt(p[3]),xp=Integer.parseInt(p[4]),bring=Integer.parseInt(p[13]);
                long budget=Long.parseLong(p[8]);
                if(target<1||target>99||uptime<0||uptime>100||xp<0||xp>200_000_000||bring<0||bring>3||
                   budget<0||budget>100_000_000_000L&&budget!=BudgetScale.UNLIMITED||
                   !Set.of("WORN","OWNED","AFFORDABLE").contains(p[9]))return defaults();
                for(int i:new int[]{5,6,10,11,12})if(!p[i].equals("true")&&!p[i].equals("false"))return defaults();
                return new Preferences(Skill.valueOf(p[1]),target,uptime,xp,Boolean.parseBoolean(p[5]),Boolean.parseBoolean(p[6]),
                    Boost.valueOf(p[7]),budget,p[9],Boolean.parseBoolean(p[10]),Boolean.parseBoolean(p[11]),Boolean.parseBoolean(p[12]),p.length==15?bring:0,p.length==15&&Boolean.parseBoolean(p[14]));
            }catch(IllegalArgumentException ex){return defaults();}
        }
    }
}
