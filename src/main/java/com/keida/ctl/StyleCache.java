package com.keida.ctl;

import java.util.LinkedHashMap;

/** EDT-confined LRU of completed cost envelopes. No component or live client references. */
final class StyleCache {
    private final LinkedHashMap<StyleQuery,StyleFrontier> entries=new LinkedHashMap<>(8,.75f,true);
    private final int maxEntries,maxPoints;
    private int points;
    StyleCache(){this(6,12000);}
    StyleCache(int maxEntries,int maxPoints){this.maxEntries=maxEntries;this.maxPoints=maxPoints;}
    void clear(){entries.clear();points=0;}
    int size(){return entries.size();}
    int weight(){return points;}
    StyleFrontier lookup(StyleQuery query,long cap){
        var existing=entries.get(query);
        return existing!=null&&cap>=0&&query.purchases==(cap>0)&&existing.envelope>=cap?existing:null;
    }
    void remember(StyleQuery query,StyleFrontier result){
        if(query.purchases!=(result.envelope>0))throw new IllegalArgumentException("Wrong budget policy");
        if(result.points>maxPoints||lookup(query,result.envelope)!=null)return;
        var previous=entries.put(query,result);
        points+=result.points-(previous==null?0:previous.points);
        var it=entries.values().iterator();
        while(points>maxPoints||entries.size()>maxEntries){
            points-=it.next().points;
            it.remove();
        }
    }
}
