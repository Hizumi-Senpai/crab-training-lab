package com.keida.ctl;

import java.util.*;

/** What training uses up on average. Items and loaded charges are counted apart, and unknown stays unknown. */
final class ResourceLedger implements TrainingResources.Sink {
    static final class Line {
        final String key,label;
        final int itemId;
        final double rate;
        final boolean physical;
        Line(String key,String label,int id,double rate,boolean physical){
            this.key=key;this.label=label;itemId=id;this.rate=rate;this.physical=physical;
        }
    }
    private final Map<String,Line> lines=new LinkedHashMap<>();
    private final Set<String> caveats=new LinkedHashSet<>();
    public ResourceLedger item(int id,String label,double rate){
        if(id<=0)throw new IllegalArgumentException("invalid resource ID");
        return add("item:"+id,label,id,rate,true);
    }
    public ResourceLedger pool(String key,String label,double rate){
        return add("pool:"+key,label,0,rate,false);
    }
    private ResourceLedger add(String key,String label,int id,double rate,boolean physical){
        if(rate==0)return this;
        if(rate<0||Double.isInfinite(rate))throw new IllegalArgumentException("invalid rate");
        var old=lines.get(key);
        lines.put(key,new Line(key,old==null?label:old.label,id,old==null?rate:old.rate+rate,physical));
        return this;
    }
    public ResourceLedger caveat(String text){caveats.add(text);return this;}
    public ResourceLedger gp(double rate){return this;}
    public ResourceLedger unknown(String text){return caveat(text);}
    List<Line> lines(){return List.copyOf(lines.values());}
    Set<String> caveats(){return Collections.unmodifiableSet(caveats);}
    double hours(Line line,long count){
        if(count<0||!Double.isFinite(line.rate))return Double.NaN;
        return line.rate==0?Double.POSITIVE_INFINITY:count/line.rate;
    }
    double required(Line line,double hours){
        return Double.isFinite(hours)&&hours>=0?Math.ceil(line.rate*hours-1e-9):Double.NaN;
    }
}
