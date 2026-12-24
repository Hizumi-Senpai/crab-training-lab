package com.keida.ctl;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Component;
import java.util.Locale;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.Hashtable;
import java.util.concurrent.CancellationException;
import javax.swing.*;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.util.LinkBrowser;
import static com.keida.ctl.TrainingMath.*;

final class TrainingPanel extends PluginPanel {
    private final JComboBox<Skill> skill = new JComboBox<>(Skill.values());
    private final JComboBox<Stance> baselineStyle = new JComboBox<>(Stance.values());
    private final JComboBox<Stance> alternativeStyle = new JComboBox<>(Stance.values());
    private final JSpinner target = new JSpinner(new SpinnerNumberModel(99, 1, 99, 1));
    private final JCheckBox live = new JCheckBox("Use live skill XP", true);
    private final JSpinner current = new JSpinner(new SpinnerNumberModel(0, 0, 200_000_000, 1000));
    private final JSpinner baseline = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 100.0, 0.1));
    private final JSpinner alternative = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 100.0, 0.1));
    private final JSpinner uptime = new JSpinner(new SpinnerNumberModel(90, 0, 100, 1));
    private final JSpinner netGp = new JSpinner(new SpinnerNumberModel(0L, 0L, Long.MAX_VALUE/2, 100000L));
    private final JLabel xpLeft = new JLabel(), baseRate = new JLabel(), altRate = new JLabel();
    private final JLabel baseTime = new JLabel(), altTime = new JLabel(), savings = new JLabel(), efficiency = new JLabel();
    private final JLabel status = new JLabel();
    private int[] liveXp;
    private List<CrabOptimizer.Gear> candidates=List.of();
    private GearCatalog.Levels levels;
    private EquipmentSnapshot snapshot=EquipmentSnapshot.empty();
    private List<UpgradePlanner.Quote> quotes=List.of();
    private final JSpinner budget=new JSpinner(new SpinnerNumberModel(20_000_000L,0L,100_000_000_000L,1_000_000L));
    private final JSlider budgetSlider=new JSlider(0,BudgetScale.last(),BudgetScale.position(20_000_000));
    private final JLabel budgetLabel=new JLabel(BudgetScale.label(20_000_000));
    private boolean budgetSync;
    private long budgetLimit=20_000_000;
    private Map<TrainingMethods.Method,TrainingMethods.Access> access=TrainingMethods.unknownAccess();
    private final JTextArea methodResults=new JTextArea(8,20);
    private final JTextArea methodGuide=new JTextArea(8,20);
    private final JButton refreshPrices=new JButton("Read GE prices");
    private final JButton findUpgrades=new JButton("Single-item upgrades");
    private final JButton findSets=new JButton("Find best full setup");
    private final JButton forgetBank=new JButton("Forget saved bank");
    private Runnable forgetBankAction=()->{};
    private java.util.function.Consumer<SavedState.Preferences> preferencesSink=p->{};
    private boolean restoringPreferences;
    private String lastPreferences="";
    private final JCheckBox potion=new JCheckBox("Super combat");
    private final JCheckBox prayer=new JCheckBox("Best available prayer");
    private CrabOptimizer.Boost availablePrayer=CrabOptimizer.Boost.NONE;
    private final JToggleButton advancedToggle=new JToggleButton("Advanced settings");
    private final JPanel advanced=new JPanel();
    private final JToggleButton purchaseDetailsToggle=new JToggleButton("Purchase details");
    private final JPanel purchaseDetails=new JPanel();
    private final JLabel comparison=new JLabel();
    private final JPanel manualPanel=new JPanel();
    private final JTextArea purchases=new JTextArea(8,20);
    private final JButton usePurchase=new JButton("Show highest-XP result");
    private UpgradePlanner.Option fastestPurchase;
    private BudgetOptimizer.Plan fastestSet;
    private SwingWorker<BudgetOptimizer.SearchResult,Void> setSearch;
    private List<BudgetOptimizer.Plan> cachedWeaponPlans;
    private SwingWorker<List<UpgradePlanner.Option>,Void> upgradeSearch;
    private final JLabel equipmentStatus=new JLabel("Log in to scan equipment.");
    private final JLabel unsupportedWarning=new JLabel();
    private final JLabel equipmentAudit=new JLabel();
    private final javax.swing.Timer sourceNoticeTimer=new javax.swing.Timer(6500,e->{equipmentStatus.setVisible(false);revalidate();});
    private String wornWarning="";
    private final JButton reportIssue=new JButton("Report unsupported gear");
    private Map<Integer,String> wornNames=Map.of();
    private JPanel exactBudgetRow;
    private final JToggleButton catalogDetails=new JToggleButton("Unsupported items (details)");
    private final JTextArea catalogText=new JTextArea(6,18);
    private final JScrollPane catalogPane=new JScrollPane(catalogText);
    private final JCheckBox shared=new JCheckBox("Allow shared XP");
    private final JComboBox<CrabOptimizer.Boost> boost=new JComboBox<>(CrabOptimizer.Boost.values());
    private final JTextArea recommendation=new JTextArea(6,20);
    private final JButton optimize=new JButton("Find best owned gear");
    private SwingWorker<List<CrabOptimizer.Result>,Void> search;
    private CrabOptimizer.Result best;
    private enum GearView { WORN, OWNED, AFFORDABLE }
    private GearView gearView=GearView.OWNED;
    private final java.util.EnumMap<GearView,JToggleButton> viewButtons=new java.util.EnumMap<>(GearView.class);
    private GearCatalog.Slot budgetRestoreSlot;
    private final JButton exitPreview=new JButton("Back to selected setup");
    private CrabOptimizer.Result displayed, affordable;
    private long affordableCost;
    private List<UpgradePlanner.Quote> affordablePurchases=List.of();
    private Map<Integer,String> eligibility=Map.of(),questLocks=Map.of();
    private List<CrabOptimizer.Gear> futureOwned=List.of();
    private List<UpgradePlanner.Quote> allQuotes=List.of();
    private boolean futureChanged;
    private final JCheckBox questGear=new JCheckBox("Include quest-locked gear");
    private final JLabel slotExplanation=new JLabel();
    private final javax.swing.Timer autoSearch=new javax.swing.Timer(250,e->runSearch());
    private final JPanel slotCards=new JPanel();
    private final JTextField slotFilter=new JTextField();
    private final JCheckBox optimizeWeaponKit=new JCheckBox("Optimize full weapon setup",true);
    private final JTextArea swapKit=new JTextArea(6,18);
    private final JScrollPane swapKitPane=new JScrollPane(swapKit);
    private final JToggleButton showSwapKit=new JToggleButton("Show preview equipment");
    private List<SlotAlternatives.Option> shownOptions=List.of();
    private CrabOptimizer.Result slotBase;
    private GearCatalog.Slot inspectedSlot;
    private int slotLimit=8;
    private final JLabel swapPreview=new JLabel();
    private SlotAlternatives.Option selectedSwap;
    private CrabOptimizer.Result selectedSwapBase;
    private final JLabel gearTime=new JLabel(" ");
    private final JLabel viewStatus=new JLabel(" ");
    private final net.runelite.client.game.ItemManager images;
    private final Runnable requestPrices;
    private final javax.swing.Timer budgetRefresh=new javax.swing.Timer(450,e->refreshBudgetPreview());
    private boolean budgetWanted,pricesPending;
    private GearCatalog.Slot pendingSlot;
    private final EquipmentGrid equipmentGrid;
    private final JLabel gearSummary=new JLabel("Calculate your owned setup.");
    private final JTextArea slotResults=new JTextArea(5,18);
    private final JLabel slotHeading=new JLabel("Select an equipment slot");
    private SwingWorker<List<SlotAlternatives.Option>,Void> slotSearch;
    TrainingPanel() {this(()->{},null);}


    TrainingPanel(Runnable priceScan,net.runelite.client.game.ItemManager images) {
        this.images=images;this.requestPrices=priceScan;autoSearch.setRepeats(false);budgetRefresh.setRepeats(false);
        equipmentGrid=new EquipmentGrid(images,this::inspectSlot);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        JLabel heading = new JLabel("Crab Training Lab");
        heading.setForeground(new Color(0xe2b85e));
        add(heading);
        add(new JLabel("Gemstone Crab · Melee"));
        skill.setSelectedItem(Skill.STRENGTH);
        baselineStyle.setSelectedItem(Stance.AGGRESSIVE);
        alternativeStyle.setSelectedItem(Stance.AGGRESSIVE);
        row("Skill", skill); row("Target level", target);
        int advancedStart=getComponentCount();
        live.setName("Use live skill XP"); add(live); row("Current XP", current); add(status);
        row("Combat uptime (%)", uptime);
        advanced.setLayout(new BoxLayout(advanced,BoxLayout.Y_AXIS));
        while(getComponentCount()>advancedStart){
            Component c=getComponent(advancedStart);remove(c);advanced.add(c);
        }
        advanced.setVisible(false);

        advancedToggle.setName("Advanced settings");
        advancedToggle.addActionListener(e->{advanced.setVisible(advancedToggle.isSelected());revalidate();});
        add(advancedToggle);add(advanced);
        int gearStart=getComponentCount();
        equipmentStatus.setName("Equipment status");
        sourceNoticeTimer.setRepeats(false);add(equipmentStatus);
        unsupportedWarning.setName("Unsupported worn warning");unsupportedWarning.setForeground(EquipmentGrid.LOCKED);
        unsupportedWarning.setVisible(false);add(unsupportedWarning);
        reportIssue.setName("Report unsupported gear");reportIssue.setVisible(false);
        reportIssue.setToolTipText("Open the GitHub issue tracker. No player or equipment data is sent automatically.");
        reportIssue.addActionListener(e->LinkBrowser.browse("https://github.com/Hizumi-Senpai/crab-training-lab/issues"));
        add(reportIssue);
        equipmentAudit.setName("Equipment audit");advanced.add(equipmentAudit);
        catalogDetails.setName("Unmodeled gear");catalogDetails.setToolTipText("Items excluded by CTL, not necessarily unusable in game");catalogDetails.setVisible(false);
        catalogText.setName("Unmodeled gear details");catalogText.setEditable(false);catalogText.setLineWrap(true);catalogText.setWrapStyleWord(true);
        catalogPane.setPreferredSize(new Dimension(180,110));catalogPane.setMaximumSize(new Dimension(Integer.MAX_VALUE,150));catalogPane.setVisible(false);
        catalogDetails.addActionListener(e->{catalogPane.setVisible(catalogDetails.isSelected());revalidate();});
        advanced.add(catalogDetails);advanced.add(catalogPane);
        optimize.setName("Find best supported gear");
        forgetBank.setName("Forget saved bank");forgetBank.setVisible(false);forgetBank.addActionListener(e->forgetBankAction.run());advanced.add(forgetBank);
        add(shared);
        questGear.setName("Include quest-locked gear");
        questGear.setToolTipText("Include hypothetical quest/boss unlocks in budget and swap previews; real combat levels still required.");
        questGear.addActionListener(e->{
            quotes=filteredQuotes(allQuotes);clearUpgrades();renderView();
            if(questGear.isSelected()){gearView=GearView.AFFORDABLE;viewButtons.get(gearView).setSelected(true);renderView();scheduleBudget();}
            else if(gearView==GearView.AFFORDABLE)scheduleBudget();
            savePreferences();
        });add(questGear);
        add(new JLabel("Boosts (estimated peak)"));
        potion.setName("Super combat toggle");
        add(potion);
        prayer.setName("Best prayer toggle");add(prayer);
        potion.setText("Super / divine combat");
        potion.setToolTipText("Peak +5 +15% Attack and Strength. Super attack/strength separately give the same peak; divine maintains it for 5 minutes. Supplies assumed, costs excluded.");
        prayer.setToolTipText("Uses the strongest supported unlocked offensive melee prayer(s); assumes sustained prayer points.");
        potion.addActionListener(e->{applyAvailableBoost();savePreferences();});
        prayer.addActionListener(e->{applyAvailableBoost();savePreferences();});
        optimize.setEnabled(false); optimize.addActionListener(e->runSearch());advanced.add(optimize);
        recommendation.setEditable(false);recommendation.setLineWrap(true);recommendation.setWrapStyleWord(true);
        recommendation.setName("Recommendation");
        JPanel views=new JPanel(new java.awt.GridLayout(1,3,2,0));
        ButtonGroup group=new ButtonGroup();
        for(GearView v:GearView.values()){
            JToggleButton b=new JToggleButton(v==GearView.WORN?"Worn":v==GearView.OWNED?"Owned":"Budget",v==gearView);
            b.setName("Gear view "+v.name());b.setMargin(new java.awt.Insets(2,1,2,1));
            b.addActionListener(e->selectView(v));viewButtons.put(v,b);group.add(b);views.add(b);
        }
        views.setMaximumSize(new Dimension(Integer.MAX_VALUE,26));add(views);
        gearSummary.setName("Gear summary");gearSummary.setForeground(new Color(0xe2b85e));add(gearSummary);
        gearTime.setName("Gear time to target");add(gearTime);
        viewStatus.setName("Gear view status");add(viewStatus);
        exitPreview.setName("Exit swap preview");exitPreview.setVisible(false);
        exitPreview.addActionListener(e->{selectedSwap=null;selectedSwapBase=null;swapPreview.setVisible(false);
            showSwapKit.setSelected(false);showSwapKit.setVisible(false);swapKitPane.setVisible(false);exitPreview.setVisible(false);renderView();});
        add(exitPreview);add(equipmentGrid);
        JPanel legend=new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT,4,0));
        JLabel ownedLegend=new JLabel("Owned"),buyLegend=new JLabel("Buy / charge"),unknownLegend=new JLabel("Unknown");
        ownedLegend.setForeground(EquipmentGrid.OWNED);buyLegend.setForeground(EquipmentGrid.PURCHASE);unknownLegend.setForeground(EquipmentGrid.UNKNOWN);
        for(var l:new JLabel[]{ownedLegend,buyLegend,unknownLegend})legend.add(l);
        JLabel lockedLegend=new JLabel("Locked");lockedLegend.setForeground(EquipmentGrid.LOCKED);legend.add(lockedLegend);
        legend.setMaximumSize(new Dimension(Integer.MAX_VALUE,42));add(legend);
        comparison.setName("Automatic upgrade comparison");comparison.setVisible(false);add(comparison);
        slotExplanation.setName("Selected equipment explanation");slotExplanation.setVisible(false);add(slotExplanation);
        slotHeading.setVisible(false);add(slotHeading);
        slotResults.setName("Slot alternatives");slotResults.setEditable(false);slotResults.setLineWrap(true);slotResults.setWrapStyleWord(true);
        // Retain accessible text equivalent for testing and screen-reader details.
        slotResults.setRows(3);
        JScrollPane slotPane=new JScrollPane(slotResults);
        slotPane.setPreferredSize(new Dimension(180,56));slotPane.setMaximumSize(new Dimension(Integer.MAX_VALUE,70));
        slotPane.setVisible(false);add(slotPane);
        slotCards.setName("Visual slot alternatives");slotCards.setLayout(new BoxLayout(slotCards,BoxLayout.Y_AXIS));
        slotFilter.setName("Search slot alternatives");slotFilter.setToolTipText("Search all eligible slot alternatives");
        slotFilter.setMaximumSize(new Dimension(Integer.MAX_VALUE,26));slotFilter.setVisible(false);
        slotFilter.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
            public void insertUpdate(javax.swing.event.DocumentEvent e){filterSlots();}
            public void removeUpdate(javax.swing.event.DocumentEvent e){filterSlots();}
            public void changedUpdate(javax.swing.event.DocumentEvent e){filterSlots();}
        });
        optimizeWeaponKit.setName("Optimize full weapon setup");optimizeWeaponKit.setVisible(false);
        optimizeWeaponKit.setToolTipText("Compare each weapon with its own best supported kit within the total budget");
        optimizeWeaponKit.addActionListener(e->inspectSlot(GearCatalog.Slot.WEAPON,false));
        add(optimizeWeaponKit);add(slotFilter);
        swapPreview.setName("Swap preview");swapPreview.setVisible(false);advanced.add(swapPreview);
        swapKit.setName("Preview equipment");swapKit.setEditable(false);swapKit.setLineWrap(true);swapKit.setWrapStyleWord(true);
        swapKitPane.setPreferredSize(new Dimension(180,130));swapKitPane.setMaximumSize(new Dimension(Integer.MAX_VALUE,150));swapKitPane.setVisible(false);
        showSwapKit.setName("Show preview equipment");showSwapKit.setVisible(false);
        showSwapKit.addActionListener(e->{swapKitPane.setVisible(showSwapKit.isSelected());revalidate();});
        advanced.add(showSwapKit);advanced.add(swapKitPane);add(slotCards);
        JScrollPane details=new JScrollPane(recommendation);
        details.setPreferredSize(new Dimension(180,125));details.setMaximumSize(new Dimension(Integer.MAX_VALUE,160));
        details.setVisible(false);
        JToggleButton detailToggle=new JToggleButton("Show gear details");
        detailToggle.addActionListener(e->{details.setVisible(detailToggle.isSelected());detailToggle.setText(detailToggle.isSelected()?"Hide gear details":"Show gear details");revalidate();});
        advanced.add(detailToggle);advanced.add(details);
        int budgetStart=getComponentCount();
        add(new JLabel("Budget (GP)"));
        budgetSlider.setName("Budget slider");budgetLabel.setName("Budget selection");
        Hashtable<Integer,JLabel> ends=new Hashtable<>();
        for(int i=0;i<=BudgetScale.last();i++){
            JLabel dot=new JLabel("•");dot.setFont(dot.getFont().deriveFont(9f));
            dot.setForeground(i==BudgetScale.last()?EquipmentGrid.PURCHASE:Color.GRAY);ends.put(i,dot);
        }
        budgetSlider.setLabelTable(ends);budgetSlider.setPaintLabels(true);budgetSlider.setSnapToTicks(true);
        budgetSlider.setMajorTickSpacing(1);budgetSlider.setMaximumSize(new Dimension(Integer.MAX_VALUE,36));
        budgetSlider.setToolTipText("50m GP steps up to 1b; enter any exact amount below or choose No limit.");
        add(budgetSlider);
        JPanel budgetCaption=new JPanel(new java.awt.BorderLayout());
        JLabel free=new JLabel("Free"),unlimited=new JLabel("No limit");
        budgetCaption.add(free,java.awt.BorderLayout.WEST);budgetCaption.add(unlimited,java.awt.BorderLayout.EAST);
        budgetCaption.setMaximumSize(new Dimension(Integer.MAX_VALUE,18));add(budgetCaption);
        // One authoritative visible amount; exact input for finite values, text for unlimited.
        exactBudgetRow=new JPanel(new java.awt.BorderLayout());budget.setName("Purchase budget GP");
        exactBudgetRow.add(budget,java.awt.BorderLayout.CENTER);
        exactBudgetRow.add(budgetLabel,java.awt.BorderLayout.NORTH);
        exactBudgetRow.setMaximumSize(new Dimension(Integer.MAX_VALUE,28));add(exactBudgetRow);
        updateBudgetDisplay();
        budgetSlider.addChangeListener(e->{
            if(budgetSync)return;
            budgetSync=true;budgetLimit=BudgetScale.at(budgetSlider.getValue());
            budget.setEnabled(budgetLimit!=BudgetScale.UNLIMITED);
            if(budgetLimit!=BudgetScale.UNLIMITED)budget.setValue(budgetLimit);
            updateBudgetDisplay();
            budgetSync=false;budgetChanged();
        });
        refreshPrices.setName("Read cached GE prices");refreshPrices.setEnabled(false);
        refreshPrices.addActionListener(e->fetchPrices());add(refreshPrices);
        findSets.setName("Find best full setup");findSets.setEnabled(false);
        findSets.addActionListener(e->runSets());add(findSets);
        findUpgrades.setName("Find single-item upgrades");findUpgrades.setEnabled(false);
        findUpgrades.addActionListener(e->runUpgrades());add(findUpgrades);
        purchases.setName("Purchase results");purchases.setEditable(false);purchases.setLineWrap(true);purchases.setWrapStyleWord(true);
        JScrollPane purchasePane=new JScrollPane(purchases);purchasePane.setMaximumSize(new Dimension(Integer.MAX_VALUE,260));add(purchasePane);
        usePurchase.setName("Preview fastest purchase");usePurchase.setToolTipText("Show the highest-XP result in the main gear grid; does not buy or equip anything.");usePurchase.setEnabled(false);
        usePurchase.addActionListener(e->{
            if(best==null||fastestPurchase==null&&fastestSet==null)return;
            var result=fastestSet!=null?fastestSet.result:fastestPurchase.result;
            var buys=fastestSet!=null?fastestSet.purchases:List.of(fastestPurchase.quote);
            long cost=fastestSet!=null?fastestSet.cost:fastestPurchase.quote.price;
            var item=buys.get(0).gear;
            clearSlot();previewSwap(new SlotAlternatives.Option(item,cost,result,true,buys),best);
        });add(usePurchase);
        add(new JLabel("<html>Gross cached prices; no resale, fees or upkeep. Open bank to refresh ownership.</html>"));
        add(new JLabel("<html>Bank snapshot may become stale. Supported items only; some unlocks and specials not modeled.</html>"));
        int plannerStart=getComponentCount();
        row("Current DPS", baseline); row("Current stance", baselineStyle);
        row("Upgrade DPS", alternative); row("Upgrade stance", alternativeStyle);
        row("Net upgrade GP", netGp);
        add(new JSeparator());
        row("XP remaining", xpLeft); row("Current XP/hr", baseRate);
        row("Upgrade XP/hr", altRate); row("Current hours", baseTime); row("Upgrade hours", altTime);
        row("Hours saved", savings); row("GP / hour saved", efficiency);
        add(Box.createVerticalStrut(8));
        add(new JLabel("Gemstone Crab guide"));
        add(new JLabel("<html>All estimates use the same combat uptime setting. Adjust it for breaks and lost damage; it is not a measured XP rate.</html>"));
        methodResults.setName("Training comparison");methodResults.setEditable(false);methodResults.setLineWrap(true);methodResults.setWrapStyleWord(true);
        JScrollPane methodPane=new JScrollPane(methodResults);methodPane.setPreferredSize(new Dimension(180,72));methodPane.setMaximumSize(new Dimension(Integer.MAX_VALUE,95));add(methodPane);
        methodGuide.setName("Training guide");methodGuide.setEditable(false);methodGuide.setLineWrap(true);methodGuide.setWrapStyleWord(true);
        JScrollPane guidePane=new JScrollPane(methodGuide);guidePane.setPreferredSize(new Dimension(180,110));guidePane.setMaximumSize(new Dimension(Integer.MAX_VALUE,150));add(guidePane);
        JButton guide=new JButton("Open Wiki guide");
        guide.addActionListener(e->LinkBrowser.browse("https://oldschool.runescape.wiki/w/"+TrainingMethods.Method.GEM.wiki));add(guide);
        skill.addActionListener(e -> {invalidateSearch();scheduleOwned();refresh();});
        shared.addActionListener(e->{invalidateSearch();scheduleOwned();});
        boost.addActionListener(e->{invalidateSearch();scheduleOwned();});
        uptime.addChangeListener(e->{invalidateSearch();scheduleOwned();});
        budget.addChangeListener(e->{
            if(budgetSync)return;
            budgetSync=true;budgetLimit=((Number)budget.getValue()).longValue();
            budgetSlider.setValue(BudgetScale.position(budgetLimit));updateBudgetDisplay();
            budgetSync=false;budgetChanged();
        });
        target.addChangeListener(e->refreshGearTime());
        live.addActionListener(e -> refresh());
        baselineStyle.addActionListener(e -> refresh());
        alternativeStyle.addActionListener(e -> refresh());
        for (JSpinner s : new JSpinner[]{target,current,baseline,alternative,uptime,netGp})
            s.addChangeListener(e -> refresh());
        organizePanel(gearStart,budgetStart,plannerStart);
        for(var button:new AbstractButton[]{live,shared,optimizeWeaponKit,advancedToggle,purchaseDetailsToggle})
            button.addItemListener(e->savePreferences());
        boost.addActionListener(e->savePreferences());skill.addActionListener(e->savePreferences());
        target.addChangeListener(e->savePreferences());uptime.addChangeListener(e->savePreferences());
        current.addChangeListener(e->{if(!live.isSelected())savePreferences();});
        refresh();
    }
    private void organizePanel(int gearStart,int budgetStart,int plannerStart){
        Component[] components=getComponents();
        JPanel gear=new JPanel();gear.setLayout(new BoxLayout(gear,BoxLayout.Y_AXIS));
        manualPanel.setLayout(new BoxLayout(manualPanel,BoxLayout.Y_AXIS));manualPanel.setName("Manual calculator panel");
        JPanel budgetControls=new JPanel();budgetControls.setLayout(new BoxLayout(budgetControls,BoxLayout.Y_AXIS));
        purchaseDetails.setLayout(new BoxLayout(purchaseDetails,BoxLayout.Y_AXIS));
        // The first four Budget components are heading, slider, current amount and exact input.
        for(int j=budgetStart;j<plannerStart;j++){
            Component c=components[j];remove(c);
            (j<budgetStart+4?budgetControls:purchaseDetails).add(c);
            if(c instanceof JComponent)((JComponent)c).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        for(int j=gearStart;j<budgetStart;j++){
            Component c=components[j];remove(c);
            if(c==gearSummary){
                gear.add(budgetControls);
            }
            gear.add(c);
            if(c instanceof JComponent)((JComponent)c).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        // Keep the detailed shopping list on the same tab, but collapsed by default.
        purchaseDetails.setVisible(false);
        purchaseDetailsToggle.setName("Purchase details");
        purchaseDetailsToggle.addActionListener(e->{purchaseDetails.setVisible(purchaseDetailsToggle.isSelected());revalidate();});
        purchaseDetailsToggle.setText("Detailed purchase analysis");advanced.add(purchaseDetailsToggle);advanced.add(purchaseDetails);
        for(int j=plannerStart;j<components.length;j++){
            Component c=components[j];remove(c);manualPanel.add(c);
            if(c instanceof JComponent)((JComponent)c).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        manualPanel.setVisible(false);
        JToggleButton manualToggle=new JToggleButton("Manual DPS calculator & guide");manualToggle.setName("Manual calculator");
        manualToggle.addActionListener(e->{manualPanel.setVisible(manualToggle.isSelected());revalidate();});
        advanced.add(manualToggle);advanced.add(manualPanel);
        gear.setAlignmentX(Component.LEFT_ALIGNMENT);add(gear);
    }
    void setForgetBankAction(Runnable action){forgetBankAction=action;}
    void setPreferencesSink(java.util.function.Consumer<SavedState.Preferences> sink){preferencesSink=sink;}
    SavedState.Preferences preferences(){
        return new SavedState.Preferences((Skill)skill.getSelectedItem(),integer(target),integer(uptime),live.isSelected()?0:integer(current),
            live.isSelected(),shared.isSelected(),(prayer.isSelected()?CrabOptimizer.Boost.PIETY:CrabOptimizer.Boost.NONE).withPotion(potion.isSelected()),budgetLimit,gearView.name(),
            optimizeWeaponKit.isSelected(),advancedToggle.isSelected(),purchaseDetailsToggle.isSelected(),0,questGear.isSelected());
    }
    private void savePreferences(){
        if(restoringPreferences)return;
        var prefs=preferences();String encoded=prefs.encode();
        if(!encoded.equals(lastPreferences)){lastPreferences=encoded;preferencesSink.accept(prefs);}
    }
    void restorePreferences(SavedState.Preferences prefs){
        restoringPreferences=true;
        try{
            skill.setSelectedItem(prefs.skill);target.setValue(prefs.target);uptime.setValue(prefs.uptime);
            live.setSelected(prefs.live);shared.setSelected(prefs.shared);
            if(!prefs.live)current.setValue(prefs.manualXp);
            potion.setSelected(prefs.boost.potion);
            prayer.setSelected(prefs.boost.prayer());
            applyAvailableBoost();
            budgetSync=true;budgetLimit=prefs.budget;
            budgetSlider.setValue(BudgetScale.position(budgetLimit));budget.setEnabled(budgetLimit!=BudgetScale.UNLIMITED);
            if(budgetLimit!=BudgetScale.UNLIMITED)budget.setValue(budgetLimit);
            updateBudgetDisplay();budgetSync=false;
            optimizeWeaponKit.setSelected(prefs.fullKit);questGear.setSelected(prefs.questGear);quotes=filteredQuotes(allQuotes);
            advancedToggle.setSelected(prefs.advanced);advanced.setVisible(prefs.advanced);
            purchaseDetailsToggle.setSelected(prefs.details);purchaseDetails.setVisible(prefs.details);
            gearView=GearView.valueOf(prefs.view);viewButtons.get(gearView).setSelected(true);
            budgetWanted=gearView==GearView.AFFORDABLE;invalidateSearch();scheduleOwned();refresh();
            lastPreferences=prefs.encode();
        }finally{budgetSync=false;restoringPreferences=false;}
    }
    void updateCatalogAudit(List<String> entries){
        catalogDetails.setVisible(!entries.isEmpty());
        catalogText.setText(entries.isEmpty()?"":"Excluded by CTL, not a restriction on your character.\n\n"+String.join("\n",entries));catalogText.setCaretPosition(0);
        if(entries.isEmpty()){catalogDetails.setSelected(false);catalogPane.setVisible(false);}
        revalidate();
    }
    void updateAvailablePrayer(CrabOptimizer.Boost available){
        if(availablePrayer==available)return;
        availablePrayer=available;
        applyAvailableBoost();
    }
    private void applyAvailableBoost(){
        prayer.setText(availablePrayer==CrabOptimizer.Boost.NONE?"Prayer (none unlocked)":availablePrayer.label);
        prayer.setToolTipText("Best available melee prayer: "+availablePrayer.label+"; assumes sustained prayer points.");
        var next=(prayer.isSelected()?availablePrayer:CrabOptimizer.Boost.NONE).withPotion(potion.isSelected());
        if(boost.getSelectedItem()!=next)boost.setSelectedItem(next);
    }
    void updateEligibility(Map<Integer,String> reasons){eligibility=Map.copyOf(reasons);}
    void updateFutureGear(Map<Integer,String> locks,List<CrabOptimizer.Gear> gear){
        futureChanged=!questLocks.equals(locks)||!gearKey(futureOwned).equals(gearKey(gear));
        questLocks=Map.copyOf(locks);futureOwned=List.copyOf(gear);
    }
    private List<UpgradePlanner.Quote> filteredQuotes(List<UpgradePlanner.Quote> prices){
        return questGear.isSelected()?List.copyOf(prices):prices.stream().filter(q->!questLocks.containsKey(q.gear.entry.id)).collect(java.util.stream.Collectors.toList());
    }
    private List<CrabOptimizer.Gear> budgetCandidates(){
        if(!questGear.isSelected())return candidates;
        var out=new java.util.ArrayList<>(candidates);out.addAll(futureOwned);return List.copyOf(out);
    }
    void updateEquipment(List<CrabOptimizer.Gear> gear,GearCatalog.Levels lv,String message) {
        updateEquipment(gear,lv,message,EquipmentSnapshot.empty(),List.of());
    }
    void updateEquipment(List<CrabOptimizer.Gear> gear,GearCatalog.Levels lv,String message,EquipmentSnapshot snap,List<UpgradePlanner.Quote> prices) {
        allQuotes=List.copyOf(prices);prices=filteredQuotes(prices);
        boolean same=sameLevels(levels,lv)&&gearKey(candidates).equals(gearKey(gear));
        boolean wornChanged=!snapshot.worn.equals(snap.worn)||!snapshot.wornSlots.equals(snap.wornSlots)||snapshot.ammo!=snap.ammo||snapshot.neutralAmmo!=snap.neutralAmmo;
        boolean bankUpdated=snap.bankScanned&&(!snapshot.bankScanned||snapshot.bankTimestamp!=snap.bankTimestamp||snapshot.rememberedBank!=snap.rememberedBank);
        boolean ownershipChanged=!knownOwned(snapshot).equals(knownOwned(snap));
        boolean bankRestoredFresh=snapshot.rememberedBank&&!snap.rememberedBank&&snap.bankScanned;
        boolean priceChanged=futureChanged||!priceKey(quotes).equals(priceKey(prices))||snapshot.bankScanned!=snap.bankScanned||!knownOwned(snapshot).equals(knownOwned(snap));
        candidates=List.copyOf(gear);levels=lv;snapshot=snap;quotes=List.copyOf(prices);futureChanged=false;equipmentGrid.requirements(lv,questLocks);
        equipmentAudit.setText("<html>"+message+"</html>");forgetBank.setVisible(snap.bankScanned);
        updateSourceNotice(lv,snap,message,bankUpdated,ownershipChanged,priceChanged);
        updateWornWarning();
        if(!same){invalidateSearch();scheduleOwned();}
        else if(priceChanged){clearUpgrades();renderView();}
        else if(wornChanged&&gearView==GearView.WORN){clearSlot();renderView();}
        else if(bankRestoredFresh){if(selectedSwap==null)renderView();else previewSwap(selectedSwap,selectedSwapBase);}
        boolean priceResponse=message.contains("Cached price snapshot read.")||pricesPending&&!allQuotes.isEmpty();
        if(priceResponse){
            pricesPending=false;
            var slot=pendingSlot;pendingSlot=null;
            if(slot!=null&&displayed!=null)inspectSlot(slot,false);
            if(budgetWanted&&!quotes.isEmpty())budgetRefresh.restart();
            else if(budgetWanted&&quotes.isEmpty())purchases.setText("No cached eligible GE prices yet. Try Read GE prices again.");
        }
        if(priceChanged&&budgetWanted&&!quotes.isEmpty())budgetRefresh.restart();
        refreshPrices.setEnabled(levels!=null);
        optimize.setEnabled(search==null&&levels!=null && !candidates.isEmpty());
    }
    private void updateBudgetDisplay(){
        budgetLabel.setText(BudgetScale.label(budgetLimit));
        boolean unlimited=budgetLimit==BudgetScale.UNLIMITED;
        budgetLabel.setVisible(unlimited);budget.setVisible(!unlimited);
        budget.setToolTipText("Exact GP budget; slider uses 50m steps");
        if(exactBudgetRow!=null)exactBudgetRow.revalidate();
    }
    private void updateSourceNotice(GearCatalog.Levels lv,EquipmentSnapshot snap,String message,
            boolean bankUpdated,boolean ownershipChanged,boolean priceChanged){
        equipmentStatus.setToolTipText(snap.bankLabel());
        if(lv==null||!snap.bankScanned){
            sourceNoticeTimer.stop();equipmentStatus.setText(lv==null?"Log in to scan equipment.":"Open your bank to scan automatically.");
            equipmentStatus.setVisible(true);return;
        }
        String notice=bankUpdated?(snap.rememberedBank?"Saved bank restored":"Bank updated"):
            ownershipChanged?"Equipment updated":priceChanged&&message.contains("Cached price snapshot read.")?"GE prices updated":null;
        if(notice!=null){equipmentStatus.setText(notice);equipmentStatus.setVisible(true);sourceNoticeTimer.restart();}
    }
    void updateWornNames(Map<Integer,String> names){wornNames=Map.copyOf(names);}
    private void updateWornWarning(){
        var missing=new java.util.TreeSet<Integer>(snapshot.modeledWorn());
        for(var g:candidates)missing.remove(g.entry.id);
        for(var g:futureOwned)missing.remove(g.entry.id);
        String items=missing.stream().map(id->wornNames.containsKey(id)?wornNames.get(id)+" ("+id+")":Integer.toString(id)).collect(java.util.stream.Collectors.joining(", "));
        String warning=missing.isEmpty()?"":"Unsupported worn gear: "+items+". Please report to Crab Training Lab on GitHub.";
        if(!warning.equals(wornWarning)){wornWarning=warning;unsupportedWarning.setText("<html>"+warning.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")+"</html>");}
        unsupportedWarning.setVisible(!missing.isEmpty());reportIssue.setVisible(!missing.isEmpty());
        unsupportedWarning.setToolTipText(warning);
    }
    private static Set<Integer> knownOwned(EquipmentSnapshot snapshot){
        var ids=new java.util.HashSet<>(snapshot.owned());ids.retainAll(GearCatalog.ITEMS.keySet());return ids;
    }
    private static Set<String> gearKey(List<CrabOptimizer.Gear> gear){
        Set<String> key=new java.util.HashSet<>();
        for(var g:gear)key.add(g.entry.id+":"+g.stab+":"+g.slash+":"+g.crush+":"+g.str);
        return key;
    }
    private static Set<String> priceKey(List<UpgradePlanner.Quote> prices){
        Set<String> key=new java.util.HashSet<>();
        for(var q:prices)key.add(q.gear.entry.id+":"+q.price+":"+q.gear.stab+":"+q.gear.slash+":"+q.gear.crush+":"+q.gear.str);
        return key;
    }
    private static boolean sameLevels(GearCatalog.Levels a,GearCatalog.Levels b){
        return a==b||a!=null&&b!=null&&a.attack==b.attack&&a.strength==b.strength&&a.defence==b.defence&&a.ranged==b.ranged&&a.magic==b.magic&&a.hp==b.hp&&a.extra.equals(b.extra);
    }
    void dispose(){sourceNoticeTimer.stop();cancelSearch();}
    void cancelSearch() {autoSearch.stop();budgetRefresh.stop();if(search!=null){search.cancel(true);search=null;} cancelUpgradeSearch();clearSlot();}
    private void clearSlot(){
        if(slotSearch!=null){slotSearch.cancel(true);slotSearch=null;}
        shownOptions=List.of();slotBase=null;inspectedSlot=null;slotLimit=8;slotFilter.setVisible(false);slotFilter.setText("");
        selectedSwap=null;selectedSwapBase=null;swapPreview.setVisible(false);exitPreview.setVisible(false);
        optimizeWeaponKit.setVisible(false);showSwapKit.setSelected(false);showSwapKit.setVisible(false);swapKitPane.setVisible(false);swapKit.setText("");
        slotExplanation.setVisible(false);slotExplanation.setText("");
        slotHeading.setText("Select an equipment slot");slotHeading.setVisible(false);
        slotResults.setText("");slotCards.removeAll();slotCards.revalidate();slotCards.repaint();
    }
    private void inspectSlot(GearCatalog.Slot slot){budgetRestoreSlot=null;if(inspectedSlot==slot&&selectedSwap==null){clearSlot();renderView();return;}inspectSlot(slot,true);}
    private void inspectSlot(GearCatalog.Slot slot,boolean allowPriceRequest){
        if(displayed==null||levels==null)return;
        clearSlot();renderView();
        if(allowPriceRequest&&budgetLimit>0&&quotes.isEmpty()){pendingSlot=slot;fetchPrices();}
        var base=displayed;var owned=budgetCandidates();var ids=snapshot.owned();var priced=quotes;var lv=levels;
        var goal=(Skill)skill.getSelectedItem();boolean allow=shared.isSelected();double active=number(uptime)/100;
        var scenario=(CrabOptimizer.Boost)boost.getSelectedItem();long limit=budgetLimit;
        boolean full=slot==GearCatalog.Slot.WEAPON&&optimizeWeaponKit.isSelected();
        var cached=cachedWeaponPlans;
        optimizeWeaponKit.setVisible(slot==GearCatalog.Slot.WEAPON);
        inspectedSlot=slot;
        slotHeading.setText(slot.name()+" alternatives");slotHeading.setVisible(true);
        slotExplanation.setText("<html>"+GearExplanation.selected(base,slot,snapshot,gearView==GearView.AFFORDABLE?affordablePurchases:List.of()).replace("\n","<br>")+"<br>"+(full?"Each weapon gets its own optimized kit.":"Compare one slot; other pieces stay fixed.")+"</html>");
        slotExplanation.setVisible(true);
        slotResults.setText("Comparing slot swaps...");
        slotCards.add(new JLabel("Comparing…"));slotCards.revalidate();
        slotSearch=new SwingWorker<List<SlotAlternatives.Option>,Void>(){
            protected List<SlotAlternatives.Option> doInBackground(){
                return full?(cached!=null?SlotAlternatives.fromWeaponPlans(base,cached):SlotAlternatives.optimizedWeapons(base,owned,ids,priced,lv,goal,allow,active,scenario,limit)):
                    SlotAlternatives.compare(base,slot,owned,ids,priced,lv,goal,allow,active,scenario,limit);
            }
            protected void done(){
                if(slotSearch!=this)return;
                slotSearch=null;
                try{
                    var options=get();
                    StringBuilder b=new StringBuilder(full?"Best complete kit per weapon.\n":"Same kit, one slot changed.\n");
                    if(options.size()>8)b.append("Top 8 of ").append(options.size()).append(" alternatives.\n");
                    for(var o:options.subList(0,Math.min(8,options.size()))){
                        double gain=o.result.xp-base.xp;
                        b.append(o.item.entry.name).append("\n").append(o.cost==0?"Owned":rate(o.cost)+" GP"+(snapshot.bankScanned?"":" (ownership unknown)"))
                            .append(" | ").append(gain>=0?"+":"").append(rate(gain)).append(" XP/hr\n");
                    }
                    if(options.isEmpty())b.append("No eligible alternatives.\n");
                    if(priced.isEmpty())b.append("Read GE prices for purchase alternatives.");
                    else if(limit==0)b.append("Owned / Free selected.");
                    else b.append(full?"Within total purchase budget.":"Within current per-swap budget; not a full-set search.");
                    slotResults.setText(b.toString());slotResults.setCaretPosition(0);
                    showSlotCards(options,base,slot);
                    if(!options.isEmpty()){
                        var top=options.get(0);
                        double diff=top.result.xp-base.xp;
                        String comparison=diff>1e-7?"Best alternative: +"+rate(diff)+" XP/hr":
                            diff< -1e-7?"Best alternative: "+rate(diff)+" XP/hr":"Best alternative ties this XP rate.";
                        String existing=slotExplanation.getText();
                        slotExplanation.setText(existing.replace("</html>","<br>"+comparison+"</html>"));
                    }
                }catch(CancellationException ignored){}catch(Exception ex){
                    String msg=full?"Full-kit search unavailable; reduce budget or turn off full-kit mode.":"Unable to compare slot.";
                    slotResults.setText(msg);slotCards.removeAll();slotCards.add(new JLabel("<html>"+msg+"</html>"));slotCards.revalidate();}
            }
        };slotSearch.execute();
    }
    private void showSlotCards(List<SlotAlternatives.Option> options,CrabOptimizer.Result base,GearCatalog.Slot slot){
        shownOptions=List.copyOf(options);slotBase=base;inspectedSlot=slot;slotLimit=8;
        slotFilter.setVisible(true);filterSlots();
    }
    private void filterSlots(){
        if(slotBase==null||inspectedSlot==null)return;
        String query=slotFilter.getText().strip().toLowerCase(Locale.ROOT);
        var options=shownOptions.stream().filter(o->o.item.entry.name.toLowerCase(Locale.ROOT).contains(query)).collect(java.util.stream.Collectors.toList());
        renderSlotCards(options,slotBase,inspectedSlot);
    }
    private void renderSlotCards(List<SlotAlternatives.Option> options,CrabOptimizer.Result base,GearCatalog.Slot slot){
        slotCards.removeAll();
        if(options.isEmpty()){
            slotCards.add(new JLabel("No eligible alternatives."));
        }
        String query=slotFilter.getText().strip().toLowerCase(Locale.ROOT);
        if(levels!=null){
            var shown=new java.util.HashSet<String>();
            for(var o:options)shown.add(o.item.entry.name);
            for(var g:base.gear)shown.add(g.entry.name);
            var locked=allQuotes.stream().filter(q->q.gear.entry.slot==slot)
                .filter(q->!levels.permits(q.gear.entry)||questLocks.containsKey(q.gear.entry.id))
                .sorted(java.util.Comparator.comparingInt((UpgradePlanner.Quote q)->q.gear.str).reversed().thenComparingLong(q->q.price))
                .collect(java.util.stream.Collectors.toList());
            int count=0;
            for(var q:locked){
                var e=q.gear.entry;
                if(!e.name.toLowerCase(Locale.ROOT).contains(query)||shown.contains(e.name))continue;
                if(query.isEmpty()&&(q.price>budgetLimit||questLocks.containsKey(e.id)&&!questGear.isSelected()))continue;
                if(count==0)slotCards.add(new JLabel("Future equipment (not currently usable)"));
                String reason=String.join(", ",GearExplanation.missingLevels(e,levels));
                if(questLocks.containsKey(e.id))reason+=(reason.isEmpty()?"":"; ")+questLocks.get(e.id);
                JLabel row=new JLabel("<html>"+e.name+"<br>"+reason+"<br>"+rate(q.price)+" GP</html>");
                row.setForeground(EquipmentGrid.LOCKED);slotCards.add(row);shown.add(e.name);
                if(++count>=4)break;
            }
            if(!query.isEmpty()&&options.isEmpty())for(var e:GearCatalog.ITEMS.values()){
                if(e.slot!=slot||!e.name.toLowerCase(Locale.ROOT).contains(query)||!shown.add(e.name))continue;
                String why=!levels.permits(e)?"Requires "+String.join(", ",GearExplanation.missingLevels(e,levels)):
                    questLocks.containsKey(e.id)?questLocks.get(e.id):
                    quotes.stream().anyMatch(q->q.gear.entry.id==e.id&&q.price>budgetLimit)?"Above current budget":
                    e.styles.stream().noneMatch(st->st.stance.share((Skill)skill.getSelectedItem())>0&&(shared.isSelected()||st.stance!=Stance.CONTROLLED))&&slot==GearCatalog.Slot.WEAPON?"No eligible training stance":
                    eligibility.getOrDefault(e.id,"No eligible priced or owned candidate; or dominated equivalent.");
                JLabel unavailable=new JLabel("<html>"+e.name+"<br>"+why+"</html>");unavailable.setForeground(EquipmentGrid.LOCKED);slotCards.add(unavailable);
                if(++count>=8)break;
            }
        }
        if(!options.isEmpty()&&options.stream().noneMatch(o->o.result.xp>base.xp+1e-7))
            slotCards.add(new JLabel("<html>No listed alternative improves this setup under these assumptions.</html>"));
        double max=Math.max(1,base.xp);
        for(var o:options)max=Math.max(max,o.result.xp);
        for(var o:options.subList(0,Math.min(slotLimit,options.size()))){
            JPanel card=new JPanel(new java.awt.BorderLayout(4,2));
            card.setBorder(BorderFactory.createEmptyBorder(3,2,3,2));card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
            if(images!=null){
                JLabel icon=new JLabel();images.getImage(o.item.entry.id).addTo(icon);card.add(icon,java.awt.BorderLayout.WEST);
            }
            JPanel text=new JPanel();text.setOpaque(false);text.setLayout(new BoxLayout(text,BoxLayout.Y_AXIS));
            JLabel name=new JLabel("<html><body style='width:125px'>"+o.item.entry.name+"</body></html>");name.setToolTipText(o.item.entry.name);
            text.add(name);
            double delta=o.result.xp-base.xp;
            JLabel gain=new JLabel((delta>=0?"+":"")+rate(delta)+" XP/hr");
            gain.setForeground(delta>1e-7?new Color(0x8bcf85):delta< -1e-7?new Color(0xd9a09a):ColorScheme.LIGHT_GRAY_COLOR);
            text.add(gain);
            JLabel price=new JLabel(o.cost==0?"Owned":rate(o.cost)+" GP"+(o.fullSetup?" total":""));
            price.setForeground(o.cost==0?EquipmentGrid.OWNED:EquipmentGrid.PURCHASE);text.add(price);
            if(!futureNotice(o.result).isEmpty()){JLabel future=new JLabel("Future kit · unlocks needed");future.setForeground(EquipmentGrid.LOCKED);text.add(future);}
            text.add(new JLabel("Str "+GearExplanation.signed(o.item.str)+" · "+o.result.style.damage+" "+GearExplanation.signed(o.item.attack(o.result.style.damage))));
            if(GearCatalog.soulreaper(o.item.entry))text.add(new JLabel("5 stacks assumed"));
            if(GearCatalog.chargedScythe(o.item.entry))text.add(new JLabel("Charged · upkeep extra"));
            JButton preview=new JButton("Preview swap");preview.setName("Preview swap "+o.item.entry.id);
            preview.setMargin(new java.awt.Insets(1,2,1,2));
            preview.addActionListener(e->previewSwap(o,base));text.add(preview);
            var click=new java.awt.event.MouseAdapter(){
                @Override public void mouseClicked(java.awt.event.MouseEvent event){if(SwingUtilities.isLeftMouseButton(event))previewSwap(o,base);}
            };
            card.addMouseListener(click);name.addMouseListener(click);gain.addMouseListener(click);text.addMouseListener(click);
            card.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            if(slot==GearCatalog.Slot.WEAPON){
                JProgressBar bar=new JProgressBar(0,100);bar.setValue((int)Math.round(o.result.xp/max*100));bar.setPreferredSize(new Dimension(90,6));text.add(bar);
            }
            card.add(text,java.awt.BorderLayout.CENTER);card.setMaximumSize(new Dimension(Integer.MAX_VALUE,slot==GearCatalog.Slot.WEAPON?164:144));
            card.setAlignmentX(Component.LEFT_ALIGNMENT);slotCards.add(card);slotCards.add(Box.createVerticalStrut(2));
        }
        String hint=quotes.isEmpty()?"Read GE prices for purchase alternatives.":budgetLimit==0?"Owned / Free selected.":slot==GearCatalog.Slot.WEAPON&&optimizeWeaponKit.isSelected()?"Full kits within total GP budget.":"Swap price only; not a full-set budget.";
        slotCards.add(new JLabel("<html>"+hint+"</html>"));
        if(!snapshot.bankScanned)slotCards.add(new JLabel("<html>Bank ownership not confirmed.</html>"));
        if(options.size()>slotLimit){
            JButton more=new JButton("Show more ("+Math.min(slotLimit,options.size())+"/"+options.size()+")");more.setName("More slot alternatives");
            more.addActionListener(e->{slotLimit+=8;filterSlots();});slotCards.add(more);
        }
        slotCards.revalidate();slotCards.repaint();
    }
    private void previewSwap(SlotAlternatives.Option option,CrabOptimizer.Result base){
        selectedSwap=option;selectedSwapBase=base;
        swapPreview.setText("<html><b>"+option.item.entry.name+"</b><br>"+rate(option.result.xp)+" XP/hr ("+
            (option.result.xp>=base.xp?"+":"")+rate(option.result.xp-base.xp)+")<br>"+(option.fullSetup?"Total kit cost: ":"Swap cost: ")+rate(option.cost)+" GP"+
            (gearView==GearView.AFFORDABLE?(option.fullSetup?"<br>Gross cost from owned gear.":"<br>Not a combined-kit cost."):"")+"</html>");
        StringBuilder kit=new StringBuilder("Complete preview kit:\n");
        for(var g:option.result.gear)kit.append(g.entry.name).append("\n");
        var previewPurchases=previewPurchases(option);
        if(!previewPurchases.isEmpty()){
            kit.append("\nPurchases:\n");
            for(var q:previewPurchases)kit.append(q.gear.entry.name).append(" — ").append(rate(q.price)).append(" GP\n");
        }
        swapKit.setText(kit.toString());swapKit.setCaretPosition(0);
        showSwapKit.setVisible(true);swapPreview.setVisible(true);
        exitPreview.setVisible(true);
        equipmentGrid.showKit(option.result,snapshot,previewPurchases);
        gearSummary.setText("<html><b>"+rate(option.result.xp)+" XP/hr</b><br>"+option.result.style.name+" · "+String.format(Locale.US,"%.2f DPS",option.result.dps)+"</html>");
        viewStatus.setText("<html>"+futureNotice(option.result)+"Preview · "+(option.fullSetup?"full kit":"single swap")+"<br>"+rate(option.cost)+" GP "+(option.fullSetup?"total":"swap")+
            (GearCatalog.soulreaper(option.result.gear.get(0).entry)?"<br>5 stacks assumed":"")+
            (GearCatalog.chargedScythe(option.result.gear.get(0).entry)?"<br>Ongoing charges extra":"")+"</html>");
        refreshGearTime();
        revalidate();repaint();
    }
    private void scheduleOwned(){
        if(levels!=null&&!candidates.isEmpty())autoSearch.restart();
    }
    private void selectView(GearView view){
        gearView=view;usePurchase.setVisible(view!=GearView.AFFORDABLE||fastestSet==null);budgetRestoreSlot=null;pendingSlot=null;clearSlot();renderView();
        if(view==GearView.AFFORDABLE&&affordable==null){budgetWanted=true;refreshBudgetPreview();}
        savePreferences();
    }
    private void renderView(){
        CrabOptimizer.Result next=null;
        String message="";
        if(gearView==GearView.WORN){
            if(levels!=null)next=UpgradePlanner.worn(candidates,snapshot.modeledWorn(),levels,(Skill)skill.getSelectedItem(),shared.isSelected(),number(uptime)/100,(CrabOptimizer.Boost)boost.getSelectedItem()).orElse(null);
            message=next==null?"Equipped gear shown; estimate unavailable (unsupported item or stance).":"Worn · best eligible stance"+(snapshot.neutralAmmo?" · ammo excluded":"");
        }else if(gearView==GearView.OWNED){
            next=best;message=snapshot.bankScanned?"Best owned":"Owned · worn/inventory only";
        }else{
            next=budgetLimit==0?best:affordable;
            message=next!=null?"Best within budget":quotes.isEmpty()?"Reading GE prices…":"Calculating budget setup…";
            if(!snapshot.bankScanned)message+=" · bank not scanned";
        }
        displayed=next;if(gearView==GearView.WORN)equipmentGrid.showWorn(snapshot,next);else equipmentGrid.showKit(next,snapshot,gearView==GearView.AFFORDABLE?affordablePurchases:List.of());
        message=futureNotice(next)+message;
        viewStatus.setText("<html>"+message+"</html>");
        gearSummary.setText(next==null?"No estimate yet":"<html><b>"+rate(next.xp)+" XP/hr</b><br>"+next.style.name+" · "+String.format(Locale.US,"%.2f DPS",next.dps)+"</html>");
        if(next!=null&&GearCatalog.soulreaper(next.gear.get(0).entry))viewStatus.setText("<html>"+message+"<br>Soulreaper: 5 stacks assumed.</html>");
        if(next!=null&&GearCatalog.chargedScythe(next.gear.get(0).entry))viewStatus.setText("<html>"+message+"<br>Charged Scythe; ongoing charges extra.</html>");
        refreshGearTime();
    }
    private String futureNotice(CrabOptimizer.Result result){
        return result!=null&&result.gear.stream().anyMatch(g->questLocks.containsKey(g.entry.id))?"<b>Future setup — unlocks needed</b><br>":"";
    }
    private void refreshGearTime(){
        boolean known=!live.isSelected()||liveXp!=null;
        var visible=selectedSwap==null?displayed:selectedSwap.result;
        gearTime.setText(visible!=null&&known?time(hours(remaining(integer(current),integer(target)),visible.xp))+" hrs to level "+integer(target):" ");
        refreshComparison(visible,known);
    }
    private List<UpgradePlanner.Quote> previewPurchases(SlotAlternatives.Option option){
        return option.fullSetup?option.purchases:TrainingComparison.swapPurchases(option,gearView==GearView.AFFORDABLE?affordablePurchases:List.of());
    }
    private void refreshComparison(CrabOptimizer.Result visible,boolean known){
        if(best==null||visible==null){comparison.setText("");comparison.setToolTipText(null);comparison.setVisible(false);return;}
        long cost=selectedSwap!=null?TrainingComparison.totalCost(previewPurchases(selectedSwap)):
            gearView==GearView.AFFORDABLE&&budgetLimit!=0?affordableCost:0;
        double delta=visible.xp-best.xp;
        if(selectedSwap==null&&gearView==GearView.OWNED&&cost==0&&Math.abs(delta)<1e-7){
            comparison.setText("Best owned baseline · +0 XP/hr");comparison.setToolTipText("Best supported owned setup; no purchase needed.");comparison.setVisible(true);return;
        }
        String pct=best.xp>0?String.format(Locale.US," (%+.1f%%)",100*delta/best.xp):"";
        StringBuilder b=new StringBuilder("<html><b>Compared with best usable owned</b><br>");
        b.append(rate(best.xp)).append(" → ").append(rate(visible.xp)).append(" XP/hr<br>")
            .append(delta>=0?"+":"").append(rate(delta)).append(" XP/hr").append(pct);
        if(known){
            long left=remaining(integer(current),integer(target));
            double saved=hoursSaved(left,best.xp,visible.xp);
            b.append("<br>").append(time(hours(left,best.xp))).append(" → ").append(time(hours(left,visible.xp))).append(" hrs");
            if(Double.isFinite(saved))b.append("<br>").append(time(Math.abs(saved))).append(saved>=0?" hrs saved":" hrs slower");
            double efficiency=gpPerHourSaved(cost,saved);
            if(Double.isFinite(efficiency))b.append("<br>Cost per hour saved: ").append(rate(efficiency)).append(" GP");
        }
        b.append("<br>Gross cost: ").append(rate(cost)).append(" GP");
        if(cost>budgetLimit)b.append("<br>Preview exceeds budget");
        if(cost>0&&!snapshot.bankScanned)b.append("<br>Bank ownership unconfirmed");
        else if(snapshot.rememberedBank&&cost>0)b.append("<br>Saved ownership estimate");
        var buys=selectedSwap!=null?previewPurchases(selectedSwap):gearView==GearView.AFFORDABLE?affordablePurchases:List.<UpgradePlanner.Quote>of();
        StringBuilder detail=new StringBuilder("<html>"+snapshot.bankLabel());
        for(var q:buys)detail.append("<br>").append(q.gear.entry.name).append(": ").append(rate(q.price)).append(" GP");
        detail.append("<br><br><b>Cost per hour saved</b><br>")
            .append("GP spent to remove one hour of training<br>on the way to your selected target level.<br>")
            .append("Formula: gross purchase cost ÷ hours saved.<br>")
            .append("Example: 100m GP ÷ 10 hrs = 10m GP/hr saved.<br>")
            .append("Lower is more cost-efficient; this is not profit.<br>")
            .append("Excludes resale value, fees and ongoing supplies.<br>")
            .append("Shown only when estimated time is saved.");
        comparison.setToolTipText(detail.append("</html>").toString());
        comparison.setText(b.append("</html>").toString());comparison.setVisible(true);
    }
    private void fetchPrices(){
        if(levels==null||pricesPending)return;
        pricesPending=true;requestPrices.run();
        if(budgetWanted)purchases.setText("Reading cached GE prices…");
    }
    private void budgetChanged(){
        if(inspectedSlot!=null)budgetRestoreSlot=inspectedSlot;
        else if(pendingSlot!=null)budgetRestoreSlot=pendingSlot;
        // Budget edits select the affordable setup so the visible grid updates.
        gearView=GearView.AFFORDABLE;
        viewButtons.get(gearView).setSelected(true);usePurchase.setVisible(false);
        clearUpgrades();scheduleBudget();savePreferences();
    }
    private void restoreBudgetSlot(){
        var slot=budgetRestoreSlot;budgetRestoreSlot=null;
        if(slot!=null&&displayed!=null)inspectSlot(slot,false);
    }
    private void scheduleBudget(){
        budgetWanted=true;
        budgetRefresh.restart();
    }
    private void refreshBudgetPreview(){
        if(best==null||!budgetWanted)return;
        if(budgetLimit==0){purchases.setText("Owned / Free: "+rate(best.xp)+" XP/hr. No purchases considered.");renderView();restoreBudgetSlot();return;}
        if(quotes.isEmpty()){fetchPrices();return;}
        if(setSearch==null&&upgradeSearch==null)runSets();
    }
    private void cancelUpgradeSearch(){if(upgradeSearch!=null){upgradeSearch.cancel(true);upgradeSearch=null;}if(setSearch!=null){setSearch.cancel(true);setSearch=null;}}
    private void clearUpgrades() {
        boolean wasPreview=selectedSwap!=null;
        cancelUpgradeSearch();clearSlot();purchases.setText("");
        if(fastestPurchase!=null||fastestSet!=null){alternative.setValue(0.0);netGp.setValue(0L);}
        fastestPurchase=null;fastestSet=null;affordable=null;affordableCost=0;affordablePurchases=List.of();cachedWeaponPlans=null;usePurchase.setEnabled(false);
        if(gearView==GearView.AFFORDABLE||wasPreview)renderView();
        findUpgrades.setEnabled(best!=null);
        findSets.setEnabled(findUpgrades.isEnabled());
    }
    private void invalidateSearch() {
        boolean hadEstimate=best!=null;
        cancelSearch();best=null;displayed=null;
        if(hadEstimate){baseline.setValue(0.0);alternative.setValue(0.0);netGp.setValue(0L);}
        recommendation.setText("");equipmentGrid.showKit(null);gearSummary.setText("Calculate your owned setup.");
        refreshPrices.setEnabled(levels!=null);clearUpgrades();
        optimize.setEnabled(levels!=null && !candidates.isEmpty());renderView();refreshMethods();
    }
    private void runSearch() {
        cancelSearch();best=null;displayed=null;gearTime.setText(" ");equipmentGrid.showKit(null);gearSummary.setText("Calculating...");clearUpgrades();
        if(levels==null || candidates.isEmpty())return;
        var gear=candidates;var lv=levels;var goal=(Skill)skill.getSelectedItem();
        boolean allow=shared.isSelected();double active=number(uptime)/100;
        var scenario=(CrabOptimizer.Boost)boost.getSelectedItem();
        optimize.setEnabled(false);recommendation.setText("Calculating supported owned sets...");
        search=new SwingWorker<List<CrabOptimizer.Result>,Void>() {
            protected List<CrabOptimizer.Result> doInBackground(){return CrabOptimizer.rank(gear,lv,goal,allow,active,scenario);}
            protected void done() {
                if(search!=this)return;
                search=null;optimize.setEnabled(levels!=null && !candidates.isEmpty());
                try {
                    var ranked=get();
                    best=ranked.isEmpty()?null:ranked.get(0);
                    if(best==null){recommendation.setText("No supported weapon with an eligible stance and levels.");renderView();return;}
                    StringBuilder b=new StringBuilder();
                    b.append(scenario).append("\n").append(best.style).append("\n").append(rate(best.xp)).append(" XP/hr; ").append(String.format(Locale.US,"%.2f DPS",best.dps)).append("\n");
                    for(var item:best.gear)b.append(item.entry.name).append("\n");
                    if(ranked.size()>1) {
                        b.append("\nOther supported weapons:\n");
                        for(int i=1;i<ranked.size();i++) {
                            var r=ranked.get(i);
                            b.append(r.gear.get(0).entry.name).append(": ").append(rate(r.xp)).append(" XP/hr\n");
                        }
                    }
                    recommendation.setText(b.toString());recommendation.setCaretPosition(0);
                    clearUpgrades();renderView();
                    baselineStyle.setSelectedItem(best.style.stance);baseline.setValue(best.dps);refreshMethods();
                    if(budgetWanted)budgetRefresh.restart();
                }catch(CancellationException ignored){}catch(Exception ex){recommendation.setText("Unable to calculate this set.");}
            }
        };
        search.execute();
    }
    private void runUpgrades() {
        if(best==null)return;
        budgetWanted=false;budgetRefresh.stop();
        clearUpgrades();
        if(budgetLimit==0){purchases.setText("Owned / Free: "+rate(best.xp)+" XP/hr. No purchases considered.");return;}
        if(quotes.isEmpty()){fetchPrices();purchases.setText("Read cached prices, then retry single-item upgrades.");return;}
        var owned=budgetCandidates();var ownedIds=Set.copyOf(snapshot.owned());var priced=quotes;var lv=levels;
        var goal=(Skill)skill.getSelectedItem();boolean allow=shared.isSelected();double active=number(uptime)/100;
        var scenario=(CrabOptimizer.Boost)boost.getSelectedItem();long limit=budgetLimit;
        var baselineResult=best;boolean xpKnown=!live.isSelected()||liveXp!=null;
        long left=xpKnown?remaining(integer(current),integer(target)):0;
        findUpgrades.setEnabled(false);findSets.setEnabled(false);purchases.setText("Comparing eligible purchases...");
        upgradeSearch=new SwingWorker<List<UpgradePlanner.Option>,Void>() {
            protected List<UpgradePlanner.Option> doInBackground(){
                return UpgradePlanner.purchases(owned,ownedIds,priced,lv,goal,allow,active,scenario,limit,baselineResult);
            }
            protected void done(){
                if(upgradeSearch!=this)return;
                upgradeSearch=null;findUpgrades.setEnabled(true);findSets.setEnabled(true);
                try{
                    var options=get();
                    if(options.isEmpty()){purchases.setText("No supported single-item purchase improves your owned setup within this budget.");return;}
                    var fastest=options.stream().max(java.util.Comparator.comparingDouble(o->o.result.xp)).orElseThrow();
                    fastestPurchase=fastest;usePurchase.setEnabled(true);usePurchase.setVisible(true);
                    StringBuilder b=new StringBuilder((futureNotice(fastest.result).isEmpty()?"":"Future setup: unlocks needed\n")+(snapshot.bankScanned?"":"Bank not scanned: open your bank to scan automatically. Items may already be owned.\n")+"Owned baseline: "+rate(baselineResult.xp)+" XP/hr\nFastest within budget: "+fastest.quote.gear.entry.name+" (+ "+rate(fastest.gain)+" XP/hr, "+rate(fastest.quote.price)+" GP)\n\nBest XP gain per million GP:\n");
                    for(var option:options.subList(0,Math.min(5,options.size()))) {
                        b.append(option.quote.gear.entry.name).append("\n").append(rate(option.quote.price)).append(" GP; +").append(rate(option.gain)).append(" XP/hr\n").append(rate(option.xpPerMillion())).append(" XP/hr per 1m GP\n");
                        if(xpKnown)b.append(time(option.hoursSaved(left,baselineResult.xp))).append(" hours saved (at search); ").append(Double.isFinite(option.gpPerHourSaved(left,baselineResult.xp))?rate(option.gpPerHourSaved(left,baselineResult.xp)):"--").append(" GP/hr saved\n");
                    }
                    b.append("\nFastest purchase full setup:\n");
                    for(var g:fastest.result.gear)b.append(g.entry.name).append("\n");
                    purchases.setText(b.toString());purchases.setCaretPosition(0);
                }catch(CancellationException ignored){}catch(Exception ex){purchases.setText("Unable to calculate purchase options.");}
            }
        };upgradeSearch.execute();
    }
    private void runSets(){
        if(best==null)return;
        budgetRefresh.stop();budgetWanted=true;
        clearUpgrades();
        if(budgetLimit==0){purchases.setText("Owned / Free: "+rate(best.xp)+" XP/hr. No purchases considered.");return;}
        if(quotes.isEmpty()){fetchPrices();return;}
        var owned=budgetCandidates();var ids=Set.copyOf(snapshot.owned());var priced=quotes;var lv=levels;
        var goal=(Skill)skill.getSelectedItem();boolean allow=shared.isSelected();double active=number(uptime)/100;
        var scenario=(CrabOptimizer.Boost)boost.getSelectedItem();long limit=budgetLimit;
        var base=best;boolean xpKnown=!live.isSelected()||liveXp!=null;
        long left=xpKnown?remaining(integer(current),integer(target)):0;
        findSets.setEnabled(false);findUpgrades.setEnabled(false);purchases.setText("Searching full equipment combinations...");
        if(gearView==GearView.AFFORDABLE)viewStatus.setText("Calculating budget setup…");
        setSearch=new SwingWorker<BudgetOptimizer.SearchResult,Void>(){
            protected BudgetOptimizer.SearchResult doInBackground(){
                return BudgetOptimizer.detailed(owned,ids,priced,lv,goal,allow,active,scenario,limit);
            }
            protected void done(){
                if(setSearch!=this)return;
                setSearch=null;findSets.setEnabled(true);findUpgrades.setEnabled(true);
                try{
                    var results=get();
                    var plans=results.frontier;cachedWeaponPlans=results.weapons;
                    if(plans.isEmpty()){purchases.setText("No eligible supported setup.");return;}
                    var fastest=plans.get(plans.size()-1);
                    affordable=fastest.result;affordableCost=fastest.cost;affordablePurchases=fastest.purchases;
                    if(gearView==GearView.AFFORDABLE){clearSlot();renderView();}
                    if(fastest.cost==0||fastest.gain(base.xp)<=1e-7){
                        purchases.setText("No supported purchase combination improves your owned setup within this budget.");return;
                    }
                    fastestSet=fastest;usePurchase.setEnabled(true);usePurchase.setVisible(gearView!=GearView.AFFORDABLE);
                    StringBuilder b=new StringBuilder("Best full setup within budget\n");
                    b.append(futureNotice(fastest.result).isEmpty()?"":"Future setup: unlocks needed\n").append(fastest.result.style).append("\n").append(rate(fastest.result.xp)).append(" XP/hr (+").append(rate(fastest.gain(base.xp))).append(")\n");
                    b.append("Total purchase cost: ").append(rate(fastest.cost)).append(" GP\n");
                    if(xpKnown)b.append(time(hoursSaved(left,base.xp,fastest.result.xp))).append(" hours saved (at search)\n");
                    if(!snapshot.bankScanned)b.append("\nBank not scanned: open your bank to scan automatically. Items may already be owned.\n");else if(snapshot.rememberedBank)b.append("\n"+snapshot.bankLabel()+". Open your bank to refresh after changes.\n");
                    b.append("\nBuy: ");
                    for(var q:fastest.purchases)b.append("\n").append(q.gear.entry.name).append(" - ").append(rate(q.price)).append(" GP");
                    b.append("\n\nComplete setup:");
                    for(var g:fastest.result.gear)b.append("\n").append(g.entry.name);
                    var efficient=plans.stream().filter(p->p.cost>0&&p.gain(base.xp)>1e-7)
                        .max(java.util.Comparator.comparingDouble(p->p.gain(base.xp)*1_000_000.0/p.cost));
                    efficient.ifPresent(p->{
                        b.append("\n\nBest XP gain per 1m GP:\n").append(rate(p.gain(base.xp)*1_000_000.0/p.cost)).append(" XP/hr per 1m\n")
                            .append(rate(p.cost)).append(" GP; +").append(rate(p.gain(base.xp))).append(" XP/hr");
                        for(var q:p.purchases)b.append("\n").append(q.gear.entry.name).append(" - ").append(rate(q.price)).append(" GP");
                    });
                    b.append("\n\n").append(plans.size()).append(" cost/rate trade-offs found. Estimates use cached prices.");
                    purchases.setText(b.toString());purchases.setCaretPosition(0);
                }catch(CancellationException ignored){}catch(java.util.concurrent.ExecutionException ex){
                    if(gearView==GearView.AFFORDABLE)renderView();
                    if(ex.getCause() instanceof IllegalStateException)purchases.setText(ex.getCause().getMessage()+" Try single-item upgrades instead.");
                    else purchases.setText("Unable to calculate full setups.");
                }catch(Exception ex){purchases.setText("Unable to calculate full setups.");}
                finally{restoreBudgetSlot();}
            }
        };setSearch.execute();
    }
    void updateAccess(Map<TrainingMethods.Method,TrainingMethods.Access> next) {
        access=Map.copyOf(next);refreshMethods();
    }
    private void refreshMethods(){
        var goal=(Skill)skill.getSelectedItem();
        var stance=best==null?(Stance)baselineStyle.getSelectedItem():best.style.stance;
        double dps=best==null?number(baseline):best.dps;
        Long left=(!live.isSelected()||liveXp!=null)?remaining(integer(current),integer(target)):null;
        var m=TrainingMethods.Method.GEM;
        double xp=m.rate(goal,stance,dps,integer(uptime));
        var state=access.getOrDefault(m,TrainingMethods.Access.UNKNOWN);
        String heading=best==null?"Manual current DPS scenario":"Best owned gear scenario";
        methodResults.setText(heading+"\n"+m.label+" - "+state+"\n"+rate(xp)+" XP/hr; "+time(left==null?Double.NaN:hours(left,xp))+" hrs");
        methodResults.setCaretPosition(0);
        methodGuide.setText(m.location+"\nAccess: "+state+" ("+m.requirement+")\nSupplies: "+m.supplies+"\n"+m.steps);
        methodGuide.setCaretPosition(0);
    }
    private void row(String label, JComponent field) {
        field.setName(label);
        JPanel p = new JPanel();p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        JLabel caption=new JLabel(label);caption.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(caption);p.add(field);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE,caption.getPreferredSize().height+field.getPreferredSize().height+4));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(p);
    }
    void resetSession() {
        budgetWanted=gearView==GearView.AFFORDABLE;pricesPending=false;pendingSlot=null;budgetRestoreSlot=null;budgetRefresh.stop();eligibility=Map.of();questLocks=Map.of();futureOwned=List.of();allQuotes=List.of();wornNames=Map.of();updateCatalogAudit(List.of());
        updateAvailablePrayer(CrabOptimizer.Boost.NONE);updateXp(null);updateEquipment(List.of(),null,"Log in to scan equipment.");updateAccess(TrainingMethods.unknownAccess());
        baseline.setValue(0.0);alternative.setValue(0.0);netGp.setValue(0L);
        if(live.isSelected())current.setValue(0);
    }
    void updateXp(int[] xp) {
        liveXp = xp == null ? null : xp.clone();
        refresh();
    }
    private int integer(JSpinner s) { return ((Number)s.getValue()).intValue(); }
    private double number(JSpinner s) { return ((Number)s.getValue()).doubleValue(); }
    private String rate(double n) { return String.format(Locale.US, "%,.0f", n); }
    private String time(double n) { return Double.isFinite(n) ? String.format(Locale.US, "%.1f", n) : "--"; }
    private void refresh() {
        Skill selected = (Skill)skill.getSelectedItem();
        boolean available = !live.isSelected() || liveXp != null;
        current.setEnabled(!live.isSelected());
        if (live.isSelected() && liveXp != null) current.setValue(liveXp[selected.ordinal()]);
        status.setText(!live.isSelected() ? "Manual XP" : available ? "Live XP" : "Log in or use manual XP");
        double a = xpPerHour(selected, (Stance)baselineStyle.getSelectedItem(), number(baseline), 0.875, number(uptime)/100);
        double b = xpPerHour(selected, (Stance)alternativeStyle.getSelectedItem(), number(alternative), 0.875, number(uptime)/100);
        baseRate.setText(rate(a)); altRate.setText(rate(b));refreshMethods();refreshGearTime();
        if (!available) {
            for (JLabel l : new JLabel[]{xpLeft,baseTime,altTime,savings,efficiency}) l.setText("--");
            return;
        }
        long left = remaining(integer(current), integer(target));
        double saved = hoursSaved(left, a, b);
        xpLeft.setText(rate(left)); baseTime.setText(time(hours(left,a))); altTime.setText(time(hours(left,b)));
        savings.setText(time(saved)); efficiency.setText(Double.isFinite(gpPerHourSaved(((Number)netGp.getValue()).longValue(),saved)) ? rate(gpPerHourSaved(((Number)netGp.getValue()).longValue(),saved)) : "--");
    }
}
