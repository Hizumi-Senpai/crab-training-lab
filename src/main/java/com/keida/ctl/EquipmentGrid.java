package com.keida.ctl;

import java.awt.*;
import java.util.*;
import java.util.function.Consumer;
import javax.swing.*;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import static com.keida.ctl.GearCatalog.Slot;

/** Equipment silhouette; buttons only inspect hypothetical swaps, never equip items. */
final class EquipmentGrid extends JPanel {
    private final Map<Slot,JButton> buttons=new EnumMap<>(Slot.class);
    private final ItemManager images;
    private final Set<Slot> hints=EnumSet.noneOf(Slot.class),inspected=EnumSet.noneOf(Slot.class);
    private String hintKey="";
    private int frame;
    private final javax.swing.Timer pulse=new javax.swing.Timer(200,e->{
        if(!isShowing()||hints.isEmpty()){((javax.swing.Timer)e.getSource()).stop();return;}
        frame++;paintHints();if(frame>=40)((javax.swing.Timer)e.getSource()).stop();
    });
    static final Color OWNED=new Color(0x70b978), PURCHASE=new Color(0xd5a64b), UNKNOWN=new Color(0x969696), LOCKED=new Color(0xc97575);
    private final Map<Slot,javax.swing.border.Border> defaultBorders=new EnumMap<>(Slot.class);
    private GearCatalog.Levels levels;
    private Map<Integer,String> locks=Map.of();
    void requirements(GearCatalog.Levels lv,Map<Integer,String> reasons){levels=lv;locks=Map.copyOf(reasons);}
    private final JButton ammoButton=new JButton("Ammo");
    EquipmentGrid(ItemManager images,Consumer<Slot> select) {
        this.images=images;
        setLayout(new GridLayout(5,3,3,3));
        Slot[] layout={null,Slot.HEAD,null,Slot.CAPE,Slot.NECK,null,Slot.WEAPON,Slot.BODY,Slot.SHIELD,
            null,Slot.LEGS,null,Slot.HANDS,Slot.FEET,Slot.RING};
        for(int i=0;i<layout.length;i++){
            Slot slot=layout[i];
            if(i==5){ammoButton.setName("Worn ammo");ammoButton.setEnabled(false);ammoButton.setVisible(false);add(ammoButton);continue;}
            if(slot==null){add(new JPanel());continue;}
            JButton b=new UpgradeGlowButton(shortName(slot));
            b.setName("Gear slot "+slot.name());b.setMargin(new Insets(1,1,1,1));
            b.setPreferredSize(new Dimension(46,38));b.setFocusable(false);
            b.setFont(b.getFont().deriveFont(10f));b.setEnabled(false);
            b.setBackground(ColorScheme.DARKER_GRAY_COLOR);
            b.addActionListener(e->select.accept(slot));buttons.put(slot,b);defaultBorders.put(slot,b.getBorder());add(b);
        }
        setMaximumSize(new Dimension(180,202));setAlignmentX(Component.LEFT_ALIGNMENT);
    }
    void hints(CrabOptimizer.Result kit,Set<Slot> upgrades){
        String key=kit.gear.stream().map(g->String.valueOf(g.entry.id)).collect(java.util.stream.Collectors.joining(","))+"/"+kit.xp;
        if(!key.equals(hintKey)){hintKey=key;inspected.clear();frame=0;}
        hints.clear();hints.addAll(upgrades);hints.removeAll(inspected);paintHints();
        if(!hints.isEmpty()&&frame<40)pulse.start();else pulse.stop();
    }
    void inspectHint(Slot slot){inspected.add(slot);hints.remove(slot);paintHints();if(hints.isEmpty())pulse.stop();}
    void stopHints(){pulse.stop();hints.clear();inspected.clear();hintKey="";frame=0;paintHints();}
    private void paintHints(){
        for(var e:buttons.entrySet()){
            var b=(UpgradeGlowButton)e.getValue();b.glow(hints.contains(e.getKey()),frame);
        }
    }
    void rewardPreview(GearCatalog.Entry item){
        JButton b=buttons.get(item.slot);if(b==null)return;
        b.setBorder(BorderFactory.createLineBorder(LOCKED));
        b.setToolTipText(item.name+" · Unowned reward · "+(item.id==21295?"Complete the Inferno":"Complete the Fight Caves"));
    }
    private static String shortName(Slot slot){
        switch(slot){
            case WEAPON:return "Wep";
            case SHIELD:return "Off";
            case HANDS:return "Glove";
            default:return slot.name().charAt(0)+slot.name().substring(1).toLowerCase(Locale.ROOT);
        }
    }
    void showKit(CrabOptimizer.Result result){showKit(result,EquipmentSnapshot.empty(),java.util.List.of());}
    void showKit(CrabOptimizer.Result result,EquipmentSnapshot snapshot,java.util.List<UpgradePlanner.Quote> purchases){
        if(result==null)stopHints();
        Map<Slot,CrabOptimizer.Gear> kit=new EnumMap<>(Slot.class);
        if(result!=null)for(var g:result.gear)kit.put(g.entry.slot,g);
        ammoButton.setVisible(false);
        for(var e:buttons.entrySet()){
            Slot slot=e.getKey();JButton b=e.getValue();var g=kit.get(slot);
            b.setBorder(defaultBorders.get(slot));b.getAccessibleContext().setAccessibleDescription(null);
            b.setIcon(null);b.setDisabledIcon(null);b.setText(shortName(slot));
            boolean blocked=result!=null&&slot==Slot.SHIELD&&result.gear.get(0).entry.twoHanded;
            b.setEnabled(result!=null&&!blocked);
            b.setToolTipText(blocked?"Two-handed weapon":g==null?slot.name()+" — inspect alternatives":g.entry.name+" — inspect alternatives");
            if(g!=null){
                String source=GearExplanation.source(g.entry.id,snapshot,purchases);
                Color color=source.startsWith("Purchase")?PURCHASE:source.startsWith("Unknown")?UNKNOWN:OWNED;
                if(locks.containsKey(g.entry.id)||levels!=null&&!levels.permits(g.entry))color=LOCKED;
                b.setBorder(BorderFactory.createLineBorder(color,1));
                b.setToolTipText(GearExplanation.tooltip(g.entry,snapshot,purchases,levels,locks));
                b.getAccessibleContext().setAccessibleDescription(g.entry.name+" — "+source);
            }
            if(g!=null&&images!=null){
                final int id=g.entry.id;
                var icon=images.getImage(id);
                b.setText("");b.setIcon(new ImageIcon(icon));
                icon.onLoaded(()->SwingUtilities.invokeLater(b::repaint));
            }else if(g!=null){b.setText(shortName(slot));}
        }
    }
    void showWorn(EquipmentSnapshot snapshot,CrabOptimizer.Result estimate){
        showKit(estimate,snapshot,java.util.List.of());
        for(var entry:snapshot.wornSlots.entrySet()){
            JButton button=buttons.get(entry.getKey());
            int id=entry.getValue();
            if(estimate==null||estimate.gear.stream().noneMatch(g->g.entry.id==id)){
                button.setText(shortName(entry.getKey()));
                button.setToolTipText("Equipped item "+id+" (not modeled in this estimate)");
                if(images!=null){var icon=images.getImage(id);button.setText("");button.setIcon(new ImageIcon(icon));button.setDisabledIcon(new ImageIcon(icon));icon.onLoaded(()->SwingUtilities.invokeLater(button::repaint));}
                button.setBorder(BorderFactory.createLineBorder(UNKNOWN,1));
                button.getAccessibleContext().setAccessibleDescription("Equipped; not modeled");
                button.setEnabled(false);
            }
        }
        ammoButton.setVisible(snapshot.ammo>0);
        ammoButton.setToolTipText(snapshot.ammo==20235?"Ancient blessing (+1 Prayer); no direct melee DPS bonus":"Equipped ammunition; not part of melee optimization");
        ammoButton.setIcon(null);ammoButton.setDisabledIcon(null);ammoButton.setText("Ammo");
        if(snapshot.ammo>0&&images!=null){var icon=images.getImage(snapshot.ammo);ammoButton.setText("");ammoButton.setIcon(new ImageIcon(icon));ammoButton.setDisabledIcon(new ImageIcon(icon));icon.onLoaded(()->SwingUtilities.invokeLater(ammoButton::repaint));}
    }
}
