package com.keida.ctl;

import java.util.HashMap;
import java.util.Map;
import com.bestdps.data.Tables;

/** Longer sidebar explanations, kept in text.tsv. */
final class Text {
    private static final Map<String,String> ENTRIES=new HashMap<>();
    static {for(var row:Tables.rows("text.tsv"))ENTRIES.put(row[0],row[1].replace("\\n","\n"));}
    private Text(){}
    static String of(String key){
        var text=ENTRIES.get(key);
        if(text==null)throw new IllegalArgumentException("Missing text "+key);
        return text;
    }
}
