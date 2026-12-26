package com.keida.ctl;

import java.util.*;
import javax.swing.*;

/** Items the user chose to keep in every suggestion, separately for each style.
 * Each is a row under the budget; clicking it lets the plugin choose again. */
final class Pins extends JPanel {
    private static final String KEY="ctl_pin_";
    private static final class Pin {
        final int id;final String name,missing;final boolean twoHanded;
        Pin(int id,String name,String missing,boolean twoHanded){this.id=id;this.name=name;this.missing=missing;this.twoHanded=twoHanded;}
    }
    private final Map<String,Map<String,Pin>> styles=new HashMap<>();
    private Set<Integer> owned=Set.of();
    private String style="melee";
    Runnable changed=()->{};
    Pins(){Ui.column(this);setName("Pinned gear");}
    private Map<String,Pin> of(String style){return styles.computeIfAbsent(style,k->new TreeMap<>());}
    /** @param missing what getting the item takes */
    void pin(Object slot,int id,String name,String missing,boolean twoHanded){
        var pins=of(style);
        if(slot.toString().equals("WEAPON")&&twoHanded)pins.remove("SHIELD");
        var weapon=pins.get("WEAPON");
        if(slot.toString().equals("SHIELD")&&weapon!=null&&weapon.twoHanded)pins.remove("WEAPON");
        pins.put(slot.toString(),new Pin(id,name,missing,twoHanded));refresh();changed.run();
    }
    boolean isEmpty(){return of(style).isEmpty();}
    void style(String style){this.style=style;refresh();}
    /** Pins outlive a world hop, which briefly reports no items at all. */
    void owned(Set<Integer> ids){if(!ids.isEmpty()&&!owned.equals(ids)){owned=Set.copyOf(ids);refresh();}}
    private void refresh(){
        removeAll();
        of(style).forEach((slot,pin)->{
            boolean have=owned.stream().anyMatch(id->GearCatalog.equivalentId(id)==GearCatalog.equivalentId(pin.id))||StyleAcquisition.owns(owned,pin.id);
            var row=new JButton("<html>Pinned: <font color=#e2b85e>"+pin.name+"</font> ×"+(have?"":"<br>Not owned"+pin.missing)+"</html>");
            row.setName("Unpin "+slot);row.setToolTipText(Text.of("pinned"));row.setHorizontalAlignment(JButton.LEFT);row.setMargin(new java.awt.Insets(2,4,2,4));
            Ui.height(row,have?24:38);
            row.addActionListener(e->{of(style).remove(slot);refresh();changed.run();});add(row);
        });
        Ui.alignLeft(this);revalidate();repaint();
    }
    /** The search reads pins from the levels, so remembered results never mix. */
    GearCatalog.Levels apply(GearCatalog.Levels lv,String style){
        if(lv==null)return null;
        var extra=new HashMap<>(lv.extra);extra.keySet().removeIf(k->k.startsWith(KEY));
        of(style).forEach((slot,pin)->extra.put(KEY+slot,pin.id));return lv.with(extra);
    }
    /** Pinned items count as owned: they never use up the budget. */
    Set<Integer> with(Set<Integer> ids,String style){
        var out=new HashSet<>(ids);for(var pin:of(style).values())out.add(pin.id);return out;
    }
    static int at(GearCatalog.Levels lv,Object slot){return lv==null?0:lv.get(KEY+slot);}
}
