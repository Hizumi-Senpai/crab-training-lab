package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.TrainingMath.*;

import com.bestdps.data.GearSlot;
import com.keida.ctl.BudgetOptimizer.*;
import com.keida.ctl.CrabOptimizer.*;
import com.keida.ctl.Dashboard.View;
import com.keida.ctl.GearCatalog.*;
import com.keida.ctl.SavedState.Preferences;
import com.keida.ctl.SlotAlternatives.Option;
import com.keida.ctl.UpgradePlanner.Quote;
import com.keida.ctl.WholeKitWinners.MeleeKit;
import java.awt.*;
import java.awt.event.HierarchyEvent;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.Timer;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.*;
import net.runelite.client.util.LinkBrowser;

/** The whole sidebar. It does the melee styles itself and leaves the gear part to OtherStylePanel for Ranged and Magic. */
class TrainingPanel extends PluginPanel
{
	private final Dashboard dash = new Dashboard();
	private final JSpinner target = dash.level;
	private String shownMode = "Strength/0";
	private final JPanel meleePanel = new JPanel(),
		settings = new JPanel(),
		tools = new JPanel();
	private final OtherStylePanel otherStyle;
	private final JComboBox<Skill> skill = new JComboBox<>(Skill.values());
	private final JComboBox<String> defenceMethod = new JComboBox<>(new String[] { "Melee", "Ranged", "Magic" });
	private final JSpinner uptime = new JSpinner(new SpinnerNumberModel(90, 0, 100, 1));
	private int[] liveXp;
	private List<Gear> candidates = List.of(),
		scanned = List.of();
	/** Shown while the rest of a newly pinned kit is worked out. */
	private Result pinPreview;
	private Levels levels;
	private EquipmentSnapshot snapshot = EquipmentSnapshot.empty();
	private List<Quote> quotes = List.of();
	private final JButton forgetBank = new JButton("Forget saved bank");
	private Runnable forgetBankAction = () -> {};
	private Consumer<Preferences> preferencesSink = p -> {};
	private boolean restoringPreferences;
	private String lastPreferences = "";
	private Runnable potionChosen = () -> {};
	private final JCheckBox potion = new JCheckBox("Super combat");
	private final JCheckBox prayer = new JCheckBox("Best available prayer");
	private Boost availablePrayer = Boost.NONE;
	private final RecentXpRate session = new RecentXpRate();
	private final Timer sessionTimer = new Timer(1000, e -> refreshSession());
	private final JSpinner dharokHp = new JSpinner(new SpinnerNumberModel(0, 0, 99, 1));
	private final JSpinner soulStacks = new JSpinner(new SpinnerNumberModel(5, 0, 5, 1));
	private TrainingUpkeep.Prices supplyPrices;
	private final KitCosts<MeleeKit> meleeCosts = new KitCosts<>("Melee", Text.of("bounded-whole-kit"), this::compareMeleeEconomics);
	private JComponent stacksRow, dharokRow;
	private final JComboBox<String> potionType = new JComboBox<>(new String[] { "Divine super combat", "Regular super combat" });
	private final SearchWorkerSlot<SearchResult> setSearch = new SearchWorkerSlot<>();
	private List<Plan> cachedWeaponPlans;
	private final JLabel equipmentStatus = new JLabel("Log in to scan equipment.");
	private final JLabel unsupportedWarning = new JLabel();
	private final Timer sourceNoticeTimer = new Timer(6500, e ->
	{
		equipmentStatus.setVisible(false);
		revalidate();
	});
	private String wornWarning = "";
	private final JButton reportIssue = new JButton("Report unsupported gear");
	private Map<Integer, String> wornNames = Map.of();
	private final JComboBox<Boost> boost = new JComboBox<>(Boost.values());
	/** Finished searches of every style. Kept when the user changes style or settings. */
	private final ResultCache results = new ResultCache();
	private final Preload preload = new Preload(results, this::isShowing, this::usefulSearches, this::showPreloaded);
	private boolean pricesAsked;
	private final SearchWorkerSlot<SearchResult> search = new SearchWorkerSlot<>();
	private Result best;
	/** Whether the owned gear has been searched. Without a weapon there's still no best kit, but there is a budget. */
	private boolean ownedKnown;
	private Slot budgetRestoreSlot;
	private Result displayed, affordable;
	private long affordableCost;
	private List<Quote> affordablePurchases = List.of();
	private Map<Integer, String> eligibility = Map.of(),
		questLocks = Map.of();
	private List<Gear> futureOwned = List.of();
	private List<Quote> allQuotes = List.of();
	/** Why there is no kit to show. */
	private String problem = "";
	private boolean futureChanged;
	private final JCheckBox questGear = new JCheckBox("Include quest-locked gear");
	private final Timer autoSearch = new Timer(250, e -> runSearch());
	private final JCheckBox optimizeWeaponKit = new JCheckBox("Optimize full weapon setup", true);

	private Slot inspectedSlot;
	private Option selectedSwap;
	private Result selectedSwapBase;
	private final Runnable requestPrices;
	private final Timer budgetRefresh = new Timer(450, e -> refreshBudgetPreview());
	private boolean budgetWanted, pricesPending;
	private Slot pendingSlot;
	private final EquipmentGrid equipmentGrid;
	private final ItemList itemList;
	private final GearView gear;
	private final SearchWorkerSlot<List<Option>> slotSearch = new SearchWorkerSlot<>();

	// Building the sidebar

	TrainingPanel()
	{
		this(() -> {}, null);
	}

	TrainingPanel(Runnable priceScan, ItemManager images)
	{
		requestPrices = priceScan;
		otherStyle = new OtherStylePanel(images, results, preload::refresh, dash);
		for (var part : new JComponent[] { otherStyle, otherStyle.options, otherStyle.tools })
		{
			part.setVisible(false);
		}
		autoSearch.setRepeats(false);
		budgetRefresh.setRepeats(false);
		addHierarchyListener(e ->
		{
			if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0)
			{
				preload.refresh();
			}
		});
		equipmentGrid = new EquipmentGrid("Gear slot ", images, slot -> inspectSlot(Slot.valueOf(slot.name())));
		itemList = new ItemList("slot", images, this::wornView, optimizeWeaponKit);
		gear = new GearView("Gear", equipmentGrid, itemList, () ->
		{
			leavePreview();
			renderView();
		});
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		var header = new JPanel(new BorderLayout());
		header.add(Ui.label("Crab Training Lab", Dashboard.GOLD), BorderLayout.WEST);
		header.add(new JLabel(new ImageIcon(getClass().getResource("icon.png"))), BorderLayout.EAST);
		Ui.height(header, 26);
		add(header);
		skill.setName("Skill");
		skill.setSelectedItem(Skill.STRENGTH);
		defenceMethod.setName("Defence method");
		defenceMethod.setVisible(false);
		defenceMethod.setToolTipText("Train Defence with melee, Ranged (longrange) or Magic (defensive casting)");
		defenceMethod.addActionListener(e ->
		{
			switchMode();
			refreshGearTime();
		});
		var choice = new JPanel(new BorderLayout(4, 0));
		choice.add(skill, BorderLayout.CENTER);
		choice.add(defenceMethod, BorderLayout.EAST);
		Ui.height(choice, 28);
		add(choice);
		add(Box.createVerticalStrut(6));
		add(dash);
		dash.viewChanged = () ->
		{
			if (otherMode())
			{
				otherStyle.schedule();
				savePreferences();
			}
			else
			{
				selectView();
			}
		};
		dash.pins.changed = this::pinsChanged;
		dash.pins.missing = (style, id) -> style.equals("melee") ? missing(id) : otherStyle.missing(id);
		dash.supplies.changed = this::savePreferences;
		dash.budgetChanged = () ->
		{
			if (otherMode())
			{
				otherStyle.schedule();
				savePreferences();
			}
			else
			{
				budgetChanged();
			}
		};

