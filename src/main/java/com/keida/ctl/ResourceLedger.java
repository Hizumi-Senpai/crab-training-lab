package com.keida.ctl;

import java.util.*;

/** Expected replacement resources, not guaranteed attacks or remaining charges.
 * Physical item IDs and synthetic charge pools never share a balance.
 * Keep unknown rates explicit. Never infer internal charge count from item ID.
 */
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
    private final Map<String,Line> ready=new LinkedHashMap<>();
    private final Set<String> caveats=new LinkedHashSet<>();
    private double gpOnly;private boolean incomplete;
    public ResourceLedger item(int id,String label,double rate){
        if(id<=0)throw new IllegalArgumentException("invalid resource ID");
        return add("item:"+id,label,id,rate,true);
    }
    public ResourceLedger pool(String key,String label,double rate){
        add("pool:"+key,label,0,rate,false);
        return readyPool(key,label,rate);
    }
    public ResourceLedger ready(int id,String name,double rate){
        String key="item:"+id;
        var old=ready.get(key);
        ready.put(key,new Line(key,name,id,rate+(old==null?0:old.rate),true));return this;
    }
    public ResourceLedger readyPool(String key,String name,double rate){
        String k="pool:"+key;
        ready.put(k,new Line(k,name,0,rate,false));return this;
    }
    List<Line> readyLines(){return List.copyOf(ready.values());}
    boolean incomplete(){return incomplete;}
    private ResourceLedger add(String key,String label,int id,double rate,boolean physical){
        if(rate==0)return this;
        if(rate<0||Double.isInfinite(rate))throw new IllegalArgumentException("invalid rate");
        var old=lines.get(key);
        lines.put(key,new Line(key,old==null?label:old.label,id,old==null?rate:old.rate+rate,physical));
        return this;
    }
    public ResourceLedger caveat(String text){caveats.add(text);return this;}
    public ResourceLedger gp(double rate){gpOnly+=rate;return this;}
    public ResourceLedger unknown(String text){incomplete=true;return caveat(text);}
    List<Line> lines(){return List.copyOf(lines.values());}
    Set<String> caveats(){return Collections.unmodifiableSet(caveats);}
    double replacementCost(Map<Integer,Long> prices){
        double total=0;
        for(var line:lines.values()){
            if(!line.physical)continue;
            long price=prices.getOrDefault(line.itemId,0L);
            if(price<=0||!Double.isFinite(line.rate))return Double.NaN;
            total+=price*line.rate;
        }
        return total;
    }
    double gpOnlyRate(){return incomplete?Double.NaN:gpOnly;}
    double modeledCost(Map<Integer,Long> prices){return incomplete?Double.NaN:replacementCost(prices)+gpOnly;}
    double hours(Line line,long count){
        if(count<0||!Double.isFinite(line.rate))return Double.NaN;
        return line.rate==0?Double.POSITIVE_INFINITY:count/line.rate;
    }
    double required(Line line,double hours){
        return Double.isFinite(hours)&&hours>=0?Math.ceil(line.rate*hours-1e-9):Double.NaN;
    }
    /** Only bounds based on entered/observed balances, not a full AFK model. */
    double firstKnownLimit(Map<String,Long> balances){
        double result=Double.NaN;
        for(var line:lines.values())result=TrainingCashflow.firstKnownLimit(result,hours(line,balances.getOrDefault(line.key,-1L)));
        return result;
    }
}
