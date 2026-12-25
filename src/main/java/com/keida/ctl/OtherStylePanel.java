package com.keida.ctl;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import com.bestdps.data.GearSlot;
import net.runelite.client.game.ItemManager;

/** Same visual structure as melee, isolated preview implementation until live validation. */
final class OtherStylePanel extends JPanel {
    private final ItemManager images;
    private final JLabel estimated=new JLabel(),actual=new JLabel(),time=new JLabel(),note=new JLabel(),upkeep=new JLabel(),comparison=new JLabel(),selection=new JLabel();
    private final JLabel actualTime=new JLabel(),stance=new JLabel(),liveState=new JLabel();
    private double actualXpRate=Double.NaN;
    private int actualXp=-1;
    private String actualValue="—",actualTooltip="";
    private final JCheckBox future=new JCheckBox("Include quest-locked gear");
    private final JPanel alternatives=new JPanel();
    private final JCheckBox economicExtended=new JCheckBox("Extended economic comparison");
    private final JCheckBox economicWeaponOnly=new JCheckBox("Compare selected weapon only");
    private final JButton economicButton=new JButton("Compare whole-kit costs (preview)");
    private final JButton afkGearButton=new JButton("AFK gear (experimental)");
    private final JButton manualMagicButton=new JButton("Manual casting (experimental)");
    private final JButton afkButton=new JButton("AFK profiles (experimental)");
    private final JButton progressionButton=new JButton("Progression (experimental)");
    private final JButton cashflowButton=new JButton("Training costs & supplies");
    private final JPanel economicResults=new JPanel();
    private SwingWorker<EconomicSearch.Result,Void> economicWorker;
    private final JButton exitPreview=new JButton("Return to best setup");
    private WornEvaluator worn;
    private String failure;
    private OtherStyleOptimizer.Plan basePlan;
    private List<OtherStyleOptimizer.Plan> inspectionPlans=List.of();
    private int shownAlternatives=8;
    private final JComboBox<TrainingEconomics.Order> alternativeOrder=new JComboBox<>(TrainingEconomics.Order.values());
    private java.util.function.Consumer<Boolean> futureChanged=b->{};
    private final JComboBox<String> quiverRecovery=new JComboBox<>(new String[]{"Unconfirmed / none","Accumulator (72%)","Assembler (80%)"});
    private final JCheckBox skillCapeVorkath=new JCheckBox("Ranging / Max cape: Vorkath head applied");
    private final JSpinner chinDistance=new JSpinner(new SpinnerNumberModel(1,1,7,1));
    private final JSpinner crystalHits=new JSpinner(new SpinnerNumberModel(-1,-1,1500,1));
    private final JPanel upkeepScenarios=new JPanel();
    private final JPanel godScenarios=new JPanel();
    private final JCheckBox godSara=new JCheckBox("Saradomin Strike unlocked"),godGuthix=new JCheckBox("Claws of Guthix unlocked"),godZam=new JCheckBox("Flames of Zamorak unlocked"),godCharge=new JCheckBox("Maintain Charge (80 Magic)");
    private final JCheckBox atlatlBoost=new JCheckBox("Strength weapons: divine super combat");
    private final JCheckBox potion=new JCheckBox("Divine ranging"),prayer=new JCheckBox("Best available prayer");
    private final JToggleButton[] views={new JToggleButton("Worn"),new JToggleButton("Owned",true),new JToggleButton("Budget")};
    private final JSlider budget=new JSlider(0,BudgetScale.last(),0);
    private final JSpinner exact=new JSpinner(new SpinnerNumberModel(0L,0L,100_000_000_000L,50_000_000L));
    private final JLabel budgetText=new JLabel("Owned / Free");
    private final Set<GearSlot> inspected=EnumSet.noneOf(GearSlot.class), hints=EnumSet.noneOf(GearSlot.class);
    private final Map<GearSlot,javax.swing.border.Border> ownershipBorders=new EnumMap<>(GearSlot.class);
    private int pulseFrame;
    private final javax.swing.Timer pulse=new javax.swing.Timer(200,e->pulseTick());
    private final Map<GearSlot,JButton> buttons=new EnumMap<>(GearSlot.class);
    private final JPanel grid=new JPanel(new GridLayout(5,3,3,3));
    private final JButton loadedDarts=new UpgradeGlowButton("Darts");
    private final JComboBox<String> magicSpells=new JComboBox<>();
    private boolean editingSpells,dartInspect;
    private final JPanel budgetPanel=new JPanel();
    private final javax.swing.Timer debounce=new javax.swing.Timer(300,e->request(true));
    private final StyleCache cache=new StyleCache();
    private List<?> active=List.of();
    private SwingWorker<List<OtherStyleOptimizer.Plan>,Void> worker;
    private GearCatalog.Levels levels;
    private EquipmentSnapshot snapshot=EquipmentSnapshot.empty();
    private Map<Integer,Long> prices=Map.of(),directPrices=Map.of();
    private boolean range=true,defensive,sync,rigour,augury,deadeye,vigour;
    private int prayerLevel,view=1,goal=99,xp=-1;
    private double uptime=.9;
    private long cap=0;
    private OtherStyleOptimizer.Plan displayed,ownedBest;
    private List<OtherStyleOptimizer.Plan> plans=List.of();
    private GearSlot selectedSlot;
    private final JComboBox<String> supplies=new JComboBox<>();
    private final List<Integer> ammoOptions=new ArrayList<>();
    private boolean editingSupplies;
    private int selectedAmmo;
    private Integer manualBlessing;
    private OtherStyleOptimizer.Spell selectedSpell;
    OtherStylePanel(ItemManager images){
        this.images=images;setLayout(new BoxLayout(this,BoxLayout.Y_AXIS));setAlignmentX(Component.LEFT_ALIGNMENT);debounce.setRepeats(false);
        future.setName("Style quest-locked gear");future.setToolTipText("Include modeled quest/boss unlocks in Budget previews. Level-locked gear is always eligible for Budget previews; estimates use current stats.");
        future.addActionListener(e->{futureChanged.accept(future.isSelected());if(future.isSelected()){views[2].doClick();}else schedule();});add(future);
        potion.setName("Style potion");prayer.setName("Style prayer");add(potion);add(prayer);atlatlBoost.setName("Strength weapon boost");atlatlBoost.setToolTipText("Hypothetical Strength boost for Eclipse atlatl and hunter’s spear; cost is separate from Ranged potion.");atlatlBoost.addActionListener(e->schedule());add(atlatlBoost);
        upkeepScenarios.setLayout(new BoxLayout(upkeepScenarios,BoxLayout.Y_AXIS));
        upkeepScenarios.add(new JLabel("Quiver ammo recovery (assumed)"));upkeepScenarios.add(quiverRecovery);
        upkeepScenarios.add(skillCapeVorkath);skillCapeVorkath.addActionListener(e->schedule());
        skillCapeVorkath.setName("Style skill cape recovery confirmation");skillCapeVorkath.setToolTipText("Account-wide upgrade, manually confirmed; unchecked assumes 72% recovery.");
        quiverRecovery.setName("Style quiver recovery confirmation");quiverRecovery.setToolTipText("Select the Ava upgrade you applied to your quiver; not automatically detected. Unconfirmed assumes no recovery.");
        quiverRecovery.addActionListener(e->schedule());
        upkeepScenarios.add(new JLabel("Chinchompa distance (tiles)"));upkeepScenarios.add(chinDistance);chinDistance.addChangeListener(e->schedule());chinDistance.setToolTipText("Single-target distance assumption; no multi-target XP counted.");
        upkeepScenarios.add(new JLabel("Crystal armour hits/hr (-1 unknown)"));upkeepScenarios.add(crystalHits);
        crystalHits.setName("Style crystal hits assumption");crystalHits.setToolTipText("Number of charge-consuming incoming hits per active hour; 0 assumes no hits. Not attacks dealt.");
        crystalHits.addChangeListener(e->schedule());add(upkeepScenarios);
        godScenarios.setLayout(new BoxLayout(godScenarios,BoxLayout.Y_AXIS));
        godScenarios.add(new JLabel("God spell unlocks (confirm manually)"));
        godSara.setName("Style Saradomin confirmation");godGuthix.setName("Style Guthix confirmation");godZam.setName("Style Zamorak confirmation");godCharge.setName("Style Charge assumption");
        for(var check:List.of(godSara,godGuthix,godZam,godCharge)){
            godScenarios.add(check);check.addActionListener(e->{refreshMagicSpells();schedule();});
        }
        godCharge.setToolTipText("Assume Charge maintained every 7 minutes with a matching god cape. Rune upkeep included; auxiliary XP and cast interruption excluded.");
        godScenarios.setVisible(false);add(godScenarios);
        magicSpells.setName("Magic spell selector");magicSpells.setVisible(false);add(magicSpells);
        magicSpells.setToolTipText("Select Standard or Ancient spell. Auto compares supported unlocked spells and powered staves.");
        magicSpells.addActionListener(e->{
            if(editingSpells)return;int index=magicSpells.getSelectedIndex();if(index<0)return;
            var spell=index==0?null:OtherStyleOptimizer.Spell.values()[index-1];
            if(spell!=null&&!spellAvailable(spell)){
                editingSpells=true;magicSpells.setSelectedIndex(selectedSpell==null?0:selectedSpell.ordinal()+1);editingSpells=false;
                magicSpells.setToolTipText(spell.displayName()+" requires "+spell.stats.getMagicLevel()+" Magic"+(spell.ancient()?" and Desert Treasure I":spell.arceuus()?" and applicable quest unlock":""));return;
            }
            selectedSpell=spell;schedule();
        });
        potion.addActionListener(e->schedule());prayer.addActionListener(e->schedule());
        var group=new ButtonGroup();var row=new JPanel(new GridLayout(1,3,2,0));
        for(int j=0;j<3;j++){final int i=j;var b=views[j];b.setMargin(new Insets(2,1,2,1));b.setName("Style view "+i);group.add(b);row.add(b);b.addActionListener(e->{view=i;budgetPanel.setVisible(view==2);schedule();});}
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE,26));add(row);
        budgetPanel.setLayout(new BoxLayout(budgetPanel,BoxLayout.Y_AXIS));budgetPanel.add(new JLabel("Budget (GP)"));
        budget.setName("Style budget slider");budget.setSnapToTicks(true);budget.setMajorTickSpacing(1);budget.setPaintTicks(true);
        budgetPanel.add(budget);budgetPanel.add(budgetText);exact.setName("Style exact budget");budgetPanel.add(exact);add(budgetPanel);budgetPanel.setVisible(false);
        budget.addChangeListener(e->{if(sync)return;sync=true;cap=BudgetScale.at(budget.getValue());if(cap!=Long.MAX_VALUE)exact.setValue(cap);updateBudget();sync=false;schedule();});
        exact.addChangeListener(e->{if(sync)return;sync=true;cap=((Number)exact.getValue()).longValue();budget.setValue(BudgetScale.position(cap));updateBudget();sync=false;schedule();});
        estimated.setName("Style estimated XP");actual.setName("Style actual XP");estimated.setForeground(new Color(0xe2b85e));actual.setForeground(EquipmentGrid.OWNED);
        time.setName("Style estimated time");actualTime.setName("Style actual time");
        stance.setForeground(RateLayout.GOLD);liveState.setForeground(EquipmentGrid.UNKNOWN);
        add(RateLayout.create(estimated,actual,time,actualTime,stance,liveState));
        note.setBorder(BorderFactory.createEmptyBorder(6,0,3,0));RateLayout.setupHeading(note,"");add(note);
        GearSlot[] slots={null,GearSlot.HEAD,null,GearSlot.CAPE,GearSlot.NECK,GearSlot.AMMO,GearSlot.WEAPON,GearSlot.BODY,GearSlot.SHIELD,null,GearSlot.LEGS,null,GearSlot.HANDS,GearSlot.FEET,GearSlot.RING};
        for(int index=0;index<slots.length;index++){var slot=slots[index];if(slot==null){
            if(index==9){
                loadedDarts.setName("Loaded blowpipe darts");loadedDarts.setMargin(new Insets(1,1,1,1));loadedDarts.setPreferredSize(new Dimension(46,38));loadedDarts.setFont(loadedDarts.getFont().deriveFont(10f));loadedDarts.setVisible(false);
                loadedDarts.addActionListener(e->{dartInspect=!dartInspect;selectedSlot=dartInspect?GearSlot.WEAPON:null;inspected.add(GearSlot.WEAPON);hints.remove(GearSlot.WEAPON);applyHints();shownAlternatives=8;renderSelection();});
                grid.add(loadedDarts);
            }else grid.add(new JPanel());continue;}var b=new UpgradeGlowButton(slot==GearSlot.WEAPON?"Wep":slot==GearSlot.SHIELD?"Off":slot.name().substring(0,1)+slot.name().substring(1).toLowerCase(Locale.ROOT));b.setFont(b.getFont().deriveFont(10f));b.setMargin(new Insets(1,1,1,1));b.setPreferredSize(new Dimension(46,38));b.setName("Style gear "+slot);b.addActionListener(e->{dartInspect=false;selectedSlot=selectedSlot==slot?null:slot;inspected.add(slot);hints.remove(slot);applyHints();shownAlternatives=8;renderSelection();});buttons.put(slot,b);grid.add(b);}
        grid.setMaximumSize(new Dimension(180,202));add(RateLayout.centeredGrid(grid));
        var legend=new JPanel(new FlowLayout(FlowLayout.CENTER,3,0));
        String[] keys={"Owned","Buy / charge","Supply","Locked"};Color[] colors={EquipmentGrid.OWNED,EquipmentGrid.PURCHASE,EquipmentGrid.UNKNOWN,EquipmentGrid.LOCKED};
        for(int j=0;j<keys.length;j++){var key=new JLabel(keys[j]);key.setForeground(colors[j]);legend.add(key);}
        legend.setMaximumSize(new Dimension(Integer.MAX_VALUE,36));add(legend);add(comparison);
        upkeep.setBorder(BorderFactory.createEmptyBorder(5,0,0,0));add(upkeep);
        economicButton.setName("Style economic comparison");
        economicButton.setToolTipText("Exact bounded comparison of modeled full kits; includes ideal prayer restoration; excludes resale and unmodeled supplies. Large searches may exceed the limit.");
        economicWeaponOnly.setName("Style economic weapon scope");economicWeaponOnly.setVisible(false);
        economicWeaponOnly.setToolTipText("Keep the currently displayed weapon fixed; search eligible armour and accessories.");add(economicWeaponOnly);
        economicExtended.setName("Style economic extended");economicExtended.setVisible(false);
        economicExtended.setToolTipText("Allow up to one million work visits; may take longer or still hit a limit.");add(economicExtended);
        economicButton.setVisible(false);economicButton.addActionListener(e->compareEconomics());add(economicButton);cashflowButton.setName("Style cashflow scenario");cashflowButton.setVisible(false);
        cashflowButton.addActionListener(e->openCashflow());add(cashflowButton);
        progressionButton.setName("Style progression preview");progressionButton.setVisible(false);
        progressionButton.setToolTipText("Bounded training route from a frozen snapshot. Direct-priced equipment or owned only; expected supplies; optional modeled resale and selected acquisition recipes.");
        progressionButton.addActionListener(e->openProgression());add(progressionButton);
        manualMagicButton.setName("Manual magic preview");manualMagicButton.setVisible(false);manualMagicButton.addActionListener(e->openManualMagic());add(manualMagicButton);
        afkButton.setName("Style AFK preview");afkButton.setVisible(false);afkButton.addActionListener(e->openAfk());add(afkButton);
        afkGearButton.setVisible(false);afkGearButton.setName("Style owned AFK search");afkGearButton.addActionListener(e->openAfkGear());add(afkGearButton);
        economicResults.setName("Style economic results");economicResults.setLayout(new BoxLayout(economicResults,BoxLayout.Y_AXIS));add(economicResults);
        add(selection);
        exitPreview.setName("Style exit preview");exitPreview.setVisible(false);
        exitPreview.addActionListener(e->{displayed=basePlan;manualBlessing=null;render();});add(exitPreview);
        alternatives.setName("Style slot alternatives");alternatives.setLayout(new BoxLayout(alternatives,BoxLayout.Y_AXIS));alternatives.setVisible(false);
        supplies.setName("Style supply choice");supplies.setVisible(false);add(supplies);alternativeOrder.setName("Style alternative sorting");alternativeOrder.setVisible(false);alternativeOrder.addActionListener(e->{shownAlternatives=8;renderSelection();});add(alternativeOrder);add(alternatives);
        supplies.addActionListener(e->{if(editingSupplies)return;int index=supplies.getSelectedIndex();if(index<0)return;
            if(range)selectedAmmo=ammoOptions.get(index);else {
                var chosen=index==0?null:OtherStyleOptimizer.Spell.values()[index-1];
                if(chosen!=null&&levels!=null&&(levels.magic<chosen.stats.getMagicLevel()||chosen.ancient()&&levels.extra.getOrDefault("ancient",0)==0)){
                    editingSupplies=true;supplies.setSelectedIndex(selectedSpell==null?0:selectedSpell.ordinal()+1);editingSupplies=false;return;
                }
                selectedSpell=chosen;
            }schedule();});
        var caveat=new JLabel("<html>Supported model only · some effects unverified · supplies assumed.</html>");caveat.setToolTipText("Supported gear and spells only. Budget may preview level-locked gear at current stats; red borders indicate requirements. Spell unlocks still apply. Ongoing supplies are separate. Minimum starter charges included for modeled purchases; darts are separate. Some reward gear is owned-only.");add(caveat);
        for(var c:getComponents())if(c instanceof JComponent)((JComponent)c).setAlignmentX(Component.LEFT_ALIGNMENT);
        render();
    }
    void setFuture(boolean value){if(future.isSelected()!=value){future.setSelected(value);schedule();}}
    void onFutureChange(java.util.function.Consumer<Boolean> listener){futureChanged=listener;}
    private GearCatalog.Levels scenarioLevels(){
        return OtherStyleOptimizer.defenceTraining(OtherStyleOptimizer.chinDistance(OtherStyleOptimizer.godScenario(OtherStyleOptimizer.upkeepScenario(OtherStyleOptimizer.skillCapeRecoveryScenario(OtherStyleOptimizer.atlatlBoost(levels,range&&atlatlBoost.isSelected()),skillCapeVorkath.isSelected()),new int[]{0,72,80}[quiverRecovery.getSelectedIndex()],((Number)crystalHits.getValue()).intValue()),godSara.isSelected(),godGuthix.isSelected(),godZam.isSelected(),godCharge.isSelected()),((Number)chinDistance.getValue()).intValue()),defensive);
    }
    private GearCatalog.Levels previewLevels(){return OtherStyleOptimizer.futureLevels(scenarioLevels(),future.isSelected()&&view==2);}
    void updateBudget(){budgetText.setText(BudgetScale.label(cap));exact.setVisible(cap!=Long.MAX_VALUE);}
    void mode(boolean ranged){mode(ranged,false);}
    void mode(boolean ranged,boolean defence){if(range!=ranged||defensive!=defence){range=ranged;defensive=defence;selectedSlot=null;dartInspect=false;displayed=null;basePlan=null;ownedBest=null;plans=List.of();inspectionPlans=List.of();selectedAmmo=0;selectedSpell=null;potion.setSelected(false);prayer.setSelected(false);atlatlBoost.setSelected(false);}atlatlBoost.setVisible(range);upkeepScenarios.setVisible(range);godScenarios.setVisible(!range);potion.setText(range?"Divine ranging":"Divine magic");refreshMagicSpells();updatePrayerLabel();schedule();}
    void prayerState(int p,boolean r,boolean a,boolean d,boolean v){if(prayerLevel==p&&rigour==r&&augury==a&&deadeye==d&&vigour==v)return;prayerLevel=p;rigour=r;augury=a;deadeye=d;vigour=v;updatePrayerLabel();schedule();}
    private boolean spellAvailable(OtherStyleOptimizer.Spell spell){
        return levels!=null&&spell.unlocked(scenarioLevels());
    }
    private void refreshMagicSpells(){
        magicSpells.setVisible(!range);if(range)return;
        var labels=new ArrayList<String>();labels.add("Spell: Auto");
        for(var spell:OtherStyleOptimizer.Spell.values())labels.add((spell.bookLabel()+": ")+spell.displayName()+(levels!=null&&OtherStyleOptimizer.effectiveSpell(spell,levels).getElementalUnlockBonus()>0?" +2 fragment":"")+(spellAvailable(spell)?"":" · Locked"));
        if(selectedSpell!=null&&!spellAvailable(selectedSpell))selectedSpell=null;
        int index=selectedSpell==null?0:selectedSpell.ordinal()+1;
        boolean changed=magicSpells.getItemCount()!=labels.size();
        if(!changed)for(int i=0;i<labels.size();i++)if(!labels.get(i).equals(magicSpells.getItemAt(i))){changed=true;break;}
        editingSpells=true;
        if(changed){magicSpells.setModel(new DefaultComboBoxModel<>(labels.toArray(new String[0])));}
        if(magicSpells.getSelectedIndex()!=index)magicSpells.setSelectedIndex(index);
        editingSpells=false;
    }
    private void updatePrayerLabel(){
        int d=levels==null?0:levels.defence;
        String name=range?(rigour&&prayerLevel>=74&&d>=70?"Rigour":deadeye&&prayerLevel>=62?"Deadeye":prayerLevel>=44&&!deadeye?"Eagle Eye":prayerLevel>=26?"Hawk Eye":prayerLevel>=8?"Sharp Eye":"No prayer unlocked"):
            (augury&&prayerLevel>=77&&d>=70?"Augury":vigour&&prayerLevel>=63?"Mystic Vigour":prayerLevel>=45&&!vigour?"Mystic Might":prayerLevel>=27?"Mystic Lore":prayerLevel>=9?"Mystic Will":"No prayer unlocked");
        prayer.setText(name);
    }
    void directPrices(Map<Integer,Long> quotes){directPrices=Map.copyOf(quotes);}
    void updateSupplyObservations(SupplyObservations observations){snapshot=snapshot.withObservations(observations);}
    void snapshot(GearCatalog.Levels lv,EquipmentSnapshot snap,Map<Integer,Long> quotes){
        boolean restoreChanged=PrayerSupply.inventoryBoost(snapshot.inventory)!=PrayerSupply.inventoryBoost(snap.inventory);
        boolean changed=!sameLevels(levels,lv)||!snapshot.owned().equals(snap.owned())||
            view==0&&(!snapshot.worn.equals(snap.worn)||!snapshot.wornSlots.equals(snap.wornSlots)||snapshot.ammo!=snap.ammo)||!prices.equals(quotes)||snapshot.bankScanned!=snap.bankScanned;
        if(lv==null){
            // These are account-specific manual confirmations, not
            // preferences that may be carried to a different character.
            levels=null;SessionDialogs.invalidate(this);
            godSara.setSelected(false);godGuthix.setSelected(false);godZam.setSelected(false);godCharge.setSelected(false);
            skillCapeVorkath.setSelected(false);quiverRecovery.setSelectedIndex(0);crystalHits.setValue(-1);
            atlatlBoost.setSelected(false);potion.setSelected(false);prayer.setSelected(false);
            prayerLevel=0;rigour=augury=deadeye=vigour=false;
            manualBlessing=null;
        }
        levels=lv;snapshot=snap;prices=Map.copyOf(quotes);updatePrayerLabel();refreshMagicSpells();
        if(lv==null){cache.clear();cancel();displayed=null;basePlan=null;ownedBest=null;plans=List.of();inspectionPlans=List.of();selectedSlot=null;dartInspect=false;selectedAmmo=0;selectedSpell=null;refreshMagicSpells();render();}
        else if(changed)schedule();
        else if(restoreChanged){clearEconomics();renderText();if(selectedSlot!=null)renderSelection();}
    }
    private static boolean sameLevels(GearCatalog.Levels a,GearCatalog.Levels b){
        return a==b||a!=null&&b!=null&&a.attack==b.attack&&a.strength==b.strength&&a.defence==b.defence&&a.ranged==b.ranged&&a.magic==b.magic&&a.hp==b.hp&&a.extra.equals(b.extra);
    }
    void goal(int target,int current,double active){boolean change=uptime!=active;goal=target;xp=current;uptime=active;if(change)schedule();else renderText();}
    void actual(double rate,String value,String tip,int liveXp){actualXpRate=rate;actualValue=value;actualTooltip=tip;actualXp=liveXp;renderActual();}
    private void renderActual(){RateLayout.actual(actual,actualTime,liveState,actualXpRate,displayed==null?Double.NaN:displayed.xp,actualXp,goal,actualValue,actualTooltip);}
    private void clearEconomics(){
        var old=economicWorker;economicWorker=null;
        if(old!=null)old.cancel(true);
        economicResults.removeAll();economicResults.revalidate();economicResults.repaint();
        economicButton.setEnabled(true);economicButton.setVisible(false);economicWeaponOnly.setEnabled(true);economicWeaponOnly.setVisible(false);economicExtended.setEnabled(true);economicExtended.setVisible(false);
    }
    void cancel(){
        clearEconomics();
        worn=null;failure=null;active=List.of();
        pulse.stop();hints.clear();inspected.clear();applyHints();debounce.stop();
        var old=worker;worker=null;
        if(old!=null)old.cancel(true);
    }
    void schedule(){request(false);}
    private void request(boolean afterDebounce){
        if(!isVisible()||levels==null)return;
        final var lv=scenarioLevels();
        final var hypothetical=OtherStyleOptimizer.futureLevels(lv,future.isSelected()&&view==2);
        final var snap=snapshot;
        final var quotes=prices;
        final boolean r=range,p=potion.isSelected();
        final int v=view,ammoChoice=selectedAmmo;
        final double u=uptime;
        final long inspectBudget=v==1?0:cap;
        final var spellChoice=selectedSpell;
        final var bonuses=OtherStyleOptimizer.prayers(r,prayerLevel,lv.defence,rigour,augury,deadeye,vigour,prayer.isSelected());
        var ownedIds=Set.copyOf(snap.owned());
        var ownedQuery=new StyleQuery(r,lv,ownedIds,quotes,false,p,bonuses,u,ammoChoice,spellChoice,false);
        var inspectQuery=v==1?ownedQuery:new StyleQuery(r,hypothetical,ownedIds,quotes,inspectBudget>0,
            p,bonuses,u,ammoChoice,spellChoice,v==2);
        var requestKey=List.of(v,ownedQuery,inspectQuery,inspectBudget,snap.worn,snap.wornSlots,snap.ammo,snap.bankScanned);
        if(worker!=null&&active.equals(requestKey))return;
        var priorOwned=cache.lookup(ownedQuery,0);
        var priorInspect=cache.lookup(inspectQuery,inspectBudget);
        cancel();manualBlessing=null;
        displayed=null;basePlan=null;ownedBest=null;plans=List.of();inspectionPlans=List.of();
        if(v!=0&&priorOwned!=null&&priorInspect!=null){
            ownedBest=priorOwned.best(0);
            plans=inspectionPlans=priorInspect.at(inspectBudget);
            displayed=basePlan=plans.isEmpty()?null:plans.get(0);
            render();return;
        }
        if(!afterDebounce)render();
        if(v!=0&&!afterDebounce){debounce.restart();return;}
        active=requestKey;
        RateLayout.setupHeading(note,"Calculating supported setups…");
        worker=new SwingWorker<>(){
            OtherStyleOptimizer.Plan baseline;
            StyleFrontier ownedResult,inspectResult;
            List<OtherStyleOptimizer.Plan> inspect=List.of();
            protected List<OtherStyleOptimizer.Plan> doInBackground(){
                if(v==0){
                    var result=WornEvaluator.evaluate(snap,r,lv,p,bonuses,u,ammoChoice,spellChoice,quotes);
                    SwingUtilities.invokeLater(()->{
                        if(worker!=this||isCancelled())return;
                        worn=result;
                        displayed=basePlan=result.plan;
                        plans=result.plan==null?List.of():List.of(result.plan);
                        render();
                    });
                    if(result.plan==null||isCancelled())return List.of();
                }
                ownedResult=priorOwned==null?ownedQuery.calculate(0):priorOwned;
                if(isCancelled())return List.of();
                baseline=ownedResult.best(0);
                inspectResult=ownedQuery.equals(inspectQuery)?ownedResult:
                    priorInspect==null?inspectQuery.calculate(inspectBudget):priorInspect;
                inspect=inspectResult.at(inspectBudget);
                return inspect;
            }
            protected void done(){
                if(worker!=this)return;
                worker=null;active=List.of();
                try{
                    var result=get();
                    // Only the current generation can publish completed frontiers.
                    if(ownedResult!=null)cache.remember(ownedQuery,ownedResult);
                    if(inspectResult!=null)cache.remember(inspectQuery,inspectResult);
                    inspectionPlans=inspect;ownedBest=baseline;
                    if(v==0){renderText();if(selectedSlot!=null)renderSelection();return;}
                    plans=result;displayed=basePlan=plans.isEmpty()?null:plans.get(0);render();
                }catch(java.util.concurrent.CancellationException ignored){
                    failure="Calculation cancelled";renderText();
                }catch(InterruptedException ex){
                    Thread.currentThread().interrupt();failure="Calculation interrupted";renderText();
                }catch(java.util.concurrent.ExecutionException ex){
                    failure=ex.getCause() instanceof XpSearchGuard.Limit?
                        "Comparison stopped: "+ex.getCause().getMessage()+". Narrow the budget or select ammo/spell. No optimal result claimed.":
                        worn==null?"Calculation failed":"Comparison failed";renderText();
                }
            }
        };worker.execute();
    }
    private void compareEconomics(){
        if(view==0||basePlan==null||levels==null||worker!=null)return;
        var selected=displayed==null?basePlan:displayed;
        int currentWeapon=selected.kit.get(GearSlot.WEAPON).gear.getId();
        String weaponName=selected.kit.get(GearSlot.WEAPON).gear.getName();
        final boolean scoped=economicWeaponOnly.isSelected(),extended=economicExtended.isSelected();
        final int weaponScope=scoped?currentWeapon:0;
        final String scopeLabel=scoped?weaponName+" only":"All eligible weapons";
        clearEconomics();economicButton.setVisible(true);economicButton.setEnabled(false);economicWeaponOnly.setVisible(true);economicWeaponOnly.setEnabled(false);economicExtended.setVisible(true);economicExtended.setEnabled(false);
        economicResults.add(new JLabel("Comparing whole kits…"));economicResults.revalidate();
        final boolean r=range,p=potion.isSelected(),preview=view==2;
        final var lv=OtherStyleOptimizer.futureLevels(scenarioLevels(),preview&&future.isSelected());
        final var owned=Set.copyOf(snapshot.owned());
        final var quotes=prices;final long budgetLimit=preview?cap:0;
        final var spell=selectedSpell;final int ammo=selectedAmmo,points=prayerLevel;
        final double active=uptime;
        final var boosts=OtherStyleOptimizer.prayers(r,points,lv.defence,rigour,augury,deadeye,vigour,prayer.isSelected());
        final int drain=PrayerSupply.styleDrain(r,boosts);
        final boolean restoreBoost=PrayerSupply.inventoryBoost(snapshot.inventory);
        economicWorker=new SwingWorker<>(){
            protected EconomicSearch.Result doInBackground(){
                return EconomicSearch.search(r,lv,owned,quotes,budgetLimit,p,boosts,active,ammo,spell,preview,points,drain,extended?EconomicSearch.EXTENDED_LIMIT:EconomicSearch.DEFAULT_LIMIT,true,true,restoreBoost,weaponScope);
            }
            protected void done(){
                if(economicWorker!=this)return;
                economicWorker=null;economicButton.setEnabled(true);economicWeaponOnly.setEnabled(true);economicExtended.setEnabled(true);economicResults.removeAll();
                try{
                    var result=get();
                    if(!result.complete){
                        economicResults.add(new JLabel("<html>Comparison stopped: "+result.limitReason+". Try extended comparison, one weapon, a smaller budget or specific ammunition/spell. No optimal result claimed.</html>"));
                    }else if(result.options.isEmpty()){
                        economicResults.add(new JLabel("No supported positive-XP kits."));
                    }else{
                        economicResults.add(new JLabel("<html><b>Compared "+num(result.scored)+" modeled kits</b><br>Scope: "+scopeLabel+(extended?" (extended)":"")+"<br>Includes ideal prayer-potion restoration; supply quantities unverified.</html>"));
                        addEconomicOption("Maximum XP",result.best(TrainingEconomics.Order.XP),drain);
                        addEconomicOption("Lowest known GP/hr",result.best(TrainingEconomics.Order.UPKEEP),drain);
                        addEconomicOption("Lowest known GP/1m XP",result.best(TrainingEconomics.Order.GP_PER_XP),drain);
                        if(drain>0)addEconomicOption("Longest prayer duration",result.longestPrayer(),drain);
                    }
                }catch(java.util.concurrent.CancellationException ex){
                    economicResults.add(new JLabel("Comparison cancelled."));
                }catch(InterruptedException ex){
                    Thread.currentThread().interrupt();economicResults.add(new JLabel("Comparison interrupted."));
                }catch(java.util.concurrent.ExecutionException ex){
                    economicResults.add(new JLabel("Comparison failed."));
                }
                economicResults.revalidate();economicResults.repaint();
            }
        };economicWorker.execute();
    }
    private void addEconomicOption(String title,Optional<EconomicSearch.Option> candidate,int drain){
        if(candidate.isEmpty()){
            economicResults.add(new JLabel(title+": unavailable"));return;
        }
        var option=candidate.get();var plan=option.plan;
        String caveat=ReleaseModelNotes.style(plan);
        String costs=Double.isFinite(option.upkeep)?num(option.upkeep)+" GP/hr · "+num(TrainingEconomics.costPerMillion(plan.xp,option.upkeep))+" GP/1m XP":"Supply price unavailable";
        var button=new JButton("<html><b>"+title+"</b><br>"+plan.kit.get(GearSlot.WEAPON).gear.getName()+" · "+num(plan.xp)+" XP/hr<br>"+plan.attack()+"<br>"+costs+(caveat.isEmpty()?"":"<br>Unverified: "+caveat)+"<br>"+num(plan.cost)+" GP equipment"+(drain>0&&Double.isFinite(option.prayerMinutes)?" · "+hours(option.prayerMinutes)+" min prayer":"")+"</html>");
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setToolTipText("Preview this evaluated setup; no equipment or gameplay actions.");
        button.addActionListener(e->{displayed=plan;manualBlessing=null;render();});
        economicResults.add(button);
    }
    private String acquisitionText(OtherStyleOptimizer.Item item){
        long cost=OtherStyleOptimizer.acquisition(item,snapshot.owned(),OtherStyleOptimizer.scenarioPrices(prices,snapshot.owned(),selectedSpell,levels),levels);
        return cost==Long.MAX_VALUE?"Acquisition price unavailable":num(cost)+" GP"+(CraftingLedger.recipe(item.gear.getId())?" (standalone; shared materials allocated across kit)":"");
    }
    private String num(double d){return String.format(Locale.US,"%,.0f",d);}
    private String hours(double d){return Double.isFinite(d)?String.format(Locale.US,"%.1f",d):"—";}
    private int physicalAmmo(){
        if(!OtherStyleOptimizer.freeAmmoSlot(displayed,range))return 0;
        if(manualBlessing!=null)return manualBlessing;
        if(view==0&&displayed==basePlan)return snapshot.ammo;
        return OtherStyleOptimizer.bestBlessing(snapshot.owned(),snapshot.ammo);
    }
    private String physicalAmmoName(int id){
        if(id==30384)return "Crystal blessing (set effect not modeled)";
        return OtherStyleOptimizer.BLESSINGS.getOrDefault(id,"Equipped ammo item "+id);
    }
    private String projectileName(){
        var dart=displayed==null?null:displayed.kit.get(GearSlot.AMMO);
        return dart==null?"Unknown darts":dart.gear.getName();
    }
    private void render(){
        for(var e:buttons.entrySet()){
            var slot=e.getKey();var button=e.getValue();var i=displayed==null?null:displayed.kit.get(slot);
            boolean freeAmmo=slot==GearSlot.AMMO&&OtherStyleOptimizer.freeAmmoSlot(displayed,range);
            if(freeAmmo)i=null;
            button.setIcon(null);button.setText(slot==GearSlot.WEAPON?"Wep":slot==GearSlot.SHIELD?"Off":slot.name().substring(0,1)+slot.name().substring(1).toLowerCase(Locale.ROOT));
            button.setBorder(BorderFactory.createLineBorder(new Color(0x454545)));button.setEnabled(displayed!=null&&!(slot==GearSlot.SHIELD&&displayed.kit.get(GearSlot.WEAPON).gear.isTwoHanded())&&(range||slot!=GearSlot.AMMO)||range&&slot==GearSlot.AMMO||!range&&slot==GearSlot.WEAPON);
            if(freeAmmo){
                int id=physicalAmmo();button.setEnabled(true);
                button.putClientProperty("physicalAmmoId",id);
                button.setToolTipText(id==0?"Empty ammo slot — select owned blessing":physicalAmmoName(id)+(OtherStyleOptimizer.BLESSINGS.containsKey(id)?" · +"+OtherStyleOptimizer.blessingPrayer(id)+" Prayer; no direct XP bonus":" · not included in DPS"));
                if(id>0){button.setBorder(BorderFactory.createLineBorder(OtherStyleOptimizer.BLESSINGS.containsKey(id)?EquipmentGrid.OWNED:EquipmentGrid.UNKNOWN));if(images!=null){var icon=images.getImage(id);button.setIcon(new ImageIcon(icon));button.setText("");icon.onLoaded(()->SwingUtilities.invokeLater(button::repaint));}else button.setText("Ammo");}
            }else if(i!=null){int id=i.gear.getId();boolean supply=slot==GearSlot.AMMO||i.thrown();
                button.setBorder(BorderFactory.createLineBorder((!i.eligible(levels,range)||i.rewardCape()&&!OtherStyleOptimizer.owns(snapshot.owned(),id))?EquipmentGrid.LOCKED:supply?EquipmentGrid.UNKNOWN:OtherStyleOptimizer.owns(snapshot.owned(),id)?EquipmentGrid.OWNED:EquipmentGrid.PURCHASE));
                button.setToolTipText(i.gear.getName()+(OtherStyleOptimizer.chargeable(id)?" · charged state assumed":"")+(supply?" · assumed supply":OtherStyleOptimizer.owns(snapshot.owned(),id)?" · Owned":i.rewardCape()?" · Reward preview: "+i.capeUnlock():" · "+acquisitionText(i))+(OtherStyleOptimizer.crystalComponent(id)?" · Shared shard balance; inactive owned items require one shard to recharge":StaffRecipes.supported(id)?" · Direct GE or staff + component assembly; owned parts credited":OtherStyleOptimizer.nightmareOrb(id)>0?" · Assembly: Nightmare staff + orb; owned components credited":id>=31091&&id<=31097?" · Missing base/upgrade boots + demon tears; shared tears and installed upgrades credited; 80 Magic/60 Runecraft to assemble":"")+" · "+i.requirements()+(!i.eligible(levels,range)?" · Locked: "+i.missingRequirements(levels):""));
                if(images!=null){var icon=images.getImage(id);button.setIcon(new ImageIcon(icon));button.setText("");icon.onLoaded(()->SwingUtilities.invokeLater(button::repaint));}
            }else button.setToolTipText(null);
            if(!freeAmmo)button.putClientProperty("physicalAmmoId",0);
            if(slot==GearSlot.SHIELD&&i!=null&&OtherStyleOptimizer.tomePage(i.gear.getId())!=0)
                button.setToolTipText(button.getToolTipText()+" · 20 charges/page; matching spells consume one charge. Ordinary pages assumed unless a searing-page scenario is selected; no automatic page detection.");
            if(slot==GearSlot.HANDS&&i!=null&&i.gear.getId()==31106)
                button.setToolTipText(button.getToolTipText()+" · One-handed magic: accuracy reroll after a miss; GE or owned-cloth recipe, whichever costs less for the whole setup.");
            if(slot==GearSlot.WEAPON&&displayed!=null&&displayed.kit.get(GearSlot.WEAPON).thrown())button.setToolTipText(button.getToolTipText()+" · Consumable, "+(prices.containsKey(displayed.kit.get(GearSlot.WEAPON).gear.getId())?num(prices.get(displayed.kit.get(GearSlot.WEAPON).gear.getId()))+" GP each":"unit price unavailable"));
            if(slot==GearSlot.WEAPON&&displayed!=null&&displayed.kit.get(GearSlot.WEAPON).atlatl())button.setToolTipText(button.getToolTipText()+" · Strength level and melee strength gear; ranging potion affects accuracy only; burn XP excluded");
            if(slot==GearSlot.WEAPON&&i!=null&&i.woodenPipe())button.setToolTipText(button.getToolTipText()+" · Loaded darts only; no Zulrah scales. Dart tier restrictions apply.");
            if(slot==GearSlot.WEAPON&&i!=null&&i.ralos())button.setToolTipText(button.getToolTipText()+" · Reusable weapon; charged state attacks twice, consumes one splinter per attack. Both direct hits count toward XP.");
            if(slot==GearSlot.WEAPON&&i!=null&&i.revenantBow())button.setToolTipText(button.getToolTipText()+" · One ether per shot; no Wilderness damage bonus at Gemstone Crab.");
            if(slot==GearSlot.WEAPON&&i!=null&&StarterCharges.weapon(i.gear.getId()))button.setToolTipText(button.getToolTipText()+" · Minimum starter charge priced for new purchases; remaining supply quantities not guaranteed.");
            if(slot==GearSlot.WEAPON&&i!=null&&i.gear.getNormalizedName().startsWith("iban's staff"))
                button.setToolTipText(button.getToolTipText()+" · Iban Blast upkeep assumes free recharge trips; actual charge count and trip downtime not modeled.");
            if(slot==GearSlot.WEAPON&&i!=null&&i.gear.getId()==12904)
                button.setToolTipText(button.getToolTipText()+" · 10 scales/minute of continuous combat; venom XP excluded, re-entry overhead not modeled.");
            if(slot==GearSlot.WEAPON&&i!=null&&OtherStyleOptimizer.etherSceptre(i.gear.getId()))
                button.setToolTipText(button.getToolTipText()+" · One revenant ether per attack; purchase includes activation and first charge. Wilderness bonus does not apply here.");
            if(slot==GearSlot.AMMO&&i!=null&&Set.of(9242,21944).contains(i.gear.getId()))
                button.setToolTipText(button.getToolTipText()+" · Ruby proc: 60 damage (66 Zaryte), grants Ranged XP, costs player HP. Estimate assumes HP stays at least 10; healing/downtime not included.");
            if(displayed!=null&&displayed.kit.containsKey(slot)&&displayed.kit.get(slot).gear.getId()==28945)button.setToolTipText(button.getToolTipText()+" · "+GearExplanation.scopeNote(28945));
            if(slot==GearSlot.WEAPON&&displayed!=null&&displayed.kit.get(GearSlot.WEAPON).gear.getId()==34725)button.setToolTipText(button.getToolTipText()+" · Normal attacks only; 3 astral + 2 nature runes per cast");
            if(slot==GearSlot.WEAPON&&displayed!=null&&displayed.kit.get(GearSlot.WEAPON).gear.getId()==31113){
                double tears=OtherStyleOptimizer.price(prices,31111),runes=2*OtherStyleOptimizer.price(prices,560)+OtherStyleOptimizer.price(prices,562);
                button.setToolTipText(button.getToolTipText()+" · Charge options: 1 demon tear ("+(Double.isFinite(tears)?num(tears)+" GP":"price unavailable")+") or 2 death + 1 chaos ("+(Double.isFinite(runes)?num(runes)+" GP":"price unavailable")+"); upkeep uses cheaper known option");
            }
            if(slot==GearSlot.WEAPON&&displayed!=null&&displayed.kit.get(GearSlot.WEAPON).gear.getId()==30634)button.setToolTipText(button.getToolTipText()+" · Standard spell bonus; Bolt/Blast/Wave echo adds damage, no XP or rune cost");
            if(slot==GearSlot.WEAPON&&displayed!=null&&displayed.kit.get(GearSlot.WEAPON).selfAmmo())button.setToolTipText(button.getToolTipText()+(displayed.kit.get(GearSlot.WEAPON).thrown()?" · Consumed per throw; no separate projectile":" · No separate projectile"));
            if(slot==GearSlot.WEAPON&&OtherStyleOptimizer.internalAmmo(displayed))button.setToolTipText(button.getToolTipText()+" · Loaded darts (assumed): "+projectileName()+" · Click weapon to select darts");
        }
        boolean internal=OtherStyleOptimizer.internalAmmo(displayed);
        loadedDarts.setVisible(internal);loadedDarts.setIcon(null);loadedDarts.setText("Darts");
        if(internal){
            var dart=displayed.kit.get(GearSlot.AMMO);
            loadedDarts.setToolTipText("Loaded (assumed): "+projectileName()+" · Click to compare darts");
            loadedDarts.setBorder(BorderFactory.createLineBorder(EquipmentGrid.UNKNOWN));
            if(images!=null&&dart!=null){var icon=images.getImage(dart.gear.getId());loadedDarts.setIcon(new ImageIcon(icon));loadedDarts.setText("");icon.onLoaded(()->SwingUtilities.invokeLater(loadedDarts::repaint));}
        }else{dartInspect=false;loadedDarts.setToolTipText(null);}
        for(var entry:buttons.entrySet())ownershipBorders.put(entry.getKey(),entry.getValue().getBorder());
        refreshHints();
        renderText();renderSelection();
    }
    private void refreshHints(){
        pulse.stop();hints.clear();pulseFrame=0;
        if(displayed!=null&&levels!=null){
            var lv=previewLevels();long limit=view==1?0:cap;
            var boosts=OtherStyleOptimizer.prayers(range,prayerLevel,levels.defence,rigour,augury,deadeye,vigour,prayer.isSelected());
            for(var slot:List.of(GearSlot.CAPE,GearSlot.AMMO,GearSlot.WEAPON)){
                if(inspected.contains(slot)||!range&&slot==GearSlot.AMMO||slot==GearSlot.AMMO&&OtherStyleOptimizer.freeAmmoSlot(displayed,range)||slot==GearSlot.WEAPON&&!OtherStyleOptimizer.internalAmmo(displayed))continue;
                var choices=OtherStyleOptimizer.slotAlternatives(displayed,slot==GearSlot.WEAPON?GearSlot.AMMO:slot,range,lv,snapshot.owned(),prices,limit,potion.isSelected(),boosts,uptime,view==2);
                boolean upgrade=OtherStyleOptimizer.improves(displayed,choices);
                if(slot==GearSlot.CAPE){
                    upgrade=choices.stream().anyMatch(q->OtherStyleOptimizer.capeImproves(displayed,q,range));
                    upgrade|=OtherStyleOptimizer.rewardCapeAlternatives(displayed,range,lv,snapshot.owned(),prices,limit,potion.isSelected(),boosts,uptime,view==2).stream().anyMatch(q->OtherStyleOptimizer.capeImproves(displayed,q,range));
                }
                if(upgrade)hints.add(slot);
            }
        }
        applyHints();
        if(!hints.isEmpty()&&isVisible())pulse.start();
    }
    private void pulseTick(){
        if(!isShowing()||hints.isEmpty()){pulse.stop();return;}
        pulseFrame++;
        applyHints();
        if(pulseFrame>=40)pulse.stop();
    }
    private void applyHints(){
        for(var slot:List.of(GearSlot.CAPE,GearSlot.AMMO,GearSlot.WEAPON)){
            var button=buttons.get(slot);var outer=ownershipBorders.get(slot);
            if(button==null||outer==null)continue;
            boolean hint=hints.contains(slot);
            // Smooth, muted teal highlight, eight seconds then steady until inspected.
            int alpha=pulseFrame>=40?165:100+(int)(130*(.5+.5*Math.sin(pulseFrame*Math.PI/6)));
            var inner=hint?BorderFactory.createLineBorder(new Color(98,195,166,alpha),2):BorderFactory.createEmptyBorder(2,2,2,2);
            button.setBorder(slot==GearSlot.WEAPON&&!hint?outer:BorderFactory.createCompoundBorder(outer,inner));
            ((UpgradeGlowButton)button).glow(hint,pulseFrame);
            String tip=button.getToolTipText();
            String hintText=slot==GearSlot.CAPE?"Cape upgrade available (XP or ammo savings)":slot==GearSlot.WEAPON?"Loaded dart upgrade available":"XP upgrade available";
            if(tip!=null)tip=tip.equals(hintText)?null:tip.replace(" · "+hintText,"");
            String next=hint?(tip==null?hintText:tip+" · "+hintText):tip;
            if(!Objects.equals(button.getToolTipText(),next))button.setToolTipText(next);
            button.repaint();
        }
        ((UpgradeGlowButton)loadedDarts).glow(hints.contains(GearSlot.WEAPON),pulseFrame);
    }
    private int prayerBonus(OtherStyleOptimizer.Plan p,int blessing){
        return p.kit.values().stream().mapToInt(i->i.gear.getBonuses().getPrayer()).sum()+OtherStyleOptimizer.blessingPrayer(blessing);
    }
    private boolean restoreBoost(OtherStyleOptimizer.Plan p){
        return PrayerSupply.inventoryBoost(snapshot.inventory)||p.kit.values().stream().anyMatch(i->PrayerSupply.equippedBoost(i.gear.getId()));
    }
    private double modeledUpkeep(OtherStyleOptimizer.Plan p,int blessing){
        var prayers=OtherStyleOptimizer.prayers(range,prayerLevel,levels.defence,rigour,augury,deadeye,vigour,prayer.isSelected());
        return p.upkeep+PrayerSupply.gpPerHour(prices.getOrDefault(2434,0L),prayerLevel,PrayerSupply.styleDrain(range,prayers),prayerBonus(p,blessing),restoreBoost(p));
    }
    private void openCashflow(){
        var p=displayed;if(p==null||levels==null)return;
        var prayers=OtherStyleOptimizer.prayers(range,prayerLevel,levels.defence,rigour,augury,deadeye,vigour,prayer.isSelected());
        int blessing=physicalAmmo();
        double restoration=PrayerSupply.gpPerHour(prices.getOrDefault(2434,0L),prayerLevel,PrayerSupply.styleDrain(range,prayers),prayerBonus(p,blessing),restoreBoost(p));
        var projection=xp<0||OtherStyleOptimizer.manualCape(p,snapshot.owned())?null:LevelProjection.style(p,xp,goal,scenarioLevels(),range,potion.isSelected(),prayers,uptime,prices,restoration);
        TrainingCostDialog.open(this,xp<0?-1:TrainingMath.remaining(xp,goal),p.xp,modeledUpkeep(p,blessing),p.cost,
            prayerLevel,PrayerSupply.styleDrain(range,prayers),prayerBonus(p,blessing),restoreBoost(p),p.result.getAttackSpeed(),uptime,snapshot.inventoryPrayerDoses,TrainingResources.style(p,range,scenarioLevels(),potion.isSelected(),uptime,prices),snapshot,projection);
    }
    private void openManualMagic(){
        if(range||defensive||levels==null)return;
        var lv=scenarioLevels();var choices=ManualMagicPreview.spells(lv);
        if(choices.isEmpty())return;
        var names=choices.stream().map(OtherStyleOptimizer.Spell::displayName).toArray(String[]::new);
        var select=new JComboBox<String>(names);
        if(SessionDialogs.confirm(this,new Object[]{"Select a spell to cast manually (not AFK).",select},"Manual casting",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)!=JOptionPane.OK_OPTION)return;
        int i=select.getSelectedIndex();if(i<0||levels==null)return;
        var pr=OtherStyleOptimizer.prayers(false,prayerLevel,lv.defence,rigour,augury,deadeye,vigour,prayer.isSelected());
        var result=ManualMagicPreview.compare(snapshot,lv,potion.isSelected(),pr,uptime,choices.get(i),prices);
        var text=new JTextArea(ManualMagicPreview.describe(result),15,40);text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(true);text.setCaretPosition(0);
        SessionDialogs.message(this,new JScrollPane(text),"Experimental manual staff casting estimate",JOptionPane.INFORMATION_MESSAGE);
    }
    private void openAfkGear(){
        if(levels==null)return;
        var lv=scenarioLevels();var owned=Set.copyOf(snapshot.owned());var quotes=Map.copyOf(prices);var direct=Map.copyOf(directPrices);
        boolean r=range,p=potion.isSelected();int ammo=selectedAmmo;var spell=selectedSpell;
        var pr=OtherStyleOptimizer.prayers(r,prayerLevel,lv.defence,rigour,augury,deadeye,vigour,prayer.isSelected());
        AfkGearDialog.open(this,prayerLevel,snapshot,(inputs,target,budget)->
            AfkGearSearch.style(owned,lv,r,p,pr,quotes,ammo,spell,inputs,target,AfkGearSearch.LIMIT,direct,budget));
    }
    private void openAfk(){
        var p=displayed;if(p==null||levels==null||OtherStyleOptimizer.manualCape(p,snapshot.owned()))return;
        var lv=scenarioLevels();
        var pr=OtherStyleOptimizer.prayers(range,prayerLevel,lv.defence,rigour,augury,deadeye,vigour,prayer.isSelected());
        AfkDialog.open(this,AfkTraining.style(p,lv,range,potion.isSelected(),pr,OtherStyleOptimizer.blessingPrayer(physicalAmmo()),prices),snapshot,prayerLevel);
    }
    private void openProgression(){
        if(levels==null||xp<0||TrainingMath.remaining(xp,goal)==0)return;
        var lv=scenarioLevels();var snap=snapshot;var raw=directPrices;
        final int current=xp,target=goal,ammo=selectedAmmo,points=prayerLevel;
        final boolean r=range,p=potion.isSelected(),inventoryBoost=PrayerSupply.inventoryBoost(snap.inventory);
        final double active=uptime;
        final var spell=selectedSpell;
        final var boosts=OtherStyleOptimizer.prayers(r,points,lv.defence,rigour,augury,deadeye,vigour,prayer.isSelected());
        ProgressionDialog.open(this,current,target,cap==Long.MAX_VALUE?0:cap,snap.bankLabel(),(cash,buy,credit,sell,loaded)->
            ProgressionPreview.style(current,target,lv,r,snap,raw,raw,cash,buy,credit,p,boosts,active,ammo,spell,points,
                inventoryBoost,ProgressionPreview.GENERATION_LIMIT,ProgressionPreview.ROUTE_LIMIT,sell,loaded));
    }
    private void renderText(){
        manualMagicButton.setVisible(!range&&!defensive&&levels!=null);
        afkGearButton.setVisible(levels!=null&&!snapshot.owned().isEmpty());
        afkButton.setVisible(displayed!=null&&levels!=null&&!OtherStyleOptimizer.manualCape(displayed,snapshot.owned()));
        progressionButton.setVisible(levels!=null&&xp>=0&&TrainingMath.remaining(xp,goal)>0);

        cashflowButton.setVisible(displayed!=null&&levels!=null);
        economicButton.setVisible(view!=0&&basePlan!=null&&worker==null);economicWeaponOnly.setVisible(economicButton.isVisible());economicExtended.setVisible(economicButton.isVisible());
        var p=displayed;
        estimated.setText(p==null?"<html>Estimated<br>—</html>":"<html>Estimated<br><b>"+num(p.xp)+" XP/hr</b></html>");
        renderActual();
        time.setText(RateLayout.timeToGoal(xp,goal,p==null?Double.NaN:p.xp));
        stance.setText(p==null?" ":String.format(Locale.US,"%.2f DPS",p.result.getDps()));stance.setToolTipText(p!=null&&(range&&OtherStyleOptimizer.barrowsSet(p.kit,"karil's")&&OtherStyleOptimizer.damned(p.kit)||!range&&p.kit.get(GearSlot.WEAPON).gear.getId()==30634)?"Total damage DPS includes non-XP extra hits; estimated XP excludes them.":null);
        if(p==null){comparison.setText("");upkeep.setText("");upkeep.setToolTipText(null);RateLayout.setupHeading(note,levels==null?"Log in to scan gear.":failure!=null?failure:worn!=null?worn.description:worker!=null?"Calculating supported setups…":!snapshot.bankScanned?"Open bank to scan.":!range&&selectedSpell!=null?"No supported kit for "+selectedSpell.displayName()+" — check autocast staff and budget.":"No supported setup yet.");return;}
        String modelNote=ReleaseModelNotes.style(p);
        RateLayout.setupHeading(note,(p!=basePlan?"Preview"+(p.kit.values().stream().anyMatch(i->i.policy.equals("worn"))?" · partial direct stats only":""):view==0&&worn!=null?worn.description:view==1?"Best owned (modeled)":"Best within budget (modeled)")+
            "<br>"+p.attack().replace("ranged ","")+((range||p.kit.get(GearSlot.WEAPON).salamander())&&p.kit.containsKey(GearSlot.AMMO)? (OtherStyleOptimizer.internalAmmo(p)?"<br>Loaded: ":" · ")+p.kit.get(GearSlot.AMMO).gear.getName():"")+
            (!range&&p.spell!=null&&p.spell.charge(scenarioLevels(),p.kit)?"<br>Charge maintained · matching cape":"")+
            (!range&&p.spell!=null&&p.spell.manualCast(p.kit.get(GearSlot.WEAPON))?"<br>Manual casting required":"")+
            (modelNote.isEmpty()?"":"<br><b>Unverified:</b> "+modelNote)+
            (failure!=null?"<br>"+failure:"")+(!snapshot.bankScanned?"<br>Open bank to scan.":"")+((OtherStyleOptimizer.manualCape(p,snapshot.owned())||p.kit.values().stream().anyMatch(i->!i.eligible(levels,range)))?"<br><b>Future setup — unlocks needed</b><br>Estimate at current stats":""));
        var selectedPrayers=OtherStyleOptimizer.prayers(range,prayerLevel,levels.defence,rigour,augury,deadeye,vigour,prayer.isSelected());
        int drain=PrayerSupply.styleDrain(range,selectedPrayers);
        int prayerBonus=p.kit.values().stream().mapToInt(i->i.gear.getBonuses().getPrayer()).sum();
        prayerBonus+=OtherStyleOptimizer.blessingPrayer(physicalAmmo());
        boolean restoreBoost=PrayerSupply.inventoryBoost(snapshot.inventory)||p.kit.values().stream().anyMatch(i->PrayerSupply.equippedBoost(i.gear.getId()));
        double restore=PrayerSupply.gpPerHour(prices.getOrDefault(2434,0L),prayerLevel,drain,prayerBonus,restoreBoost);
        double totalUpkeep=p.upkeep+restore;
        upkeep.setText("<html><b>Upkeep: "+(Double.isFinite(totalUpkeep)?num(totalUpkeep)+" GP/hr":"Price unavailable")+"</b><br>• Ammo / runes / charges"+(potion.isSelected()?" + potion":"")+"<br>Supply quantities unverified<br>"+(OtherStyleOptimizer.hopperApplies(p.kit)?"Hopper extra shot: estimated; XP, rounding / consumption unverified<br>":"")+PrayerSustain.describe(prayerLevel,drain,prayerBonus)+(drain>0?"<br>Ideal prayer doses/hr: "+hours(PrayerSupply.dosesPerHour(prayerLevel,drain,prayerBonus,restoreBoost))+" · "+(Double.isFinite(restore)?num(restore)+" GP/hr":"price unavailable"):"")+"</html>");
        upkeep.setToolTipText(null);if(xp>=0&&Double.isFinite(totalUpkeep))upkeep.setToolTipText("Estimated 10-minute cost: "+num(totalUpkeep/6)+" GP; to goal: "+num(TrainingEconomics.consumption(TrainingMath.remaining(xp,goal),p.xp,totalUpkeep))+" GP. Supply availability not verified. Quiver recovery and crystal incoming hits use the selected assumptions.");
        String compare="";
        if(view==2||p!=basePlan){
            compare="<html>Equipment cost: "+num(p.cost)+" GP"+(OtherStyleOptimizer.manualCape(p,snapshot.owned())?"<br>Reward cape acquisition excluded":"");
            if(ownedBest!=null){
                double gain=p.xp-ownedBest.xp;
                compare+=Math.abs(gain)<1e-8?"<br>No modeled XP gain vs owned":"<br>"+(gain>=0?"+":"")+num(gain)+" XP/hr vs owned";
                if(xp>=0&&gain>0&&!OtherStyleOptimizer.manualCape(p,snapshot.owned())){
                    double saved=TrainingMath.hoursSaved(TrainingMath.remaining(xp,goal),ownedBest.xp,p.xp);
                    if(saved>0&&Double.isFinite(saved))compare+="<br>"+hours(saved)+" hrs saved<br>"+num(TrainingMath.gpPerHourSaved(p.cost,saved))+" GP per hour saved";
                }
            }
            compare+="</html>";
        }
        comparison.setText(compare);comparison.setToolTipText("Estimated incremental equipment acquisition divided by hours saved; excludes supplies, fees, resale and time needed to unlock equipment. Future estimates use current stats.");
    }
    private void renderSelection(){
        boolean internal=OtherStyleOptimizer.internalAmmo(displayed),free=OtherStyleOptimizer.freeAmmoSlot(displayed,range);
        boolean choose=range&&(internal?selectedSlot==GearSlot.WEAPON:!free&&selectedSlot==GearSlot.AMMO);
        supplies.setVisible(choose);editingSupplies=true;
        if(choose){
            supplies.removeAllItems();supplies.addItem(range?(internal?"Auto loaded darts":"Auto ammunition"):"Auto spell");ammoOptions.clear();ammoOptions.add(0);
            if(range){for(var item:OtherStyleOptimizer.ITEMS.values())if(item.gear.getSlot()==GearSlot.AMMO&&(displayed==null||OtherStyleOptimizer.compatibleAmmo(item,displayed.kit.get(GearSlot.WEAPON)))){supplies.addItem(item.gear.getName());ammoOptions.add(item.gear.getId());}
                supplies.setSelectedIndex(Math.max(0,ammoOptions.indexOf(selectedAmmo)));}
            else{for(var spell:OtherStyleOptimizer.Spell.values())supplies.addItem(spell.displayName()+(spell.ancient()?" (Ancient)":"")+(levels!=null&&(levels.magic<spell.stats.getMagicLevel()||spell.ancient()&&levels.extra.getOrDefault("ancient",0)==0)?" · Locked":""));supplies.setSelectedIndex(selectedSpell==null?0:selectedSpell.ordinal()+1);}
        }
        editingSupplies=false;
        alternativeOrder.setVisible(false);
        alternatives.removeAll();alternatives.setVisible(selectedSlot!=null&&displayed!=null);
        exitPreview.setVisible(displayed!=null&&basePlan!=null&&(displayed!=basePlan||manualBlessing!=null));
        if(selectedSlot==null||displayed==null||levels==null){selection.setText("");revalidate();return;}
        if(selectedSlot==GearSlot.AMMO&&free){
            int id=physicalAmmo();selection.setText(id==0?"Empty ammunition slot":"<html>"+physicalAmmoName(id)+"<br>Not used as a projectile</html>");
            var heading=new JLabel("Owned blessings");alternatives.add(heading);
            var list=new ArrayList<Integer>();for(int blessing:snapshot.owned())if(OtherStyleOptimizer.BLESSINGS.containsKey(blessing))list.add(blessing);
            list.sort(Comparator.comparingInt((Integer b)->OtherStyleOptimizer.blessingPrayer(b)).reversed().thenComparingInt(Integer::intValue));
            for(int blessing:list){if(blessing==id)continue;var b=new JButton(OtherStyleOptimizer.BLESSINGS.get(blessing)+" · +"+OtherStyleOptimizer.blessingPrayer(blessing)+" Prayer");b.setName("Style blessing "+blessing);b.addActionListener(e->{manualBlessing=blessing;render();});alternatives.add(b);}
            if(id!=0){var empty=new JButton("Preview empty slot");empty.addActionListener(e->{manualBlessing=0;render();});alternatives.add(empty);}
            if(list.isEmpty())alternatives.add(new JLabel("No owned ordinary blessings found."));
            alternatives.add(new JLabel("<html>Prayer bonus extends active prayer duration; no direct XP gain.</html>"));
            revalidate();repaint();return;
        }
        GearSlot comparisonSlot=dartInspect&&internal?GearSlot.AMMO:selectedSlot;
        var i=displayed.kit.get(comparisonSlot);
        selection.setText(i==null?"Empty slot":"<html>"+i.gear.getName()+"<br>"+(comparisonSlot==GearSlot.AMMO||i.thrown()?"Modeled supply":OtherStyleOptimizer.owns(snapshot.owned(),i.gear.getId())?"Owned":i.rewardCape()?"Reward preview: "+i.capeUnlock():"Purchase: "+acquisitionText(i))+
            (internal&&selectedSlot==GearSlot.WEAPON?"<br>Loaded darts (assumed): "+projectileName():"")+"<br>"+i.requirements()+(!i.eligible(levels,range)?"<br>Locked: "+i.missingRequirements(levels):"")+"</html>");
        var heading=new JLabel(dartInspect&&internal?"Loaded dart alternatives":selectedSlot.name()+" alternatives");alternatives.add(heading);
        var desc=new JLabel(comparisonSlot==GearSlot.WEAPON?"<html>Each weapon gets its own optimized kit.</html>":"<html>Compare one slot; other pieces stay fixed.</html>");alternatives.add(desc);
        var lv=previewLevels();long budgetLimit=view==1?0:cap;
        var bonuses=OtherStyleOptimizer.prayers(range,prayerLevel,levels.defence,rigour,augury,deadeye,vigour,prayer.isSelected());
        var choices=comparisonSlot==GearSlot.WEAPON?inspectionPlans:OtherStyleOptimizer.slotAlternatives(displayed,comparisonSlot,range,lv,snapshot.owned(),prices,budgetLimit,potion.isSelected(),bonuses,uptime,view==2);
        var current=displayed;int count=0,total=0;
        if(selectedSlot==GearSlot.CAPE){
            var rewards=OtherStyleOptimizer.rewardCapeAlternatives(displayed,range,lv,snapshot.owned(),prices,budgetLimit,potion.isSelected(),bonuses,uptime,view==2);
            var combined=new ArrayList<>(choices);combined.addAll(rewards);combined.sort(Comparator.comparingDouble((OtherStyleOptimizer.Plan q)->q.xp).reversed().thenComparing(q->OtherStyleOptimizer.manualCape(q,snapshot.owned())));
            choices=combined;
        }
        if(comparisonSlot!=GearSlot.WEAPON){
            alternativeOrder.setVisible(true);
            alternativeOrder.setToolTipText("Sort evaluated single-slot alternatives only; not a global cost optimizer. Unknown costs last; includes ideal selected prayer restoration.");
            var order=(TrainingEconomics.Order)alternativeOrder.getSelectedItem();
            if(order!=TrainingEconomics.Order.XP)choices=TrainingEconomics.order(choices,order,q->q.xp,q->q.cost,q->modeledUpkeep(q,OtherStyleOptimizer.freeAmmoSlot(q,range)?OtherStyleOptimizer.bestBlessing(snapshot.owned(),0):0));
        }
        for(var candidate:choices){
            var item=candidate.kit.get(comparisonSlot);
            if(item==null||i!=null&&item.gear.getId()==i.gear.getId())continue;
            total++;if(count++>=shownAlternatives)continue;
            var card=new JPanel(new BorderLayout(5,2));card.setBorder(BorderFactory.createEmptyBorder(4,2,4,2));card.setMaximumSize(new Dimension(Integer.MAX_VALUE,125));
            if(images!=null){var icon=images.getImage(item.gear.getId());var img=new JLabel(new ImageIcon(icon));icon.onLoaded(()->SwingUtilities.invokeLater(img::repaint));card.add(img,BorderLayout.WEST);}
            var body=new JPanel();body.setLayout(new BoxLayout(body,BoxLayout.Y_AXIS));
            var name=new JLabel("<html>"+item.gear.getName()+"</html>");body.add(name);
            double delta=candidate.xp-current.xp;
            var gain=new JLabel((delta>=0?"+":"")+num(delta)+" XP/hr");gain.setForeground(delta>0?EquipmentGrid.OWNED:delta<0?EquipmentGrid.LOCKED:EquipmentGrid.UNKNOWN);body.add(gain);
            if(selectedSlot==GearSlot.CAPE&&Double.isFinite(current.upkeep)&&Double.isFinite(candidate.upkeep)&&Math.round(current.upkeep-candidate.upkeep)>0)body.add(new JLabel(num(current.upkeep-candidate.upkeep)+" GP/hr upkeep saved"));
            else if(selectedSlot==GearSlot.CAPE&&OtherStyleOptimizer.capeImproves(current,candidate,range)&&Math.round(delta)==0)body.add(new JLabel("Improved ammo conservation"));
            if(OtherStyleOptimizer.manualCape(candidate,snapshot.owned())){
                body.add(new JLabel("<html>Reward preview · not owned<br>"+candidate.kit.get(GearSlot.CAPE).capeUnlock()+"</html>"));
            }else body.add(new JLabel(num(candidate.cost)+" GP total"));
            String confidence=ReleaseModelNotes.style(candidate);
            if(!confidence.isEmpty()){
                var warning=new JLabel("Unverified effect / compatibility");
                warning.setToolTipText(confidence);body.add(warning);
            }
            if(comparisonSlot!=GearSlot.WEAPON&&alternativeOrder.getSelectedItem()!=TrainingEconomics.Order.XP){
                double modeled=modeledUpkeep(candidate,OtherStyleOptimizer.freeAmmoSlot(candidate,range)?OtherStyleOptimizer.bestBlessing(snapshot.owned(),0):0);
                double perMillion=TrainingEconomics.costPerMillion(candidate.xp,modeled);
                body.add(new JLabel(Double.isFinite(modeled)&&Double.isFinite(perMillion)?num(modeled)+" GP/hr · "+num(perMillion)+" GP/1m XP":"Modeled supply cost unknown"));
            }
            body.add(new JLabel("Max hit "+candidate.result.getMaxHit()+" · "+String.format(Locale.US,"%.2f DPS",candidate.result.getDps())));
            var bar=new JProgressBar(0,1000);bar.setValue((int)Math.round(1000*Math.min(1,candidate.xp/Math.max(candidate.xp,current.xp))));bar.setMaximumSize(new Dimension(Integer.MAX_VALUE,5));bar.setPreferredSize(new Dimension(100,5));bar.setToolTipText("XP/hr relative to the better of these two setups");body.add(bar);
            if(candidate.kit.values().stream().anyMatch(x->!x.eligible(levels,range))){var lock=new JLabel("<html>Future kit · unlocks needed"+(!item.eligible(levels,range)?"<br>"+item.missingRequirements(levels):"")+"</html>");lock.setForeground(EquipmentGrid.LOCKED);body.add(lock);}
            var preview=new JButton("Preview swap");preview.setName("Style preview "+item.gear.getId());preview.setToolTipText(item.eligible(levels,range)?item.requirements():"Locked: "+item.missingRequirements(levels));preview.addActionListener(e->{displayed=candidate;manualBlessing=null;render();});body.add(preview);
            card.add(body,BorderLayout.CENTER);alternatives.add(card);
        }
        if(total==0)alternatives.add(new JLabel("<html>No eligible alternatives within this budget.</html>"));
        if(total>shownAlternatives){var more=new JButton("Show more ("+shownAlternatives+"/"+total+")");more.addActionListener(e->{shownAlternatives+=8;renderSelection();});alternatives.add(more);}
        // Show level/boss-gated examples even when the current account cannot use them.
        if(view!=1||selectedSlot==GearSlot.NECK||selectedSlot==GearSlot.WEAPON){
            int shown=0;
            var locked=new ArrayList<OtherStyleOptimizer.Item>();
            for(var item:OtherStyleOptimizer.ITEMS.values())if(item.matches(range)&&item.gear.getSlot()==selectedSlot&&!item.previewEligible(lv,range,view==2)&&(view!=1&&prices.containsKey(item.gear.getId())&&prices.get(item.gear.getId())<=budgetLimit||OtherStyleOptimizer.notableLocked(item)))locked.add(item);
            locked.sort(Comparator.comparingInt((OtherStyleOptimizer.Item q)->OtherStyleOptimizer.notableLocked(q)?0:1).thenComparing(Comparator.comparingLong((OtherStyleOptimizer.Item q)->prices.getOrDefault(q.gear.getId(),0L)).reversed()));
            if(!locked.isEmpty())alternatives.add(new JLabel("Future equipment"));
            for(var item:locked){if(shown++>=8)break;var label=new JLabel("<html>"+item.gear.getName()+"<br>"+item.missingRequirements(levels)+"<br>"+(prices.containsKey(item.gear.getId())?num(prices.get(item.gear.getId()))+" GP":"Acquisition price unavailable")+"</html>");label.setForeground(EquipmentGrid.LOCKED);alternatives.add(label);}
        }
        if(selectedSlot==GearSlot.NECK||selectedSlot==GearSlot.WEAPON){
            for(var item:OtherStyleOptimizer.ITEMS.values()){
                if(!OtherStyleOptimizer.notableLocked(item)||!item.matches(range)||item.gear.getSlot()!=selectedSlot||!item.previewEligible(lv,range,view==2)||OtherStyleOptimizer.owns(snapshot.owned(),item.gear.getId())||prices.containsKey(item.gear.getId()))continue;
                alternatives.add(new JLabel("<html>"+item.gear.getName()+"<br>Cached purchase price unavailable</html>"));
            }
        }
        if(selectedSlot==GearSlot.CAPE){
            for(int id:new int[]{9756,9762,10498,10499,22109,21791}){
                var cape=OtherStyleOptimizer.ITEMS.get(id);
                if(cape!=null&&!cape.previewEligible(lv,range,view==2)){
                    var lockedCape=new JLabel("<html>"+cape.gear.getName()+" · "+cape.requirements()+"</html>");
                    lockedCape.setForeground(EquipmentGrid.LOCKED);alternatives.add(lockedCape);
                }
            }
            var locks=new JLabel("<html>Unowned rewards are manual previews only. Budget can preview missing skill levels; reward acquisition is not priced.</html>");
            alternatives.add(locks);
        }
        for(var child:alternatives.getComponents())if(child instanceof JComponent)((JComponent)child).setAlignmentX(Component.LEFT_ALIGNMENT);
        revalidate();repaint();
    }
}