		Ui.column(meleePanel);
		Ui.column(settings);
		Ui.column(tools);
		buildGear();
		buildSettings();
		addAll(tools, dash.supplies.breakdown, meleeCosts.button, meleeCosts.results, otherStyle.tools);
		add(meleePanel);
		add(otherStyle);
		add(Box.createVerticalStrut(6));
		add(dash.supplies);
		add(Box.createVerticalStrut(6));
		add(Ui.section("Settings", settings));
		add(settings);
		add(Ui.section("Costs", tools));
		add(tools);

		skill.addActionListener(e ->
		{
			clearSample();
			switchMode();
			refreshGearTime();
		});
		boost.addActionListener(e ->
		{
			invalidateSearch();
			scheduleOwned();
		});
		uptime.addChangeListener(e ->
		{
			invalidateSearch();
			scheduleOwned();
			refreshGearTime();
		});
		target.addChangeListener(e -> refreshGearTime());
		for (var spinner : new JSpinner[] { target, uptime })
		{
			spinner.addChangeListener(e -> savePreferences());
		}
		optimizeWeaponKit.addItemListener(e -> savePreferences());
		boost.addActionListener(e -> savePreferences());
		skill.addActionListener(e -> savePreferences());
		Ui.alignLeft(this);
		refreshGearTime();
	}

	/** Notices, the equipment, what it changes, and alternatives for a selected slot. */
	private void buildGear()
	{
		equipmentStatus.setName("Equipment status");
		sourceNoticeTimer.setRepeats(false);
		unsupportedWarning.setName("Unsupported worn warning");
		unsupportedWarning.setForeground(EquipmentGrid.LOCKED);
		unsupportedWarning.setVisible(false);
		reportIssue.setName("Report unsupported gear");
		reportIssue.setVisible(false);
		reportIssue.setToolTipText(Text.of("open-github-issue"));
		reportIssue.addActionListener(e -> LinkBrowser.browse("https://github.com/Hizumi-Senpai/crab-training-lab/issues"));
		optimizeWeaponKit.setName("Optimize full weapon setup");
		optimizeWeaponKit.setVisible(false);
		optimizeWeaponKit.setToolTipText(Text.of("compare-each-weapon"));
		optimizeWeaponKit.addActionListener(e -> inspectSlot(Slot.WEAPON, false));
		addAll(meleePanel, equipmentStatus, unsupportedWarning, reportIssue, gear);
	}

	private static void addAll(JPanel into, Component... parts)
	{
		for (var part : parts)
		{
			into.add(part);
		}
	}

	private void buildSettings()
	{
		questGear.setName("Include quest-locked gear");
		questGear.setToolTipText(Text.of("include-hypothetical-quest"));
		questGear.addActionListener(e ->
		{
			quotes = filteredQuotes(allQuotes, questGear.isSelected());
			if (questGear.isSelected())
			{
				dash.show(View.AFFORDABLE);
			}
			otherStyle.setFuture(questGear.isSelected());
			if (!otherMode())
			{
				forgetUpgrades();
				renderView();
				if (budgetView())
				{
					scheduleBudget();
				}
			}
			savePreferences();
		});
		potion.setName("Super combat toggle");
		prayer.setName("Best prayer toggle");
		potion.setToolTipText(Text.of("peak-5-15"));
		prayer.setToolTipText(Text.of("uses-strongest-supported"));
		potion.addActionListener(e ->
		{
			applyAvailableBoost();
			refreshSettings();
			savePreferences();
		});
		prayer.addActionListener(e ->
		{
			applyAvailableBoost();
			savePreferences();
		});
		potionType.setName("Upkeep potion type");
		potionType.setToolTipText(Text.of("potion-kind"));
		Ui.height(potionType, 26);
		potionType.addActionListener(e ->
		{
			meleeCosts.clear();
			refreshUpkeep();
			potionChosen.run();
		});
		uptime.setToolTipText(Text.of("fighting-time"));
		soulStacks.setToolTipText(Text.of("hypothetical-sustained-stacks"));
		soulStacks.addChangeListener(e -> assume(GearCatalog.withSoulreaperStacks(levels, Ui.integer(soulStacks))));
		dharokHp.setToolTipText(Text.of("hypothetical-sustained-hp"));
		dharokHp.addChangeListener(e -> assume(GearCatalog.withDharokHp(levels, Ui.integer(dharokHp))));
		forgetBank.setName("Forget saved bank");
		forgetBank.setToolTipText(Text.of("forget-bank"));
		forgetBank.setVisible(false);
		forgetBank.addActionListener(e -> forgetBankAction.run());
		stacksRow = Ui.row("Soulreaper stacks", soulStacks);
		dharokRow = Ui.row("Dharok's: Hitpoints (0 = full)", dharokHp);
		for (var later : new JComponent[] { potionType, stacksRow, dharokRow })
		{
			later.setVisible(false);
		}
		addAll(
			settings,
			potion,
			potionType,
			prayer,
			otherStyle.options,
			stacksRow,
			dharokRow,
			questGear,
			Ui.row("Time spent fighting (%)", uptime),
			forgetBank
		);
	}

	private void assume(Levels lv)
	{
		if (levels == null)
		{
			return;
		}
		levels = lv;
		invalidateSearch();
		scheduleOwned();
	}

	/** Options that only matter to one weapon are out of the way until that weapon is shown, or the option was changed. */
	private void refreshSettings()
	{
		var kit = otherMode() ? null : shown();
		var weapon = kit == null ? null : kit.gear.get(0).entry;
		potionType.setVisible(!otherMode() && potion.isSelected());
		// While a search runs there is no kit, and nothing should jump around.
		if (otherMode() || weapon != null)
		{
			stacksRow.setVisible((weapon != null && GearCatalog.soulreaper(weapon)) || (!otherMode() && Ui.integer(soulStacks) != 5));
			dharokRow.setVisible((weapon != null && GearCatalog.dharok(weapon)) || (!otherMode() && Ui.integer(dharokHp) != 0));
		}
	}

	// Loading and saving choices

	void restorePreferences(Preferences prefs)
	{
		restoringPreferences = true;
		try
		{
			skill.setSelectedItem(prefs.skill);
			target.setValue(prefs.target);
			uptime.setValue(prefs.uptime);
			potion.setSelected(prefs.boost.potion);
			prayer.setSelected(prefs.boost.prayer());
			applyAvailableBoost();
			dash.budget(prefs.budget);
			optimizeWeaponKit.setSelected(prefs.fullKit);
			questGear.setSelected(prefs.questGear);
			otherStyle.setFuture(prefs.questGear);
			quotes = filteredQuotes(allQuotes, questGear.isSelected());
			dash.show(View.valueOf(prefs.view));
			dash.supplies.choose(prefs.bring);
			budgetWanted = budgetView();
			invalidateSearch();
			scheduleOwned();
			refreshGearTime();
			refreshSettings();
			lastPreferences = prefs.encode();
		}
		finally
		{
			restoringPreferences = false;
		}
	}

	void setPreferencesSink(Consumer<Preferences> sink)
	{
		preferencesSink = sink;
	}

	private void savePreferences()
	{
		if (restoringPreferences)
		{
			return;
		}
		var prefs = preferences();
		String encoded = prefs.encode();
		if (!encoded.equals(lastPreferences))
		{
			lastPreferences = encoded;
			preferencesSink.accept(prefs);
		}
	}

	Preferences preferences()
	{
		return new SavedState.Preferences(
			goal(),
			Ui.integer(target),
			Ui.integer(uptime),
			(prayer.isSelected() ? Boost.PIETY : Boost.NONE).withPotion(potion.isSelected()),
			dash.budget,
			dash.view.name(),
			optimizeWeaponKit.isSelected(),
			dash.supplies.choice(),
			questGear.isSelected()
		);
	}

	/** Pins from an earlier session, and where to keep them. */
	void rememberPins(String saved, Consumer<String> save)
	{
		dash.pins.restore(saved);
		dash.pins.save = save;
	}

	/** Potions and prayer of every style from an earlier session, and where to keep them. */
	void rememberBoosts(String saved, Consumer<String> save)
	{
		if (saved != null && saved.matches("[0-7]{4}[01]"))
		{
			otherStyle.choices(saved);
			potionType.setSelectedIndex(saved.charAt(4) - '0');
		}
		Runnable keep = () -> save.accept(otherStyle.choices() + potionType.getSelectedIndex());
		otherStyle.chosen = keep;
		potionChosen = keep;
	}

	void setForgetBankAction(Runnable action)
	{
		forgetBankAction = action;
	}

	// News from the game

	void updateXp(int[] xp)
	{
		liveXp = xp == null ? null : xp.clone();
		if (liveXp == null)
		{
			clearSample();
		}
		else if (liveXp.length > goal().ordinal())
		{
			session.sample(liveXp[goal().ordinal()], System.nanoTime());
			if (session.started() && !sessionTimer.isRunning())
			{
				sessionTimer.start();
			}
			else if (!session.started())
			{
				sessionTimer.stop();
			}
		}
		refreshGearTime();
	}

	void updateOtherStyles(
		Levels lv,
		EquipmentSnapshot snap,
		Map<Integer, Long> prices,
		int prayer,
		boolean rigour,
		boolean augury,
		boolean deadeye,
		boolean vigour
	)
	{
		preload.refresh();
		otherStyle.prayerState(prayer, rigour, augury, deadeye, vigour);
		otherStyle.snapshot(lv, snap, prices);
	}

	void updateAvailablePrayer(Boost available)
	{
		if (availablePrayer == available)
		{
			return;
		}
		availablePrayer = available;
		applyAvailableBoost();
	}

	private void applyAvailableBoost()
	{
		prayer.setText(availablePrayer == Boost.NONE ? "Prayer (none unlocked)" : availablePrayer.label);
		prayer.setToolTipText("Best available melee prayer: " + availablePrayer.label + "; assumes sustained prayer points.");
		var next = (prayer.isSelected() ? availablePrayer : Boost.NONE).withPotion(potion.isSelected());
		if (boost.getSelectedItem() != next)
		{
			boost.setSelectedItem(next);
		}
	}

	void character(String key)
	{
		otherStyle.character(key);
	}

	void updateStored(Map<Integer, Long> stored)
	{
		snapshot = snapshot.withStored(stored);
		otherStyle.updateStored(stored);
		refreshGearTime();
	}

	void updateSupplyPrices(TrainingUpkeep.Prices prices)
	{
		if (supplyPrices == null || !supplyPrices.same(prices))
		{
			meleeCosts.clear();
		}
		supplyPrices = prices;
		refreshUpkeep();
		meleeCosts.show(!otherMode() && !wornView() && displayed != null && supplyPrices != null);
	}

	void updateWornNames(Map<Integer, String> names)
	{
		wornNames = Map.copyOf(names);
	}

	void updateEligibility(Map<Integer, String> reasons)
	{
		eligibility = Map.copyOf(reasons);
	}

	void updateFutureGear(Map<Integer, String> locks, List<Gear> gear)
	{
		futureChanged = !questLocks.equals(locks) || !MeleeQuery.gear(futureOwned).equals(MeleeQuery.gear(gear));
		questLocks = Map.copyOf(locks);
		futureOwned = List.copyOf(gear);
	}

	void updateEquipment(List<Gear> gear, Levels lv)
	{
		updateEquipment(gear, lv, false, EquipmentSnapshot.empty(), List.of());
	}

	void updateEquipment(List<Gear> gear, Levels lv, boolean pricesRead, EquipmentSnapshot snap, List<Quote> prices)
	{
		lv = GearCatalog.withSoulreaperStacks(GearCatalog.withDharokHp(lv, Ui.integer(dharokHp)), Ui.integer(soulStacks));
		lv = dash.pins.apply(lv, "melee");
		allQuotes = List.copyOf(prices);
		dash.pins.owned(snap.owned());
		scanned = List.copyOf(gear);
		gear = withPins(gear);
		prices = filteredQuotes(prices, questGear.isSelected());
		boolean same = Levels.same(levels, lv) && MeleeQuery.gear(candidates).equals(MeleeQuery.gear(gear));
		boolean wornChanged =
			!snapshot.worn.equals(snap.worn) ||
			!snapshot.wornSlots.equals(snap.wornSlots) ||
			snapshot.ammo != snap.ammo ||
			snapshot.neutralAmmo != snap.neutralAmmo;
		boolean restoreChanged = PrayerSupply.inventoryBoost(snapshot.inventory) != PrayerSupply.inventoryBoost(snap.inventory);
		boolean bankUpdated =
			snap.bankScanned && (!snapshot.bankScanned || snapshot.bankTimestamp != snap.bankTimestamp || snapshot.rememberedBank != snap.rememberedBank);
		boolean ownershipChanged = !knownOwned(snapshot).equals(knownOwned(snap));
		boolean bankRestoredFresh = snapshot.rememberedBank && !snap.rememberedBank && snap.bankScanned;
		boolean priceChanged =
			futureChanged ||
			!MeleeQuery.prices(quotes).equals(MeleeQuery.prices(prices)) ||
			snapshot.bankScanned != snap.bankScanned ||
			!knownOwned(snapshot).equals(knownOwned(snap));
		candidates = List.copyOf(gear);
		levels = lv;
		snapshot = snap;
		quotes = List.copyOf(prices);
		futureChanged = false;
		forgetBank.setVisible(snap.bankScanned);
		if (otherMode())
		{
			pricesPending &= !pricesRead;
			return;
		}
		if (restoreChanged)
		{
			meleeCosts.clear();
		}
		refreshUpkeep();
		updateSourceNotice(lv, snap, pricesRead, bankUpdated, ownershipChanged, priceChanged);
		updateWornWarning();
		if (!same)
		{
			invalidateSearch();
			scheduleOwned();
		}
		else if (priceChanged)
		{
			forgetUpgrades();
			renderView();
		}
		else if (wornChanged && wornView())
		{
			clearSlot();
			renderView();
		}
		else if (bankRestoredFresh)
		{
			if (selectedSwap == null)
			{
				renderView();
			}
			else
			{
				previewSwap(selectedSwap, selectedSwapBase);
			}
		}
		boolean priceResponse = pricesRead || (pricesPending && !allQuotes.isEmpty());
		if (priceResponse)
		{
			pricesPending = false;
			var slot = pendingSlot;
			pendingSlot = null;
			if (slot != null && displayed != null)
			{
				inspectSlot(slot, false);
			}
			if (budgetWanted && !quotes.isEmpty())
			{
				refreshBudgetSoon();
			}
			else if (budgetWanted && quotes.isEmpty())
			{
				problem(Text.of("no-cached-eligible"));
			}
		}
		if (priceChanged && budgetWanted && !quotes.isEmpty())
		{
			refreshBudgetSoon();
		}
	}

	private static Set<Integer> knownOwned(EquipmentSnapshot snapshot)
	{
		var ids = new HashSet<>(snapshot.owned());
		ids.retainAll(GearCatalog.ITEMS.keySet());
		return ids;
	}

	private void updateSourceNotice(
		Levels lv,
		EquipmentSnapshot snap,
		boolean pricesRead,
		boolean bankUpdated,
		boolean ownershipChanged,
		boolean priceChanged
	)
	{
		equipmentStatus.setToolTipText(snap.bankLabel());
		if (lv == null || !snap.bankScanned)
		{
			sourceNoticeTimer.stop();
			equipmentStatus.setText(
				lv == null ? "Log in to scan equipment." : "<html>Open your bank to scan it.<br>If it's already open, open it again.</html>"
			);
			equipmentStatus.setVisible(true);
			return;
		}
		String notice = bankUpdated
			? snap.rememberedBank
				? "Saved bank restored"
				: "Bank updated"
			: ownershipChanged
				? "Equipment updated"
				: priceChanged && pricesRead
					? "GE prices updated"
					: null;
		if (notice != null)
		{
			equipmentStatus.setText(notice);
			equipmentStatus.setVisible(true);
			sourceNoticeTimer.restart();
		}
	}

	private void updateWornWarning()
	{
		var missing = new TreeSet<Integer>(snapshot.modeledWorn());
		for (var g : candidates)
		{
			missing.remove(g.entry.id);
		}
		for (var g : futureOwned)
		{
			missing.remove(g.entry.id);
		}
		String items = missing
			.stream()
			.map(id -> wornNames.containsKey(id) ? wornNames.get(id) + " (" + id + ")" : Integer.toString(id))
			.collect(Collectors.joining(", "));
		String warning = missing.isEmpty() ? "" : "Unsupported worn gear: " + items + ". Please report to Crab Training Lab on GitHub.";
		if (!warning.equals(wornWarning))
		{
			wornWarning = warning;
			unsupportedWarning.setText("<html>" + warning.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</html>");
		}
		unsupportedWarning.setVisible(!missing.isEmpty());
		reportIssue.setVisible(!missing.isEmpty());
		unsupportedWarning.setToolTipText(warning);
	}

	// What the player chooses

	private void switchMode()
	{
		boolean other = otherMode(),
			defence = goal() == Skill.DEFENCE;
		boolean range = goal() == Skill.RANGED || (defence && defenceMethod.getSelectedIndex() == 1);
		// Each style starts free, so that the slider shows its upgrades from the beginning.
		String mode = goal() + "/" + defenceMethod.getSelectedIndex();
		if (!mode.equals(shownMode))
		{
			dash.budget(0);
		}
		shownMode = mode;
		defenceMethod.setVisible(defence);
		dash.upgrades(null);
		pinPreview = null;
		if (!other)
		{
			dash.pins.style("melee");
		}
		meleePanel.setVisible(!other);
		for (var part : new JComponent[] { potion, prayer, meleeCosts.results })
		{
			part.setVisible(!other);
		}
		if (other)
		{
			meleeCosts.button.setVisible(false);
		}
		refreshSettings();
		otherStyle.setVisible(other);
		otherStyle.options.setVisible(other);
		otherStyle.tools.setVisible(other);
		cancelSearch();
		if (other)
		{
			equipmentGrid.stopHints();
			otherStyle.setFuture(questGear.isSelected());
			otherStyle.mode(range, defence);
		}
		else
		{
			otherStyle.cancel();
			updateWornWarning();
			invalidateSearch();
			scheduleOwned();
		}
		preload.refresh();
		revalidate();
	}

	private boolean otherMode()
	{
		return (
			skill.getSelectedItem() == Skill.RANGED ||
			skill.getSelectedItem() == Skill.MAGIC ||
			(skill.getSelectedItem() == Skill.DEFENCE && defenceMethod.getSelectedIndex() != 0)
		);
	}

	private void selectView()
	{
		budgetRestoreSlot = null;
		pendingSlot = null;
		clearSlot();
		renderView();
		if (budgetView() && affordable == null)
		{
			budgetWanted = true;
			refreshBudgetPreview();
		}
		savePreferences();
	}

	private boolean budgetView()
	{
		return dash.view == View.AFFORDABLE;
	}

	private boolean ownedView()
	{
		return dash.view == View.OWNED;
	}

	private boolean wornView()
	{
		return dash.view == View.WORN;
	}

	private void pinsChanged()
	{
		levels = dash.pins.apply(levels, "melee");
		candidates = List.copyOf(withPins(scanned));
		if (otherMode())
		{
			otherStyle.schedule();
		}
		else
		{
			invalidateSearch();
			scheduleOwned();
		}
	}

	/** Pinned items take part in every search as if they were owned. */
	private List<Gear> withPins(List<Gear> gear)
	{
		var ids = dash.pins.with(Set.of(), "melee");
		var out = new ArrayList<>(gear);
		for (var g : gear)
		{
			ids.remove(g.entry.id);
		}
		for (var g : futureOwned)
		{
			if (ids.remove(g.entry.id))
			{
				out.add(g);
			}
		}
		for (var q : allQuotes)
		{
			if (ids.remove(q.gear.entry.id))
			{
				out.add(q.gear);
			}
		}
		for (int id : ids)
		{
			if (SlotAlternatives.reward(id) != null)
			{
				out.add(SlotAlternatives.reward(id));
			}
		}
		return out;
	}

	private Skill goal()
	{
		return (Skill) skill.getSelectedItem();
	}

	private Boost scenario()
	{
		return (Boost) boost.getSelectedItem();
	}

	private double uptime()
	{
		return Ui.number(uptime) / 100;
	}

	// Finding the best gear

	private void scheduleOwned()
	{
		preload.refresh();
		if (otherMode() || levels == null)
		{
			return;
		}
		if (results.lookup(ownedQuery(goal()), 0) != null)
		{
			runSearch();
		}
		else
		{
			autoSearch.restart();
		}
	}

	private void invalidateSearch()
	{
		if (otherMode())
		{
			cancelSearch();
			best = null;
			displayed = null;
			return;
		}
		cancelSearch();
		ownedKnown = false;
		best = null;
		displayed = null;
		showGear(null, List.of(), false);
		dash.estimate(null, " ");
		clearUpgrades();
		renderView();
	}

	void cancelSearch()
	{
		autoSearch.stop();
		budgetRefresh.stop();
		search.cancel();
		setSearch.cancel();
		clearSlot();
	}

	private void runSearch()
	{
		if (otherMode())
		{
			return;
		}
		cancelSearch();
		ownedKnown = false;
		best = null;
		clearUpgrades();
		if (wornView())
		{
			renderView();
		}
		else if (pinPreview == null)
		{
			displayed = null;
			showGear(null, List.of(), false);
			dash.estimate(null, "Calculating…");
		}
		if (levels == null)
		{
			return;
		}
		var query = ownedQuery(goal());
		var known = results.lookup(query, 0);
		if (known != null)
		{
			showOwned(known);
			return;
		}
		search.start(
			() -> query.calculate(0),
			() -> {},
			found ->
			{
				results.remember(query, found);
				showOwned(found);
			},
			ex -> problem("Unable to calculate this setup.")
		);
	}

	private MeleeQuery ownedQuery(Skill goal)
	{
		return CrabOptimizer.ownedQuery(candidates, levels, goal, true, scenario());
	}

	private Set<Integer> searchOwned()
	{
		return dash.pins.with(knownOwned(snapshot), "melee");
	}

	private void showOwned(SearchResult found)
	{
		var ranked = CrabOptimizer.rank(found, levels, goal(), uptime(), scenario());
		best = ranked.isEmpty() ? null : ranked.get(0);
		ownedKnown = true;
		forgetUpgrades();
		renderView();
		showUpgrades();
		if (budgetWanted)
		{
			refreshBudgetSoon();
		}
	}

	private void problem(String text)
	{
		problem = text;
		renderView();
	}

	/** What's one click away, nearest first: this style, the same with the quest option changed, then the others. */
	private List<ResultCache.Query<?>> usefulSearches()
	{
		var out = new ArrayList<ResultCache.Query<?>>();
		if (levels == null)
		{
			return out;
		}
		if (allQuotes.isEmpty() && !pricesAsked)
		{
			pricesAsked = true;
			fetchPrices();
		}
		boolean quest = questGear.isSelected();
		for (boolean option : new boolean[] { quest, !quest })
		{
			addSearches(out, goal(), otherMode(), option);
		}
		for (boolean option : new boolean[] { quest, !quest })
		{
			for (var other : Skill.values())
			{
				if (other != goal())
				{
					addSearches(out, other, other == Skill.RANGED || other == Skill.MAGIC, option);
				}
			}
		}
		return out;
	}

	private void addSearches(List<ResultCache.Query<?>> out, Skill goal, boolean style, boolean quest)
	{
		if (style)
		{
			out.addAll(
				otherStyle.searches(goal == Skill.RANGED || (goal == Skill.DEFENCE && defenceMethod.getSelectedIndex() == 1), goal == Skill.DEFENCE, quest)
			);
		}
		else
		{
			out.add(ownedQuery(goal));
			if (!allQuotes.isEmpty())
			{
				out.add(budgetQuery(goal, quest));
			}
		}
	}

	boolean preloading()
	{
		return preload.active();
	}

	int preloaded()
	{
		return results.size();
	}

	private void showPreloaded()
	{
		if (otherMode())
		{
			otherStyle.showPreloaded();
			return;
		}
		showUpgrades();
		if (search.active() || autoSearch.isRunning())
		{
			if (results.lookup(ownedQuery(goal()), 0) != null)
			{
				autoSearch.stop();
				runSearch();
			}
		}
		else if (budgetWanted && (setSearch.active() || budgetRefresh.isRunning()))
		{
			if (results.lookup(budgetQuery(goal(), questGear.isSelected()), dash.budget) != null)
			{
				setSearch.cancel();
				refreshBudgetSoon();
			}
		}
	}

	// Upgrades for a budget

	private void budgetChanged()
	{
		if (inspectedSlot != null)
		{
			budgetRestoreSlot = inspectedSlot;
		}
		else if (pendingSlot != null)
		{
			budgetRestoreSlot = pendingSlot;
		}
		// Budget edits select the affordable setup so the visible grid updates.
		dash.show(View.AFFORDABLE);
		forgetUpgrades();
		scheduleBudget();
		savePreferences();
	}

	private void scheduleBudget()
	{
		meleeCosts.clear();
		budgetWanted = true;
		preload.refresh();
		refreshBudgetSoon();
		showUpgrades();
	}

	private void showUpgrades()
	{
		if (!otherMode() && levels != null)
		{
			dash.upgrades(results.lookup(budgetQuery(goal(), questGear.isSelected()), Long.MAX_VALUE));
		}
	}

	private final Map<List<?>, MeleeQuery> queries = new HashMap<>();

	private MeleeQuery budgetQuery(Skill goal, boolean quest)
	{
		// Comparing whole shops takes longer than drawing the answer, so recent queries are kept.
		if (queries.size() > 12)
		{
			queries.clear();
		}
		return queries.computeIfAbsent(List.of(goal, quest, uptime(), scenario(), levels, candidates, futureOwned, allQuotes, questLocks, searchOwned()), k ->
			new MeleeQuery(budgetCandidates(quest), searchOwned(), filteredQuotes(allQuotes, quest), levels, goal, true, uptime(), scenario(), true)
		);
	}

	private List<Quote> filteredQuotes(List<Quote> prices, boolean quest)
	{
		return prices
			.stream()
			.filter(q -> q.actionable() && (quest || !questLocks.containsKey(q.gear.entry.id)))
			.collect(Collectors.toList());
	}

	private List<Gear> budgetCandidates(boolean quest)
	{
		if (!quest)
		{
			return candidates;
		}
		var out = new ArrayList<>(candidates);
		out.addAll(futureOwned);
		return List.copyOf(out);
	}

	private List<Gear> budgetCandidates()
	{
		return budgetCandidates(questGear.isSelected());
	}

	/** At once when the answer is known; otherwise wait until the slider rests. */
	private void refreshBudgetSoon()
	{
		if (ownedKnown && (dash.budget == 0 || (!quotes.isEmpty() && results.lookup(budgetQuery(goal(), questGear.isSelected()), dash.budget) != null)))
		{
			budgetRefresh.stop();
			refreshBudgetPreview();
		}
		else
		{
			if (budgetView() && affordable == null)
			{
				renderView();
			}
			budgetRefresh.restart();
		}
	}

	private void refreshBudgetPreview()
	{
		if (otherMode())
		{
			return;
		}
		if (!ownedKnown || !budgetWanted)
		{
			return;
		}
		if (dash.budget == 0)
		{
			renderView();
			restoreBudgetSlot();
			return;
		}
		if (quotes.isEmpty())
		{
			fetchPrices();
			return;
		}
		if (!setSearch.active())
		{
			runSets();
		}
	}

	private void fetchPrices()
	{
		if (levels == null || pricesPending)
		{
			return;
		}
		pricesPending = true;
		requestPrices.run();
	}

	private void runSets()
	{
		if (!ownedKnown)
		{
			return;
		}
		budgetRefresh.stop();
		budgetWanted = true;
		forgetUpgrades();
		if (dash.budget == 0 || quotes.isEmpty())
		{
			renderView();
			if (dash.budget != 0)
			{
				fetchPrices();
			}
			return;
		}
		long limit = dash.budget;
		var query = budgetQuery(goal(), questGear.isSelected());
		var known = results.lookup(query, limit);
		if (known != null)
		{
			showSets(known.at(limit));
			restoreBudgetSlot();
			return;
		}
		renderView();
		setSearch.start(
			() -> query.calculate(limit),
			() -> {},
			found ->
			{
				results.remember(query, found);
				showSets(found);
				restoreBudgetSlot();
			},
			ex ->
			{
				problem(ex instanceof IllegalStateException ? ex.getMessage() : "Unable to calculate this setup.");
				restoreBudgetSlot();
			}
		);
	}

	private void showSets(SearchResult found)
	{
		cachedWeaponPlans = found.weapons;
		if (found.frontier.isEmpty())
		{
			problem("No setup fits this budget.");
			return;
		}
		var fastest = found.frontier.get(found.frontier.size() - 1);
		affordable = fastest.result;
		affordableCost = fastest.cost;
		affordablePurchases = fastest.purchases;
		if (budgetView())
		{
			clearSlot();
			renderView();
		}
	}

	private void restoreBudgetSlot()
	{
		var slot = budgetRestoreSlot;
		budgetRestoreSlot = null;
		if (slot != null && displayed != null)
		{
			inspectSlot(slot, false);
		}
	}

	private void forgetUpgrades()
	{
		setSearch.cancel();
		clearSlot();
		problem = "";
		affordable = null;
		affordableCost = 0;
		affordablePurchases = List.of();
		cachedWeaponPlans = null;
	}

	private void clearUpgrades()
	{
		boolean wasPreview = selectedSwap != null;
		forgetUpgrades();
		if (budgetView() || wasPreview)
		{
			renderView();
		}
	}

	// Showing the gear

	private void renderView()
	{
		Result next = null;
		String message = "";
		boolean freeOnly = ownedView() || dash.budget == 0;
		String reason = ownedKnown && best == null && freeOnly ? "You have no weapon that trains this skill yet." : problem;
		if (wornView())
		{
			if (levels != null && snapshot.missingMeleeFuel() == 0)
			{
				next = UpgradePlanner.worn(candidates, snapshot.modeledWorn(), levels, goal(), true, uptime(), scenario()).orElse(null);
			}
			message =
				snapshot.missingMeleeFuel() != 0
					? "Scorch requires " + ITEMS.get(snapshot.missingMeleeFuel()).gear.getName() + " in the ammo slot."
					: next == null
						? Text.of("equipped-gear-shown")
						: "Worn · best eligible stance" +
							(snapshot.neutralAmmo && snapshot.ammo != 0
								? GearCatalog.fuel(next.gear.get(0).entry) != 0
									? " · tar checked"
									: " · ammo excluded"
								: "");
		}
		else if (ownedView())
		{
			next = best;
			message = next == null && !reason.isEmpty() ? reason : snapshot.bankScanned ? "Best owned" : "Owned · worn/inventory only";
		}
		else
		{
			next = dash.budget == 0 ? best : affordable;
			message = next != null ? "Best within budget" : !reason.isEmpty() ? reason : quotes.isEmpty() ? "Reading GE prices…" : "Calculating budget setup…";
			if (!snapshot.bankScanned)
			{
				message += " · bank not scanned";
			}
		}
		if (next != null || wornView())
		{
			pinPreview = null;
		}
		else if (pinPreview != null)
		{
			next = pinPreview;
			message = "Working out the rest of the kit…";
		}
		if (next == null && best == null && levels != null && !wornView() && !dash.pins.isEmpty() && !search.active() && !autoSearch.isRunning())
		{
			message = Text.of("pins-block");
		}
		displayed = next;
		showGear(next, budgetView() ? affordablePurchases : List.of(), wornView());
		refreshMeleeHints(next);
		gear.clear();
		if (next != null)
		{
			message = "<b>" + next.style.name + "</b> · " + message;
			attention(next, budgetView() ? affordablePurchases.size() : 0);
		}
		gear.status(message + (next == null ? "" : assumptions(next)));
		showEstimated(next);
		refreshSettings();
		refreshGearTime();
	}

	/** Fill the gear picture. worn also shows equipped items that the estimate leaves out. */
	private void showGear(Result kit, List<Quote> purchases, boolean worn)
	{
		if (kit == null)
		{
			equipmentGrid.stopHints();
		}
		for (var slot : Slot.values())
		{
			var target = EquipmentGrid.slot(slot);
			var g =
				kit == null
					? null
					: kit.gear
							.stream()
							.filter(x -> x.entry.slot == slot)
							.findFirst()
							.orElse(null);
			int extra = worn ? snapshot.wornSlots.getOrDefault(slot, 0) : 0;
			if (extra != 0 && (kit == null || kit.gear.stream().noneMatch(x -> x.entry.id == extra)))
			{
				equipmentGrid.show(target, extra, EquipmentGrid.UNKNOWN, false, false, "Equipped item " + extra + " (not modeled in this estimate)");
				continue;
			}
			boolean blocked = kit != null && slot == Slot.SHIELD && kit.gear.get(0).entry.twoHanded;
			if (g == null)
			{
				equipmentGrid.show(
					target,
					0,
					EquipmentGrid.QUIET,
					false,
					kit != null && !blocked,
					blocked ? "Two-handed weapon" : slot.name() + " — inspect alternatives"
				);
				continue;
			}
			int id = g.entry.id;
			boolean pinned = id == Pins.at(levels, slot);
			String source = GearExplanation.source(id, snapshot, purchases);
			boolean locked =
				questLocks.containsKey(id) ||
				(levels != null && !levels.permits(g.entry)) ||
				(pinned && source.startsWith("Unknown") && SlotAlternatives.reward(id) != null);
			boolean buy = source.startsWith("Purchase") || (pinned && source.startsWith("Unknown"));
			equipmentGrid.show(
				target,
				id,
				locked ? EquipmentGrid.LOCKED : buy ? EquipmentGrid.PURCHASE : EquipmentGrid.QUIET,
				pinned,
				!blocked,
				GearExplanation.tooltip(g.entry, snapshot, purchases, levels, questLocks)
			);
		}
		if (worn && snapshot.ammo > 0)
		{
			equipmentGrid.show(
				GearSlot.AMMO,
				snapshot.ammo,
				EquipmentGrid.QUIET,
				false,
				false,
				snapshot.ammo == 20235 ? Text.of("ancient-blessing-1") : "Equipped ammunition; not part of melee optimization"
			);
		}
		else
		{
			equipmentGrid.hide(GearSlot.AMMO);
		}
	}

	/** What the estimate takes for granted about this kit. */
	private String assumptions(Result kit)
	{
		var weapon = kit.gear.get(0).entry;
		return (
			(kit.style.stance == Stance.CONTROLLED ? "<br>" + Text.of("split-xp") : "") +
			(GearCatalog.dharok(weapon) ? "<br>Dharok assumed HP: " + GearCatalog.dharokHp(levels) + "/" + levels.hp : "") +
			(GearCatalog.soulreaper(weapon) ? "<br>Soulreaper: " + GearCatalog.soulreaperStacks(levels) + " stacks assumed." : "") +
			(GearCatalog.chargedObligator(weapon) && !kit.style.name.equals("Smash") ? Text.of("charged-thrust-2") : "")
		);
	}

	private void attention(Result kit, int buy)
	{
		for (var g : kit.gear)
		{
			if (
				g.entry.id == Pins.at(levels, g.entry.slot) &&
				!wornView() &&
				!knownOwned(snapshot).contains(g.entry.id) &&
				SlotAlternatives.reward(g.entry.id) == null
			)
			{
				buy++;
			}
		}
		int locked = (int) kit.gear
			.stream()
			.filter(
				g ->
					questLocks.containsKey(g.entry.id) ||
					(levels != null && !levels.permits(g.entry)) ||
					(SlotAlternatives.reward(g.entry.id) != null && !knownOwned(snapshot).contains(g.entry.id))
			)
			.count();
		gear.attention(buy, locked);
	}

	private void refreshMeleeHints(Result kit)
	{
		if (kit == null || levels == null || otherMode())
		{
			equipmentGrid.stopHints();
			return;
		}
		var goal = goal();
		double active = uptime();
		var scenario = scenario();
		var available = budgetView() ? budgetCandidates() : candidates;
		long limit = budgetView() ? dash.budget : 0;
		var better = new EnumMap<GearSlot, String>(GearSlot.class);
		for (var slot : List.of(Slot.CAPE, Slot.NECK, Slot.HANDS))
		{
			if (Pins.at(levels, slot) != 0 && !wornView())
			{
				continue;
			}
			var choices = withCapeRewards(
				SlotAlternatives.compare(
					kit,
					slot,
					available,
					snapshot.owned(),
					quotes,
					levels,
					goal,
					true,
					active,
					scenario,
					limit,
					budgetView() && limit > 0
				),
				kit,
				slot,
				snapshot.owned(),
				levels,
				goal,
				true,
				active,
				scenario
			);
			if (choices.stream().anyMatch(o -> Math.round(o.result.xp) > Math.round(kit.xp * (o.reward ? OtherStyleOptimizer.WORTH_EARNING : 1))))
			{
				better.put(EquipmentGrid.slot(slot), "More XP available");
			}
		}
		equipmentGrid.hints(
			kit.gear
				.stream()
				.map(g -> "" + g.entry.id)
				.collect(Collectors.joining(",")) + kit.xp,
			better
		);
	}

	private void showEstimated(Result result)
	{
		meleeCosts.show(!otherMode() && !wornView() && result != null && supplyPrices != null);
		if (!otherMode())
		{
			dash.statsTip(null);
		}
		if (!otherMode())
		{
			dash.estimate(result == null ? null : result.xp, result == null ? " " : Dashboard.stats(result.maxHit, result.accuracy, result.dps));
		}
	}

	private String futureNotice(Result result)
	{
		return result != null && result.gear.stream().anyMatch(g -> questLocks.containsKey(g.entry.id) || (levels != null && !levels.permits(g.entry)))
			? Text.of("future-setup-unlocks")
			: "";
	}

	// Clicking a slot

	private void inspectSlot(Slot slot)
	{
		budgetRestoreSlot = null;
		if (inspectedSlot == slot && selectedSwap == null)
		{
			clearSlot();
			renderView();
			return;
		}
		inspectSlot(slot, true);
	}

	private void inspectSlot(Slot slot, boolean allowPriceRequest)
	{
		if (displayed == null || levels == null)
		{
			return;
		}
		clearSlot();
		renderView();
		if (allowPriceRequest && dash.budget > 0 && quotes.isEmpty())
		{
			pendingSlot = slot;
			fetchPrices();
		}
		var base = displayed;
		var owned = budgetCandidates();
		var ids = snapshot.owned();
		var priced = quotes;
		var lv = levels;
		var goal = goal();
		double active = uptime();
		var scenario = scenario();
		long limit = dash.budget;
		boolean full = slot == Slot.WEAPON && optimizeWeaponKit.isSelected();
		var cached = cachedWeaponPlans;
		boolean futureLevels = budgetView() && limit > 0;
		optimizeWeaponKit.setVisible(slot == Slot.WEAPON);
		inspectedSlot = slot;
		itemList.open(
			slot.name() + " alternatives",
			GearExplanation.selected(base, slot, snapshot, budgetView() ? affordablePurchases : List.of()).replace("\n", "<br>") +
				"<br>" +
				(full ? "Each weapon gets its own optimized kit." : "Compare one slot; other pieces stay fixed.")
		);
		itemList.message("Comparing…");
		slotSearch.start(
			() ->
				full
					? cached != null
						? SlotAlternatives.fromWeaponPlans(base, cached)
						: SlotAlternatives.optimizedWeapons(base, owned, ids, priced, lv, goal, true, active, scenario, limit, futureLevels)
					: withCapeRewards(
							SlotAlternatives.compare(base, slot, owned, ids, priced, lv, goal, true, active, scenario, limit, futureLevels),
							base,
							slot,
							ids,
							lv,
							goal,
							true,
							active,
							scenario
						),
			() -> {},
			options -> showItems(options, base, slot),
			ex -> itemList.message(full ? Text.of("full-kit-search") : "Unable to compare slot.")
		);
	}

	private static List<Option> withCapeRewards(
		List<Option> options,
		Result base,
		Slot slot,
		Set<Integer> ids,
		Levels lv,
		Skill goal,
		boolean shared,
		double active,
		Boost boost
	)
	{
		if (slot != Slot.CAPE)
		{
			return options;
		}
		var out = new ArrayList<>(options);
		out.addAll(SlotAlternatives.capeRewards(base, ids, lv, goal, shared, active, boost));
		out.sort(
			Comparator.comparingDouble((Option o) -> o.result.xp)
				.reversed()
				.thenComparingLong(o -> o.cost)
		);
		return List.copyOf(out);
	}

	private static final String LOCKED_TEXT = "<font color=#d98585>",
		PRICE_TEXT = "<font color=#d5a64b>";

	private void showItems(List<Option> options, Result base, Slot slot)
	{
		var rows = new ArrayList<ItemList.Row>();
		double now = running(base);
		for (var o : options)
		{
			var e = o.item.entry;
			boolean craft = o.purchases.stream().anyMatch(q -> q.assembly);
			var about = new StringBuilder(
				o.reward
					? LOCKED_TEXT + "Not owned · " + rewardFrom(e.id) + "</font>"
					: o.cost > 0
						? PRICE_TEXT + rate(o.cost) + " GP" + (o.fullSetup ? " total" : "") + "</font>"
						: craft
							? PRICE_TEXT + "Craft · 0 GP</font>"
							: "Owned"
			);
			if (!futureNotice(o.result).isEmpty())
			{
				about.append("<br>" + LOCKED_TEXT + "Not usable yet</font>");
			}
			about
				.append("<br>Str ")
				.append(GearExplanation.signed(o.item.str))
				.append(" · ")
				.append(o.result.style.damage)
				.append(" ")
				.append(GearExplanation.signed(o.item.attack(o.result.style.damage)));
			if (GearCatalog.soulreaper(e))
			{
				about.append("<br>").append(GearCatalog.soulreaperStacks(levels)).append(" stacks assumed");
			}
			if (GearCatalog.chargedObligator(e))
			{
				about.append("<br>Thrust uses charges; Smash is free");
			}
			if (GearCatalog.chargedScythe(e))
			{
				about.append("<br>Uses charges");
			}
			double running = running(o.result);
			String change = Upkeep.compare(now, running, o.result.xp, false);
			if (!change.isEmpty())
			{
				about.append("<br>").append(change);
			}
			rows.add(
				new ItemList.Row(
					e.id,
					e.name,
					o.result.xp - base.xp,
					Upkeep.cheaper(now, running),
					about.toString(),
					"Click for a quick look with only this item changed",
					() -> use(o, base),
					() -> previewSwap(o, base)
				)
			);
		}
		var worn = base.gear
			.stream()
			.map(g -> g.entry.name)
			.collect(Collectors.toSet());
		var locked = allQuotes
			.stream()
			.filter(
				q ->
					q.actionable() &&
					q.gear.entry.slot == slot &&
					!worn.contains(q.gear.entry.name) &&
					(!levels.permits(q.gear.entry) || questLocks.containsKey(q.gear.entry.id))
			)
			.sorted(
				Comparator.comparingInt((Quote q) -> q.gear.str)
					.reversed()
					.thenComparingLong(q -> q.price)
			)
			.map(q ->
				new ItemList.Locked(
					q.gear.entry.name,
					missingFor(q.gear.entry) + "<br>" + rate(q.price) + " GP",
					q.price > dash.budget || (questLocks.containsKey(q.gear.entry.id) && !questGear.isSelected())
				)
			)
			.collect(Collectors.toList());
		String hint = quotes.isEmpty()
			? "Read GE prices for purchase alternatives."
			: dash.budget == 0
				? "Owned / Free selected."
				: slot == Slot.WEAPON && optimizeWeaponKit.isSelected()
					? "Full kits within total GP budget."
					: "Swap price only; not a full-set budget.";
		itemList.show(
			rows,
			locked,
			query -> unlisted(slot, query),
			snapshot.bankScanned ? new String[] { hint } : new String[] { hint, "Bank ownership not confirmed." }
		);
	}

	private String missingFor(GearCatalog.Entry e)
	{
		String levelsMissing = String.join(", ", GearExplanation.missingLevels(e, levels)),
			quest = questLocks.getOrDefault(e.id, "");
		if (levelsMissing.contains(quest))
		{
			return levelsMissing;
		}
		return levelsMissing + (levelsMissing.isEmpty() ? "" : "; ") + quest;
	}

	/** Why items that match a search aren't in the list. */
	private List<ItemList.Locked> unlisted(Slot slot, String query)
	{
		var out = new ArrayList<ItemList.Locked>();
		for (var e : GearCatalog.ITEMS.values())
		{
			if (e.slot == slot && e.name.toLowerCase(Locale.ROOT).contains(query))
			{
				out.add(
					new ItemList.Locked(
						e.name,
						!levels.permits(e) || questLocks.containsKey(e.id)
							? "Requires " + missingFor(e)
							: quotes.stream().anyMatch(q -> q.gear.entry.id == e.id && q.price > dash.budget)
								? "Above current budget"
								: slot == Slot.WEAPON && e.styles.stream().noneMatch(st -> st.stance.share(goal()) > 0)
									? "No eligible training stance"
									: eligibility.getOrDefault(e.id, "No eligible priced or owned candidate; or dominated equivalent."),
						true
					)
				);
			}
		}
		return out;
	}

	/** Pin an item. The worn view only shows what is worn, so there it is a preview. */
	private void use(Option option, Result base)
	{
		if (wornView())
		{
			previewSwap(option, base);
			return;
		}
		pinPreview = option.result;
		dash.pins.pin(option.item.entry.slot, option.item.entry.id);
	}

	private void previewSwap(Option option, Result base)
	{
		selectedSwap = option;
		selectedSwapBase = base;
		var previewPurchases = previewPurchases(option);
		gear.previewing(true);
		showGear(option.result, previewPurchases, false);
		if (option.reward)
		{
			equipmentGrid.tip(
				EquipmentGrid.slot(option.item.entry.slot),
				option.item.entry.name + " · Unowned reward · " + rewardFrom(option.item.entry.id),
				EquipmentGrid.LOCKED
			);
		}
		refreshMeleeHints(option.result);
		showEstimated(option.result);
		gear.status(
			futureNotice(option.result) +
				"Preview · " +
				(option.fullSetup ? "full kit" : "single swap") +
				"<br>" +
				(option.reward ? "Unowned reward · unlock needed" : rate(option.cost) + " GP " + (option.fullSetup ? "total" : "swap")) +
				assumptions(option.result)
		);
		refreshGearTime();
		revalidate();
		repaint();
	}

	private static String rewardFrom(int id)
	{
		return id == 21295 ? "Complete the Inferno" : "Complete the Fight Caves";
	}

	private String missing(int id)
	{
		return SlotAlternatives.reward(id) != null
			? " · " + rewardFrom(id)
			: allQuotes
					.stream()
					.filter(q -> q.gear.entry.id == id)
					.map(q -> " · " + BudgetScale.compact(q.price) + " not counted")
					.findFirst()
					.orElse("");
	}

	private void clearSlot()
	{
		meleeCosts.clear();
		slotSearch.cancel();
		inspectedSlot = null;
		leavePreview();
		itemList.close();
	}

	private void leavePreview()
	{
		selectedSwap = null;
		selectedSwapBase = null;
		gear.previewing(false);
	}

	// Time to the goal and what it costs

	private void refreshGearTime()
	{
		if (otherMode())
		{
			otherStyle.goal(Ui.integer(target), xp(), uptime());
			refreshSession();
			return;
		}
		boolean known = xpKnown();
		var visible = shown();
		dash.target(xp(), Ui.integer(target), visible == null ? Double.NaN : visible.xp);
		refreshComparison(visible, known);
		refreshSession();
		refreshUpkeep();
	}

	/** The kit on screen: a previewed swap, or the suggestion itself. */
	private Result shown()
	{
		return selectedSwap == null ? displayed : selectedSwap.result;
	}

	private boolean xpKnown()
	{
		return liveXp != null;
	}

	/** In the skill being trained, or -1. */
	private int xp()
	{
		return liveXp != null && liveXp.length > goal().ordinal() ? liveXp[goal().ordinal()] : -1;
	}

	/** Your real rate, with the session behind it. */
	private void refreshSession()
	{
		long now = System.nanoTime();
		boolean started = session.started();
		double actual = session.recent(now),
			average = session.average(now);
		String value = !started ? "—" : session.seconds(now) < RecentXpRate.WARMUP_SECONDS ? "Measuring…" : rate(actual) + " XP/hr";
		String detail = Text.of("recent-selected-skill");
		if (started)
		{
			detail +=
				"<br>Session: " +
				rate(session.gained()) +
				" XP · " +
				(long) session.seconds(now) / 60 +
				"m " +
				((long) session.seconds(now) % 60) +
				"s<br>Session average: " +
				(Double.isFinite(average) ? rate(average) + " XP/hr" : "Measuring…");
		}
		var kit = shown();
		dash.actual(actual, otherMode() ? otherStyle.estimate() : kit == null ? Double.NaN : kit.xp, xp(), Ui.integer(target), value, detail + "</html>");
	}

	private void clearSample()
	{
		sessionTimer.stop();
		session.clear();
		if (liveXp != null && liveXp.length > goal().ordinal())
		{
			session.sample(liveXp[goal().ordinal()], System.nanoTime());
		}
		refreshSession();
	}

	private void refreshComparison(Result visible, boolean known)
	{
		long cost = selectedSwap != null ? TrainingComparison.totalCost(previewPurchases(selectedSwap)) : budgetView() && dash.budget != 0 ? affordableCost : 0;
		if (best == null || visible == null || (selectedSwap == null && ownedView() && cost == 0 && Math.abs(visible.xp - best.xp) < 1e-7))
		{
			gear.noComparison();
			return;
		}
		var buys = selectedSwap != null ? previewPurchases(selectedSwap) : budgetView() ? affordablePurchases : List.<Quote>of();
		gear.compare(
			best.xp,
			visible.xp,
			cost,
			known ? remaining(xp(), Ui.integer(target)) : -1,
			(selectedSwap != null && selectedSwap.reward ? "Reward acquisition excluded<br>" : "") +
				(cost > dash.budget ? "Preview exceeds budget<br>" : "") +
				(cost == 0 ? "" : !snapshot.bankScanned ? "Bank ownership unconfirmed<br>" : snapshot.rememberedBank ? "Based on your saved bank<br>" : ""),
			"<br>" +
				snapshot.bankLabel() +
				buys
					.stream()
					.map(q -> "<br>" + q.gear.entry.name + ": " + rate(q.price) + " GP")
					.collect(Collectors.joining())
		);
	}

	private List<Quote> previewPurchases(Option option)
	{
		return option.fullSetup ? option.purchases : TrainingComparison.swapPurchases(option, budgetView() ? affordablePurchases : List.of());
	}

	private String rate(double n)
	{
		return String.format(Locale.US, "%,.0f", n);
	}

	private void refreshUpkeep()
	{
		if (otherMode())
		{
			return;
		}
		var kit = shown();
		var upkeep = upkeep(kit);
		var projection =
			upkeep == null || levels == null || xp() < 0 || !futureNotice(kit).isEmpty()
				? null
				: LevelProjection.melee(
						kit,
						xp(),
						Ui.integer(target),
						levels,
						goal(),
						uptime(),
						scenario(),
						supplyPrices,
						potionCost(supplyPrices) + upkeep.prayer()
					);
		dash.upkeep(upkeep, kit == null ? Double.NaN : kit.xp, projection, snapshot::carriedCount);
	}

	/** One every five minutes. */
	private static final double COMBAT_DOSES = 12;

	private Upkeep upkeep(Result kit)
	{
		if (kit == null || supplyPrices == null)
		{
			return null;
		}
		double active = uptime();
		return new Upkeep(
			TrainingResources.melee(kit, active, potion.isSelected(), divine(), COMBAT_DOSES),
			potionCost(supplyPrices) + TrainingUpkeep.melee(kit, supplyPrices, active),
			supplyPrices.weaponPrices(),
			levels == null ? 0 : levels.get("prayer"),
			PrayerSustain.meleeDrain(scenario()),
			kit.gear
				.stream()
				.mapToInt(g -> g.prayer)
				.sum() + blessing(kit),
			restoreBoost(kit)
		);
	}

	private boolean divine()
	{
		return potionType.getSelectedIndex() == 0;
	}

	private double potionCost(TrainingUpkeep.Prices p)
	{
		return potion.isSelected() ? TrainingUpkeep.doses(divine() ? p.divine : p.superCombat, COMBAT_DOSES) : 0;
	}

	private int blessing(Result kit)
	{
		return GearCatalog.fuel(kit.gear.get(0).entry) != 0
			? 0
			: blessingPrayer(wornView() && selectedSwap == null ? snapshot.ammo : bestBlessing(snapshot.owned(), 0));
	}

	private boolean restoreBoost(Result kit)
	{
		return PrayerSupply.inventoryBoost(snapshot.inventory) || kit.gear.stream().anyMatch(g -> PrayerSupply.equippedBoost(g.entry.id));
	}

	private double running(Result kit)
	{
		var u = upkeep(kit);
		return u == null ? Double.NaN : u.total();
	}

	private void compareMeleeEconomics()
	{
		if (otherMode() || wornView() || displayed == null || levels == null || supplyPrices == null)
		{
			return;
		}
		final var lv = levels;
		final var goal = goal();
		final var scenario = scenario();
		final double active = uptime();
		final boolean buying = budgetView();
		final long limit = buying ? dash.budget : 0;
		final var owned = buying ? budgetCandidates() : candidates;
		final var ids = dash.pins.with(snapshot.owned(), "melee");
		final var priced = buying ? quotes : List.<Quote>of();
		final var p = supplyPrices;
		final var base = displayed;
		final boolean restoreBoost = PrayerSupply.inventoryBoost(snapshot.inventory);
		final double fixed = potionCost(p);
		meleeCosts.compare(
			() -> WholeKitWinners.melee(owned, ids, priced, lv, goal, true, active, scenario, limit, buying && limit > 0, p, fixed, true, restoreBoost),
			". Try a smaller budget.",
			scenario.prayer(),
			(title, kit) ->
			{
				var plan = kit.plan;
				var weapon = plan.result.gear.get(0);
				meleeCosts.add(title, weapon.entry.name, plan.result.xp, plan.result.style.name, kit.upkeep, "", plan.cost, kit.prayerMinutes, () ->
					previewSwap(new Option(weapon, plan.cost, plan.result, true, plan.purchases), base)
				);
			}
		);
	}

	// Logging out and closing

	void resetSession()
	{
		preload.stop();
		results.clear();
		pricesAsked = false;
		pinPreview = null;
		scanned = List.of();
		cancelSearch();
		levels = null;
		candidates = List.of();
		ownedKnown = false;
		best = null;
		displayed = null;
		clearUpgrades();
		showGear(null, List.of(), false);
		otherStyle.snapshot(null, EquipmentSnapshot.empty(), Map.of());
		clearSample();
		supplyPrices = null;
		refreshUpkeep();
		budgetWanted = budgetView();
		pricesPending = false;
		pendingSlot = null;
		budgetRestoreSlot = null;
		budgetRefresh.stop();
		eligibility = Map.of();
		questLocks = Map.of();
		futureOwned = List.of();
		allQuotes = List.of();
		wornNames = Map.of();
		updateAvailablePrayer(Boost.NONE);
		updateXp(null);
		updateEquipment(List.of(), null);
	}

	void dispose()
	{
		equipmentGrid.stopHints();
		otherStyle.cancel();
		preload.stop();
		sourceNoticeTimer.stop();
		clearSample();
		cancelSearch();
	}
}
