package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleAcquisition.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import com.keida.ctl.GearCatalog.Levels;
import com.keida.ctl.OtherStyleOptimizer.Item;
import com.keida.ctl.StyleScoring.Plan;
import com.keida.ctl.TrainingEconomics.Order;
import com.keida.ctl.WholeKitWinners.StyleKit;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.function.*;
import java.util.stream.Collectors;
import javax.swing.*;
import net.runelite.client.game.ItemManager;

/** The gear part of the sidebar for Ranged and Magic. */
final class OtherStylePanel extends JPanel
{
	private final Dashboard dash;
	/** Shown in the sidebar's Settings and Costs sections. */
	final JPanel options = new JPanel(),
		tools = new JPanel();
	private boolean future;
	/** Shown while the rest of a newly pinned kit is worked out. */
	private Plan pinPreview;
	private final ItemList itemList;
	private final GearView gear;
	private final JCheckBox economicWeaponOnly = new JCheckBox("Only with this weapon");
	private final KitCosts<StyleKit> costs = new KitCosts<>("Style", Text.of("exact-bounded-comparison"), this::compareEconomics, economicWeaponOnly);
	private WornEvaluator worn;
	private String failure;
	private Plan basePlan;
	private List<Plan> inspectionPlans = List.of();
	private final JComboBox<Order> alternativeOrder = new JComboBox<>(Order.values());
	private final JComboBox<String> quiverRecovery = new JComboBox<>(new String[] { "None", "Accumulator", "Assembler" });
	private final JCheckBox skillCapeVorkath = new JCheckBox("Skill cape with Vorkath head");
	private final JSpinner chinDistance = new JSpinner(new SpinnerNumberModel(1, 1, 7, 1));
	private final JSpinner crystalHits = new JSpinner(new SpinnerNumberModel(-1, -1, 1500, 1));
	private JComponent quiverRow, chinRow, crystalRow;
	private final JCheckBox godSara = new JCheckBox("Saradomin Strike unlocked"),
		godGuthix = new JCheckBox("Claws of Guthix unlocked"),
		godZam = new JCheckBox("Flames of Zamorak unlocked"),
		godCharge = new JCheckBox("Keep Charge up");
	private final JCheckBox atlatlBoost = new JCheckBox("Divine super combat too");
	private final JCheckBox potion = new JCheckBox("Divine ranging"),
		prayer = new JCheckBox("Best available prayer");
	private final EquipmentGrid grid;
	private final JComboBox<String> magicSpells = new JComboBox<>();
	private boolean editingSpells, dartInspect;
	private final javax.swing.Timer debounce = new javax.swing.Timer(300, e -> request(true));
	private final ResultCache cache;
	private final Runnable inputsChanged;
	/** Potion, prayer and Strength potion ticks of each style, kept while another is shown. */
	private final Map<List<Boolean>, boolean[]> scenarios = new HashMap<>();
	private List<?> active = List.of();
	private final SearchWorkerSlot<Runnable> worker = new SearchWorkerSlot<>();
	private Levels levels;
	private EquipmentSnapshot snapshot = EquipmentSnapshot.empty();
	private Map<Integer, Long> prices = Map.of();
	private boolean range = true,
		defensive,
		rigour,
		augury,
		deadeye,
		vigour;
	private int prayerLevel,
		goal = 99,
		xp = -1;
	private String character;
	/** Runs when the player ticks a potion or prayer. */
	Runnable chosen = () -> {};
	private double uptime = .9;
	private Plan displayed, ownedBest;
	private List<Plan> plans = List.of();
	private GearSlot selectedSlot;
	private final JComboBox<String> supplies = new JComboBox<>();
	private final List<Integer> ammoOptions = new ArrayList<>();
	private boolean editingSupplies;
	private int selectedAmmo;
	private Integer manualBlessing;
	private Spell selectedSpell;

	// Building it

	/** On its own, with its own top section. */
	OtherStylePanel(ItemManager images)
	{
		this(images, new ResultCache(), () -> {}, new Dashboard());
		add(dash, 0);
		add(options);
		add(tools);
		dash.viewChanged = dash.budgetChanged = dash.pins.changed = this::schedule;
		dash.pins.missing = (style, id) -> missing(id);
		dash.pins.style(style());
	}

	OtherStylePanel(ItemManager images, ResultCache cache, Runnable inputsChanged, Dashboard dash)
	{
		this.dash = dash;
		Ui.column(options);
		Ui.column(tools);
		this.cache = cache;
		this.inputsChanged = inputsChanged;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setAlignmentX(Component.LEFT_ALIGNMENT);
		debounce.setRepeats(false);
		potion.setName("Style potion");
		prayer.setName("Style prayer");
		options.add(potion);
		options.add(prayer);
		atlatlBoost.setName("Strength weapon boost");
		atlatlBoost.setToolTipText(Text.of("hypothetical-strength-boost"));
		options.add(atlatlBoost);
		skillCapeVorkath.addActionListener(e -> schedule());
		skillCapeVorkath.setName("Style skill cape recovery confirmation");
		skillCapeVorkath.setToolTipText(Text.of("account-wide-upgrade"));
		quiverRecovery.setToolTipText(Text.of("select-ava-upgrade"));
		quiverRecovery.addActionListener(e -> schedule());
		chinDistance.addChangeListener(e -> schedule());
		chinDistance.setToolTipText(Text.of("single-target-distance"));
		crystalHits.setToolTipText(Text.of("number-charge-consuming"));
		crystalHits.addChangeListener(e -> schedule());
		quiverRow = Ui.row("Ava's in the quiver", quiverRecovery);
		chinRow = Ui.row("Chinchompa distance", chinDistance);
		crystalRow = Ui.row("Hits taken an hour", crystalHits);
		for (var row : new JComponent[] { quiverRow, skillCapeVorkath, chinRow, crystalRow })
		{
			options.add(row);
		}
		godSara.setName("Style Saradomin confirmation");
		godGuthix.setName("Style Guthix confirmation");
		godZam.setName("Style Zamorak confirmation");
		godCharge.setName("Style Charge assumption");
		for (var check : List.of(godSara, godGuthix, godZam, godCharge))
		{
			options.add(check);
			check.addActionListener(e ->
			{
				refreshMagicSpells();
				schedule();
			});
		}
		godCharge.setToolTipText(Text.of("assume-charge-maintained"));
		magicSpells.setName("Magic spell selector");
		magicSpells.setVisible(false);
		add(magicSpells);
		magicSpells.setToolTipText(Text.of("select-standard-or"));
		magicSpells.addActionListener(e ->
		{
			if (editingSpells)
			{
				return;
			}
			int index = magicSpells.getSelectedIndex();
			if (index < 0)
			{
				return;
			}
			var spell = index == 0 ? null : Spell.values()[index - 1];
			if (spell != null && !spellAvailable(spell))
			{
				editingSpells = true;
				magicSpells.setSelectedIndex(selectedSpell == null ? 0 : selectedSpell.ordinal() + 1);
				editingSpells = false;
				magicSpells.setToolTipText(
					spell.displayName() +
						" requires " +
						spell.stats.getMagicLevel() +
						" Magic" +
						(spell.ancient() ? " and Desert Treasure I" : spell.arceuus() ? " and applicable quest unlock" : "")
				);
				return;
			}
			selectedSpell = spell;
			schedule();
		});
		for (var check : List.of(potion, prayer, atlatlBoost))
		{
			check.addActionListener(e ->
			{
				schedule();
				chosen.run();
			});
		}
		grid = new EquipmentGrid("Style gear ", images, slot ->
		{
			dartInspect = false;
			selectedSlot = selectedSlot == slot ? null : slot;
			renderSelection();
		});
		grid.darts.addActionListener(e ->
		{
			grid.seen(GearSlot.WEAPON);
			dartInspect = !dartInspect;
			selectedSlot = dartInspect ? GearSlot.WEAPON : null;
			renderSelection();
		});
		economicWeaponOnly.setName("Style economic weapon scope");
		economicWeaponOnly.setToolTipText(Text.of("keep-currently-displayed"));
		tools.add(economicWeaponOnly);
		tools.add(costs.button);
		tools.add(costs.results);
		supplies.setName("Style supply choice");
		alternativeOrder.setName("Style alternative sorting");
		alternativeOrder.setToolTipText(Text.of("sort-evaluated-single"));
		alternativeOrder.addActionListener(e -> renderSelection());
		itemList = new ItemList("Style", images, () -> view() == 0, supplies, alternativeOrder);
		gear = new GearView("Style", grid, itemList, () ->
		{
			displayed = basePlan;
			manualBlessing = null;
			render();
		});
		add(gear);
		supplies.addActionListener(e ->
		{
			if (editingSupplies)
			{
				return;
			}
			int index = supplies.getSelectedIndex();
			if (index < 0)
			{
				return;
			}
			selectedAmmo = ammoOptions.get(index);
			schedule();
		});
		var caveat = new JLabel(Text.of("supported-model-only"));
		caveat.setToolTipText(Text.of("supported-gear-spells"));
		add(caveat);
		for (var part : new JPanel[] { this, options, tools })
		{
			Ui.alignLeft(part);
		}
		render();
	}

	// Choosing a style, boosts and spells

	void mode(boolean ranged)
	{
		mode(ranged, false);
	}

	void mode(boolean ranged, boolean defence)
	{
		if (range != ranged || defensive != defence)
		{
			scenarios.put(List.of(range, defensive), scenario());
			range = ranged;
			defensive = defence;
			pinPreview = null;
			selectedSlot = null;
			dartInspect = false;
			displayed = null;
			basePlan = null;
			ownedBest = null;
			plans = List.of();
			inspectionPlans = List.of();
			selectedAmmo = 0;
			selectedSpell = null;
			scenario(scenarios.getOrDefault(List.of(range, defensive), new boolean[3]));
		}
		refreshOptions();
		potion.setText(range ? "Divine ranging" : "Divine magic");
		refreshMagicSpells();
		updatePrayerLabel();
		dash.pins.style(style());
		schedule();
	}

	private boolean[] scenario()
	{
		return new boolean[] { potion.isSelected(), prayer.isSelected(), atlatlBoost.isSelected() };
	}

	private void scenario(boolean[] on)
	{
		potion.setSelected(on[0]);
		prayer.setSelected(on[1]);
		atlatlBoost.setSelected(on[2]);
	}

	private String style()
	{
		return range ? "ranged" : "magic";
	}

	/** Options for one kind of gear are out of the way until it's owned or shown, or the option was changed. */
	private void refreshOptions()
	{
		var kit = displayed == null ? Map.<GearSlot, Item>of() : displayed.kit;
		var gear = new ArrayList<>(kit.values());
		for (int id : snapshot.owned())
		{
			if (ITEMS.containsKey(id))
			{
				gear.add(ITEMS.get(id));
			}
		}
		var weapon = kit.get(GearSlot.WEAPON);
		atlatlBoost.setVisible(range && (atlatlBoost.isSelected() || (weapon != null && weapon.atlatl())));
		quiverRow.setVisible(range && (quiverRecovery.getSelectedIndex() != 0 || gear.stream().anyMatch(OtherStyleOptimizer::quiver)));
		skillCapeVorkath.setVisible(range && (skillCapeVorkath.isSelected() || gear.stream().anyMatch(OtherStyleOptimizer::skillCapeRecovery)));
		chinRow.setVisible(range && (Ui.integer(chinDistance) != 1 || (weapon != null && weapon.chin())));
		crystalRow.setVisible(range && (Ui.integer(crystalHits) != -1 || crystalArmourPieces(kit) > 0));
		var spells = Map.of(godSara, Spell.SARADOMIN_STRIKE, godGuthix, Spell.CLAWS_OF_GUTHIX, godZam, Spell.FLAMES_OF_ZAMORAK);
		spells.forEach((check, spell) -> check.setVisible(!range && (check.isSelected() || gear.stream().anyMatch(i -> spell.godStaff(i.id)))));
		godCharge.setVisible(!range && spells.keySet().stream().anyMatch(JCheckBox::isSelected));
	}

	private void refreshMagicSpells()
	{
		magicSpells.setVisible(!range);
		if (range)
		{
			return;
		}
		var labels = new ArrayList<String>();
		labels.add("Spell: Auto");
		for (var spell : Spell.values())
		{
			labels.add(
				spell.bookLabel() +
					": " +
					spell.displayName() +
					(levels != null && StyleScoring.effectiveSpell(spell, levels).getElementalUnlockBonus() > 0 ? " +2 fragment" : "") +
					(spellAvailable(spell) ? "" : " · Locked")
			);
		}
		if (levels != null && selectedSpell != null && !spellAvailable(selectedSpell))
		{
			selectedSpell = null;
		}
		int index = selectedSpell == null ? 0 : selectedSpell.ordinal() + 1;
		boolean changed = magicSpells.getItemCount() != labels.size();
		if (!changed)
		{
			for (int i = 0; i < labels.size(); i++)
			{
				if (!labels.get(i).equals(magicSpells.getItemAt(i)))
				{
					changed = true;
					break;
				}
			}
		}
		editingSpells = true;
		if (changed)
		{
			magicSpells.setModel(new DefaultComboBoxModel<>(labels.toArray(new String[0])));
		}
		if (magicSpells.getSelectedIndex() != index)
		{
			magicSpells.setSelectedIndex(index);
		}
		editingSpells = false;
	}

	private boolean spellAvailable(Spell spell)
	{
		return levels != null && spell.unlocked(scenarioLevels());
	}

	void setFuture(boolean value)
	{
		if (future != value)
		{
			future = value;
			schedule();
		}
	}

	private int view()
	{
		return dash.view.ordinal();
	}

	private static final List<List<Boolean>> STYLES = List.of(List.of(true, false), List.of(true, true), List.of(false, false), List.of(false, true));

	/** The potions and prayer of each style as one digit, to save. */
	String choices()
	{
		scenarios.put(List.of(range, defensive), scenario());
		var out = new StringBuilder();
		for (var style : STYLES)
		{
			var on = scenarios.getOrDefault(style, new boolean[3]);
			out.append((on[0] ? 1 : 0) + (on[1] ? 2 : 0) + (on[2] ? 4 : 0));
		}
		return out.toString();
	}

	void choices(String saved)
	{
		for (int i = 0; i < STYLES.size(); i++)
		{
			int on = saved.charAt(i) - '0';
			scenarios.put(STYLES.get(i), new boolean[] { (on & 1) != 0, (on & 2) != 0, (on & 4) != 0 });
		}
		scenario(scenarios.get(List.of(range, defensive)));
		schedule();
	}

	// News from the game

	void snapshot(Levels lv, EquipmentSnapshot snap, Map<Integer, Long> quotes)
	{
		boolean restoreChanged = PrayerSupply.inventoryBoost(snapshot.inventory) != PrayerSupply.inventoryBoost(snap.inventory);
		boolean changed =
			!Levels.same(levels, lv) ||
			!StyleQuery.counted(snapshot.owned()).equals(StyleQuery.counted(snap.owned())) ||
			(view() == 0 && (!snapshot.worn.equals(snap.worn) || !snapshot.wornSlots.equals(snap.wornSlots) || snapshot.ammo != snap.ammo)) ||
			!prices.equals(quotes) ||
			snapshot.bankScanned != snap.bankScanned;
		if (lv == null)
		{
			// Also on a world hop, so what the player chose stays until another character logs in.
			levels = null;
			prayerLevel = 0;
			rigour = augury = deadeye = vigour = false;
			manualBlessing = null;
		}
		levels = lv;
		snapshot = snap;
		prices = Map.copyOf(quotes);
		updatePrayerLabel();
		refreshMagicSpells();
		if (lv == null)
		{
			cache.clear();
			cancel();
			pinPreview = null;
			displayed = null;
			basePlan = null;
			ownedBest = null;
			plans = List.of();
			inspectionPlans = List.of();
			selectedSlot = null;
			dartInspect = false;
			render();
		}
		else if (changed)
		{
			schedule();
		}
		else if (restoreChanged)
		{
			clearEconomics();
			renderText();
			if (selectedSlot != null)
			{
				renderSelection();
			}
		}
		else
		{
			// What's carried may have changed, which "What to bring" counts.
			renderText();
		}
	}

	private void clearEconomics()
	{
		costs.clear();
		costs.show(false);
	}

	void prayerState(int p, boolean r, boolean a, boolean d, boolean v)
	{
		if (prayerLevel == p && rigour == r && augury == a && deadeye == d && vigour == v)
		{
			return;
		}
		prayerLevel = p;
		rigour = r;
		augury = a;
		deadeye = d;
		vigour = v;
		updatePrayerLabel();
		schedule();
	}

	private void updatePrayerLabel()
	{
		int d = levels == null ? 0 : levels.defence;
		String name = range
			? rigour && prayerLevel >= 74 && d >= 70
				? "Rigour"
				: deadeye && prayerLevel >= 62
					? "Deadeye"
					: prayerLevel >= 44 && !deadeye
						? "Eagle Eye"
						: prayerLevel >= 26
							? "Hawk Eye"
							: prayerLevel >= 8
								? "Sharp Eye"
								: "No prayer unlocked"
			: augury && prayerLevel >= 77 && d >= 70
				? "Augury"
				: vigour && prayerLevel >= 63
					? "Mystic Vigour"
					: prayerLevel >= 45 && !vigour
						? "Mystic Might"
						: prayerLevel >= 27
							? "Mystic Lore"
							: prayerLevel >= 9
								? "Mystic Will"
								: "No prayer unlocked";
		prayer.setText(name);
	}

	void goal(int target, int current, double active)
	{
		boolean change = uptime != active;
		goal = target;
		xp = current;
		uptime = active;
		if (change)
		{
			schedule();
		}
		else
		{
			renderText();
		}
	}

	/** Unlocks the player confirmed and supplies they chose for one character don't carry over to another. */
	void character(String key)
	{
		if (key.equals(character))
		{
			return;
		}
		boolean first = character == null;
		character = key;
		if (first)
		{
			return;
		}
		selectedAmmo = 0;
		selectedSpell = null;
		for (var check : List.of(godSara, godGuthix, godZam, godCharge, skillCapeVorkath))
		{
			check.setSelected(false);
		}
		quiverRecovery.setSelectedIndex(0);
		crystalHits.setValue(-1);
		refreshMagicSpells();
		schedule();
	}

	void updateStored(Map<Integer, Long> stored)
	{
		snapshot = snapshot.withStored(stored);
	}

	// Finding the best gear

	void schedule()
	{
		inputsChanged.run();
		request(false);
		showUpgrades();
	}

	void cancel()
	{
		clearEconomics();
		worn = null;
		failure = null;
		active = List.of();
		grid.stopHints();
		debounce.stop();
		worker.cancel();
	}

	private void request(boolean afterDebounce)
	{
		if (!isVisible() || levels == null)
		{
			return;
		}
		final var lv = scenarioLevels();
		final var hypothetical = futureLevels(lv, future && view() == 2);
		final var snap = snapshot;
		final var quotes = prices;
		final boolean r = range,
			p = potion.isSelected();
		final int v = view(),
			ammoChoice = selectedAmmo;
		final double u = uptime;
		final long inspectBudget = v == 1 ? 0 : dash.budget;
		final var spellChoice = selectedSpell;
		final var bonuses = boosts(lv);
		var ownedQuery = query(r, lv, p, bonuses, ammoChoice, spellChoice, false, false);
		var inspectQuery = v == 1 ? ownedQuery : query(r, hypothetical, p, bonuses, ammoChoice, spellChoice, inspectBudget > 0, v == 2);
		var requestKey = List.of(v, ownedQuery, inspectQuery, inspectBudget, snap.worn, snap.wornSlots, snap.ammo, snap.bankScanned);
		var priorOwned = cache.lookup(ownedQuery, 0);
		var priorInspect = cache.lookup(inspectQuery, inspectBudget);
		boolean ready = v != 0 && priorOwned != null && priorInspect != null;
		if (!ready && worker.active() && active.equals(requestKey))
		{
			return;
		}
		cancel();
		manualBlessing = null;
		displayed = basePlan = pinPreview;
		ownedBest = null;
		plans = List.of();
		inspectionPlans = List.of();
		if (ready)
		{
			pinPreview = null;
			ownedBest = priorOwned.best(0);
			plans = inspectionPlans = priorInspect.suggested(inspectBudget);
			displayed = basePlan = plans.isEmpty() ? null : plans.get(0);
			render();
			return;
		}
		if (!afterDebounce)
		{
			render();
		}
		if (v != 0 && !afterDebounce)
		{
			debounce.restart();
			return;
		}
		active = requestKey;
		if (v == 0)
		{
			// What's worn is a single kit, so it's shown at once. The best kits follow for comparison.
			worn = WornEvaluator.evaluate(snap, r, lv, p, bonuses, u, ammoChoice, spellChoice, quotes);
			displayed = basePlan = worn.plan;
			plans = worn.plan == null ? List.of() : List.of(worn.plan);
			if (worn.plan == null)
			{
				active = List.of();
				render();
				return;
			}
		}
		gear.status("Calculating supported setups…");
		if (v == 0)
		{
			render();
		}
		worker.start(
			() ->
			{
				var owned = priorOwned == null ? ownedQuery.calculate(0) : priorOwned;
				var inspect = ownedQuery.equals(inspectQuery) ? owned : priorInspect == null ? inspectQuery.calculate(inspectBudget) : priorInspect;
				var found = inspect.suggested(inspectBudget);
				return () ->
				{
					cache.remember(ownedQuery, owned);
					cache.remember(inspectQuery, inspect);
					ownedBest = owned.best(0);
					inspectionPlans = found;
					if (v == 0)
					{
						renderText();
						if (selectedSlot != null)
						{
							renderSelection();
						}
						return;
					}
					plans = found;
					displayed = basePlan = found.isEmpty() ? null : found.get(0);
					render();
				};
			},
			() ->
			{
				active = List.of();
				pinPreview = null;
			},
			Runnable::run,
			ex ->
			{
				failure =
					ex instanceof XpSearchGuard.Limit
						? "Comparison stopped: " + ex.getMessage() + Text.of("narrow-budget-or")
						: worn == null
							? "Calculation failed"
							: "Comparison failed";
				renderText();
			}
		);
	}

	private StyleQuery query(boolean ranged, Levels lv, boolean potion, PrayerBonuses bonuses, int ammo, Spell spell, boolean purchases, boolean preview)
	{
		return new StyleQuery(ranged, lv, searchOwned(ranged), prices, purchases, potion, bonuses, uptime, ammo, spell, preview);
	}

	private Set<Integer> searchOwned(boolean range)
	{
		return dash.pins.with(snapshot.owned(), range ? "ranged" : "magic");
	}

	private Levels previewLevels()
	{
		return futureLevels(scenarioLevels(), future && view() == 2);
	}

	private Levels scenarioLevels()
	{
		return scenarioLevels(range, defensive, atlatlBoost.isSelected());
	}

	private Levels scenarioLevels(boolean range, boolean defensive, boolean atlatl)
	{
		return dash.pins.apply(baseLevels(range, defensive, atlatl), range ? "ranged" : "magic");
	}

	private Levels baseLevels(boolean range, boolean defensive, boolean atlatl)
	{
		return defenceTraining(
			OtherStyleOptimizer.chinDistance(
				godScenario(
					upkeepScenario(
						skillCapeRecoveryScenario(OtherStyleOptimizer.atlatlBoost(levels, range && atlatl), skillCapeVorkath.isSelected()),
						new int[] { 0, 72, 80 }[quiverRecovery.getSelectedIndex()],
						((Number) crystalHits.getValue()).intValue()
					),
					godSara.isSelected(),
					godGuthix.isSelected(),
					godZam.isSelected(),
					godCharge.isSelected()
				),
				((Number) chinDistance.getValue()).intValue()
			),
			defensive
		);
	}

	private PrayerBonuses boosts(GearCatalog.Levels lv)
	{
		return boosts(range, lv, prayer.isSelected());
	}

	private PrayerBonuses boosts(boolean range, Levels lv, boolean prayer)
	{
		return OtherStyleOptimizer.prayers(range, prayerLevel, lv.defence, rigour, augury, deadeye, vigour, prayer);
	}

	/** The same searches this panel would run after switching to a style. */
	List<StyleQuery> searches(boolean ranged, boolean defence, boolean quest)
	{
		if (levels == null)
		{
			return List.of();
		}
		boolean shown = ranged == range && defence == defensive;
		var on = shown ? scenario() : scenarios.getOrDefault(List.of(ranged, defence), new boolean[3]);
		var lv = scenarioLevels(ranged, defence, on[2]);
		var future = futureLevels(lv, quest);
		var bonuses = boosts(ranged, lv, on[1]);
		int ammo = shown ? selectedAmmo : 0;
		var spell = shown ? selectedSpell : null;
		return List.of(
			query(ranged, lv, on[0], bonuses, ammo, spell, false, false),
			query(ranged, future, on[0], bonuses, ammo, spell, true, true),
			query(ranged, future, on[0], bonuses, ammo, spell, false, true)
		);
	}

	void showPreloaded()
	{
		if (debounce.isRunning() || worker.active())
		{
			request(false);
		}
		showUpgrades();
	}

	private void showUpgrades()
	{
		if (isVisible() && levels != null)
		{
			dash.upgrades(
				cache.lookup(
					query(
						range,
						futureLevels(scenarioLevels(), future),
						potion.isSelected(),
						boosts(range, scenarioLevels(), prayer.isSelected()),
						selectedAmmo,
						selectedSpell,
						true,
						true
					),
					Long.MAX_VALUE
				)
			);
		}
	}

	// Showing the gear

	private void render()
	{
		var pins = levels == null ? null : scenarioLevels();
		for (var slot : GearSlot.values())
		{
			var i = displayed == null ? null : displayed.kit.get(slot);
			if (slot == GearSlot.AMMO && freeAmmoSlot(displayed, range))
			{
				int id = physicalAmmo();
				grid.show(
					slot,
					id,
					EquipmentGrid.QUIET,
					false,
					true,
					id == 0
						? "Empty ammo slot — select owned blessing"
						: physicalAmmoName(id) +
								(BLESSINGS.containsKey(id) ? " · +" + blessingPrayer(id) + " Prayer; no direct XP bonus" : " · not included in DPS")
				);
				continue;
			}
			// Ammunition and spells can be chosen before there is a kit.
			boolean enabled =
				slot == (range ? GearSlot.AMMO : GearSlot.WEAPON) ||
				(displayed != null && (range || slot != GearSlot.AMMO) && !(slot == GearSlot.SHIELD && displayed.kit.get(GearSlot.WEAPON).gear.isTwoHanded()));
			if (i == null)
			{
				grid.show(slot, 0, EquipmentGrid.QUIET, false, enabled, null);
				continue;
			}
			int id = i.id;
			boolean supply = slot == GearSlot.AMMO || i.thrown(),
				owned = owns(snapshot.owned(), id);
			var outline =
				!i.eligible(levels, range) || (i.rewardCape() && !owned)
					? EquipmentGrid.LOCKED
					: supply || owned
						? EquipmentGrid.QUIET
						: EquipmentGrid.PURCHASE;
			String tip =
				i.gear.getName() +
				(chargeable(id) ? " · charged state assumed" : "") +
				(supply ? " · assumed supply" : owned ? " · Owned" : i.rewardCape() ? " · Reward preview: " + i.capeUnlock() : " · " + acquisitionText(i)) +
				(crystalComponent(id)
					? Text.of("shared-shard-balance")
					: StaffRecipes.supported(id)
						? Text.of("direct-ge-or")
						: nightmareOrb(id) > 0
							? " · Assembly: Nightmare staff + orb; owned components credited"
							: id >= 31091 && id <= 31097
								? Text.of("missing-base-upgrade")
								: "") +
				" · " +
				i.requirements() +
				(!i.eligible(levels, range) ? " · Locked: " + i.missingRequirements(levels) : "");
			var w = slot == GearSlot.WEAPON ? i : null;
			if (slot == GearSlot.SHIELD && tomePage(i.id) != 0)
			{
				tip += Text.of("20-charges-page");
			}
			if (id == 31106)
			{
				tip += Text.of("one-handed-magic");
			}
			if (id == 9242 || id == 21944)
			{
				tip += Text.of("ruby-proc-60");
			}
			if (id == 28945)
			{
				tip += " · " + GearExplanation.scopeNote(28945);
			}
			if (w != null)
			{
				if (w.thrown())
				{
					tip += " · Consumable, " + (prices.containsKey(w.id) ? num(prices.get(w.id)) + " GP each" : "unit price unavailable");
				}
				if (w.atlatl())
				{
					tip += Text.of("strength-level-melee");
				}
				if (w.woodenPipe())
				{
					tip += Text.of("loaded-darts-only");
				}
				if (w.ralos())
				{
					tip += Text.of("reusable-weapon-charged");
				}
				if (w.revenantBow())
				{
					tip += Text.of("one-ether-per");
				}
				if (StarterCharges.weapon(w.id))
				{
					tip += Text.of("minimum-starter-charge");
				}
				if (w.plainName.startsWith("iban's staff"))
				{
					tip += Text.of("iban-blast-upkeep");
				}
				if (w.id == 12904)
				{
					tip += Text.of("10-scales-minute");
				}
				if (etherSceptre(w.id))
				{
					tip += Text.of("one-revenant-ether");
				}
				if (w.id == 34725)
				{
					tip += Text.of("normal-attacks-only");
				}
				if (w.id == 31113)
				{
					double tears = price(prices, 31111),
						runes = 2 * price(prices, 560) + price(prices, 562);
					tip +=
						" · Charge options: 1 demon tear (" +
						(Double.isFinite(tears) ? num(tears) + " GP" : "price unavailable") +
						") or 2 death + 1 chaos (" +
						(Double.isFinite(runes) ? num(runes) + " GP" : "price unavailable") +
						"); upkeep uses cheaper known option";
				}
				if (w.id == 30634)
				{
					tip += Text.of("standard-spell-bonus");
				}
				if (w.selfAmmo())
				{
					tip += w.thrown() ? " · Consumed per throw; no separate projectile" : " · No separate projectile";
				}
				if (internalAmmo(displayed))
				{
					tip += " · Loaded darts (assumed): " + projectileName() + " · Click weapon to select darts";
				}
			}
			grid.show(slot, id, outline, view() != 0 && Pins.at(pins, slot) == id, enabled, tip);
		}
		var dart = internalAmmo(displayed) ? displayed.kit.get(GearSlot.AMMO) : null;
		if (dart == null)
		{
			dartInspect = false;
		}
		grid.darts(dart == null ? 0 : dart.id, dart == null ? null : "Loaded (assumed): " + projectileName() + " · Click to compare darts");
		refreshHints();
		renderText();
		renderSelection();
	}

	private int physicalAmmo()
	{
		if (!freeAmmoSlot(displayed, range))
		{
			return 0;
		}
		if (manualBlessing != null)
		{
			return manualBlessing;
		}
		if (view() == 0 && displayed == basePlan)
		{
			return snapshot.ammo;
		}
		return bestBlessing(snapshot.owned(), snapshot.ammo);
	}

	private String physicalAmmoName(int id)
	{
		if (id == 30384)
		{
			return "Crystal blessing (set effect not modeled)";
		}
		return BLESSINGS.getOrDefault(id, "Equipped ammo item " + id);
	}

	private String projectileName()
	{
		var dart = displayed == null ? null : displayed.kit.get(GearSlot.AMMO);
		return dart == null ? "Unknown darts" : dart.label();
	}

	private String acquisitionText(Item item)
	{
		long cost = acquisition(item, snapshot.owned(), scenarioPrices(prices, snapshot.owned(), selectedSpell, levels), levels);
		return cost == Long.MAX_VALUE
			? "Acquisition price unavailable"
			: num(cost) + " GP" + (CraftingLedger.recipe(item.id) ? " (standalone; shared materials allocated across kit)" : "");
	}

	private String num(double d)
	{
		return String.format(Locale.US, "%,.0f", d);
	}

	private void refreshHints()
	{
		var better = new EnumMap<GearSlot, String>(GearSlot.class);
		if (displayed == null || levels == null)
		{
			grid.stopHints();
			return;
		}
		var lv = previewLevels();
		long limit = view() == 1 ? 0 : dash.budget;
		var boosts = boosts(levels);
		for (var slot : List.of(GearSlot.CAPE, GearSlot.AMMO, GearSlot.WEAPON))
		{
			if (
				(view() != 0 && Pins.at(lv, slot) != 0) ||
				(!range && slot == GearSlot.AMMO) ||
				(slot == GearSlot.AMMO && freeAmmoSlot(displayed, range)) ||
				(slot == GearSlot.WEAPON && !internalAmmo(displayed))
			)
			{
				continue;
			}
			var choices = slotAlternatives(
				displayed,
				slot == GearSlot.WEAPON ? GearSlot.AMMO : slot,
				range,
				lv,
				searchOwned(range),
				prices,
				limit,
				potion.isSelected(),
				boosts,
				uptime,
				view() == 2
			);
			boolean upgrade = improves(displayed, choices);
			if (slot == GearSlot.CAPE)
			{
				upgrade = choices.stream().anyMatch(q -> q.cost > displayed.cost ? worthEarning(displayed, q, range) : capeImproves(displayed, q, range));
				upgrade |= rewardCapeAlternatives(displayed, range, lv, searchOwned(range), prices, limit, potion.isSelected(), boosts, uptime, view() == 2)
					.stream()
					.anyMatch(q -> worthEarning(displayed, q, range));
			}
			if (upgrade)
			{
				better.put(
					slot,
					slot == GearSlot.CAPE ? "More XP or ammo savings available" : slot == GearSlot.WEAPON ? "Better darts available" : "More XP available"
				);
			}
		}
		grid.hints(displayed.kit + " " + displayed.xp, better);
	}

	private void renderText()
	{
		refreshOptions();
		costs.show(view() != 0 && basePlan != null && !worker.active());
		var p = displayed;
		if (isVisible())
		{
			dash.estimate(p == null ? null : p.xp, p == null ? " " : Dashboard.stats(p.result.getMaxHit(), p.result.getAccuracy(), p.result.getDps()));
			dash.target(xp, goal, estimate());
			var upkeep = p == null || levels == null ? null : upkeep(p, physicalAmmo());
			dash.upkeep(
				upkeep,
				estimate(),
				upkeep == null || xp < 0 || manualCape(p, snapshot.owned())
					? null
					: LevelProjection.style(p, xp, goal, scenarioLevels(), range, potion.isSelected(), boosts(levels), uptime, prices, upkeep.prayer()),
				snapshot::carriedCount
			);
			dash.statsTip(
				p != null && ((range && barrowsSet(p.kit, "karil's") && damned(p.kit)) || (!range && p.kit.get(GearSlot.WEAPON).id == 30634))
					? Text.of("total-damage-dps")
					: null
			);
		}
		gear.clear();
		if (p == null)
		{
			gear.status(
				levels == null
					? "Log in to scan gear."
					: failure != null
						? failure
						: worn != null
							? worn.description
							: worker.active()
								? "Calculating supported setups…"
								: view() != 0 && !dash.pins.isEmpty() && !debounce.isRunning()
									? Text.of("pins-block")
									: !snapshot.bankScanned
										? "Open bank to scan."
										: !range && selectedSpell != null
											? "No supported kit for " + selectedSpell.displayName() + " — check autocast staff and budget."
											: "No supported setup yet."
			);
			return;
		}
		String modelNote = ReleaseModelNotes.style(p);
		gear.status(
			"<b>" +
				attack(p) +
				"</b> · " +
				(p != basePlan
					? "Preview" +
						(p.kit
							.values()
							.stream()
							.anyMatch(i -> i.policy.equals("worn"))
							? " · partial direct stats only"
							: "")
					: view() == 0 && worn != null
						? worn.description
						: view() == 1
							? "Best owned"
							: "Best value in budget") +
				((range || p.kit.get(GearSlot.WEAPON).salamander()) && p.kit.containsKey(GearSlot.AMMO)
					? (internalAmmo(p) ? "<br>Loaded: " : "<br>") + p.kit.get(GearSlot.AMMO).label()
					: "") +
				(!range && p.spell != null && p.spell.charge(scenarioLevels(), p.kit) ? "<br>Charge maintained · matching cape" : "") +
				(!range && p.spell != null && p.spell.manualCast(p.kit.get(GearSlot.WEAPON)) ? "<br>Manual casting required" : "") +
				(modelNote.isEmpty() ? "" : Text.of("unverified") + modelNote) +
				(failure != null ? "<br>" + failure : "") +
				(!snapshot.bankScanned ? "<br>Open bank to scan." : "")
		);
		int buy = 0,
			locked = 0;
		for (var i : p.kit.values())
		{
			if (i.slot == GearSlot.AMMO || i.thrown())
			{
				continue;
			}
			if (!i.eligible(levels, range) || (i.rewardCape() && !owns(snapshot.owned(), i.id)))
			{
				locked++;
			}
			if (!i.rewardCape() && !owns(snapshot.owned(), i.id))
			{
				buy++;
			}
		}
		gear.attention(buy, locked);
		if ((view() == 2 || p != basePlan) && ownedBest != null)
		{
			gear.compare(
				ownedBest.xp,
				p.xp,
				p.cost,
				xp < 0 ? -1 : TrainingMath.remaining(xp, goal),
				manualCape(p, snapshot.owned()) ? "Reward acquisition excluded" : "",
				"<br>" + snapshot.bankLabel()
			);
		}
	}

	private static String attack(Plan p)
	{
		String name = p.attack().replace("ranged ", "");
		return name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
	}

	double estimate()
	{
		return displayed == null ? Double.NaN : displayed.xp;
	}

	private Upkeep upkeep(Plan p, int blessing)
	{
		return new Upkeep(
			TrainingResources.style(p, range, scenarioLevels(), potion.isSelected(), uptime, prices),
			p.upkeep,
			prices,
			prayerLevel,
			PrayerSupply.styleDrain(range, boosts(levels)),
			prayerBonus(p, blessing),
			restoreBoost(p)
		);
	}

	private int prayerBonus(Plan p, int blessing)
	{
		return (
			p.kit
				.values()
				.stream()
				.mapToInt(i -> i.gear.getBonuses().getPrayer())
				.sum() + blessingPrayer(blessing)
		);
	}

	private boolean restoreBoost(Plan p)
	{
		return (
			PrayerSupply.inventoryBoost(snapshot.inventory) ||
			p.kit
				.values()
				.stream()
				.anyMatch(i -> PrayerSupply.equippedBoost(i.id))
		);
	}

	private double modeledUpkeep(Plan p, int blessing)
	{
		return upkeep(p, blessing).total();
	}

	// Clicking a slot

	/** What's below the kit for the clicked slot: the ammo list, and what else could go in the slot. */
	private void renderSelection()
	{
		boolean picksAmmo = picksAmmo();
		supplies.setVisible(picksAmmo);
		if (picksAmmo)
		{
			listAmmo();
		}
		gear.previewing(displayed != null && basePlan != null && (displayed != basePlan || manualBlessing != null));
		alternativeOrder.setVisible(false);
		if (levels == null || selectedSlot == null || (displayed == null && !picksAmmo))
		{
			itemList.close();
		}
		else if (displayed == null)
		{
			itemList.open("AMMO alternatives", "Choose ammunition, or Auto");
			itemList.message("No kit to compare yet.");
		}
		else if (selectedSlot == GearSlot.AMMO && freeAmmoSlot(displayed, range))
		{
			renderBlessings();
		}
		else
		{
			renderAlternatives(dartInspect && internalAmmo(displayed) ? GearSlot.AMMO : selectedSlot);
		}
		revalidate();
		repaint();
	}

	/** Darts are picked at the blowpipe, other ammo at the ammo slot. */
	private boolean picksAmmo()
	{
		if (!range)
		{
			return false;
		}
		return internalAmmo(displayed) ? selectedSlot == GearSlot.WEAPON : selectedSlot == GearSlot.AMMO && !freeAmmoSlot(displayed, true);
	}

	private void listAmmo()
	{
		// One of each. The poisoned versions do the same damage here.
		var kinds = new LinkedHashMap<String, Item>();
		for (var item : ITEMS.values())
		{
			if (item.slot == GearSlot.AMMO && (displayed == null || compatibleAmmo(item, displayed.kit.get(GearSlot.WEAPON))))
			{
				kinds.merge(item.kind(), item, (a, b) -> b.id == selectedAmmo || (a.id != selectedAmmo && b.label().equals(b.kind())) ? b : a);
			}
		}
		editingSupplies = true;
		supplies.removeAllItems();
		supplies.addItem(internalAmmo(displayed) ? "Auto loaded darts" : "Auto ammunition");
		ammoOptions.clear();
		ammoOptions.add(0);
		for (var item : kinds.values())
		{
			supplies.addItem(item.label());
			ammoOptions.add(item.id);
		}
		supplies.setSelectedIndex(Math.max(0, ammoOptions.indexOf(selectedAmmo)));
		editingSupplies = false;
	}

	/** Everything else that could go in a slot, with what it changes, and what's still locked. */
	private void renderAlternatives(GearSlot slot)
	{
		itemList.open((slot == selectedSlot ? slot.name() : "Dart") + " alternatives", describeSlot(slot));
		var current = displayed;
		var upkeep = new HashMap<Plan, Double>();
		ToDoubleFunction<Plan> cost = q -> upkeep.computeIfAbsent(q, x -> modeledUpkeep(x, freeAmmoSlot(x, range) ? bestBlessing(snapshot.owned(), 0) : 0));
		var choices = alternatives(slot);
		alternativeOrder.setVisible(slot != GearSlot.WEAPON);
		var order = slot == GearSlot.WEAPON ? Order.XP : (Order) alternativeOrder.getSelectedItem();
		if (order != Order.XP)
		{
			choices = TrainingEconomics.order(choices, order, q -> q.xp, q -> q.cost, cost);
		}
		var rows = new ArrayList<ItemList.Row>();
		for (var candidate : distinct(choices, current, slot, cost))
		{
			rows.add(row(candidate, slot, cost.applyAsDouble(current), cost.applyAsDouble(candidate)));
		}
		var notes = slot == GearSlot.CAPE ? new String[] { "Unowned rewards are previews only." } : new String[0];
		itemList.show(rows, lockedItems(slot), query -> List.of(), notes);
	}

	private String describeSlot(GearSlot slot)
	{
		String compared = slot == GearSlot.WEAPON ? "Each weapon gets its own optimized kit." : "Compare one slot; other pieces stay fixed.";
		var worn = displayed.kit.get(slot);
		if (worn == null)
		{
			return "Empty slot<br>" + compared;
		}
		var lines = new ArrayList<>(List.of(worn.label(), howToGet(worn, slot)));
		if (slot == GearSlot.WEAPON && internalAmmo(displayed))
		{
			lines.add("Loaded darts (assumed): " + projectileName());
		}
		lines.add(worn.requirements());
		if (!worn.eligible(levels, range))
		{
			lines.add("Locked: " + worn.missingRequirements(levels));
		}
		lines.add(compared);
		return String.join("<br>", lines);
	}

	private String howToGet(Item worn, GearSlot slot)
	{
		if (slot == GearSlot.AMMO || worn.thrown())
		{
			return "Modeled supply";
		}
		if (owns(snapshot.owned(), worn.id))
		{
			return "Owned";
		}
		return worn.rewardCape() ? "Reward preview: " + worn.capeUnlock() : "Purchase: " + acquisitionText(worn);
	}

	/** Weapons come from the search that already ran, since each gets its own kit. */
	private List<Plan> alternatives(GearSlot slot)
	{
		if (slot == GearSlot.WEAPON)
		{
			return inspectionPlans;
		}
		var lv = previewLevels();
		long limit = spendingLimit();
		var bonuses = boosts(levels);
		boolean future = view() == 2;
		var out = slotAlternatives(displayed, slot, range, lv, searchOwned(range), prices, limit, potion.isSelected(), bonuses, uptime, future);
		if (slot != GearSlot.CAPE)
		{
			return out;
		}
		out = new ArrayList<>(out);
		// Capes that still have to be earned are only worth a line if they do something.
		var now = manualCape(displayed, snapshot.owned()) ? basePlan : displayed;
		rewardCapeAlternatives(displayed, range, lv, searchOwned(range), prices, limit, potion.isSelected(), bonuses, uptime, future)
			.stream()
			.filter(q -> capeImproves(now, q, range))
			.forEach(out::add);
		out.sort(
			Comparator.comparingDouble((Plan q) -> q.xp)
				.reversed()
				.thenComparing(q -> manualCape(q, snapshot.owned()))
		);
		return out;
	}

	private long spendingLimit()
	{
		return view() == 1 ? 0 : dash.budget;
	}

	private ItemList.Row row(Plan candidate, GearSlot slot, double costNow, double cost)
	{
		var item = candidate.kit.get(slot);
		String requirements = item.eligible(levels, range) ? item.requirements() : "Locked: " + item.missingRequirements(levels);
		return new ItemList.Row(
			item.id,
			item.label(),
			candidate.xp - displayed.xp,
			Upkeep.cheaper(costNow, cost),
			describe(candidate, slot, costNow, cost),
			"<html>" + requirements + "<br>" + ReleaseModelNotes.style(candidate) + "</html>",
			() -> use(candidate, item),
			() ->
			{
				displayed = candidate;
				manualBlessing = null;
				render();
			}
		);
	}

	private String describe(Plan candidate, GearSlot slot, double costNow, double cost)
	{
		var lines = new ArrayList<String>();
		if (manualCape(candidate, snapshot.owned()))
		{
			lines.add("<font color=#d98585>Not owned · " + candidate.kit.get(GearSlot.CAPE).capeUnlock().split(";")[0] + "</font>");
		}
		else if (slot != GearSlot.AMMO)
		{
			lines.add(candidate.cost == 0 ? "Owned" : num(candidate.cost) + " GP total");
		}
		String change = Upkeep.compare(costNow, cost, candidate.xp, slot == GearSlot.AMMO);
		if (!change.isEmpty())
		{
			lines.add(change);
		}
		else if (slot == GearSlot.CAPE && capeImproves(displayed, candidate, range) && Math.round(candidate.xp - displayed.xp) == 0)
		{
			lines.add("Improved ammo conservation");
		}
		if (!ReleaseModelNotes.style(candidate).isEmpty())
		{
			lines.add("Unverified effect / compatibility");
		}
		lines.add(candidate.result.getMaxHit() + String.format(Locale.US, " max · %.1f DPS", candidate.result.getDps()));
		if (
			!candidate.kit
				.values()
				.stream()
				.allMatch(x -> x.eligible(levels, range))
		)
		{
			lines.add("<font color=#d98585>Not usable yet</font>");
		}
		return String.join("<br>", lines);
	}

	/** Gear behind a level or boss is listed too, best known first. */
	private List<ItemList.Locked> lockedItems(GearSlot slot)
	{
		var lv = previewLevels();
		return ITEMS.values()
			.stream()
			.filter(item -> isLocked(item, slot, lv))
			.sorted(
				Comparator.comparing((Item q) -> !notableLocked(q)).thenComparing(
					Comparator.comparingLong((Item q) -> prices.getOrDefault(q.id, 0L)).reversed()
				)
			)
			.map(this::locked)
			.collect(Collectors.toList());
	}

	private boolean isLocked(Item item, GearSlot slot, Levels lv)
	{
		return (
			item.matches(range) &&
			item.slot == slot &&
			(slot != GearSlot.AMMO || compatibleAmmo(item, displayed.kit.get(GearSlot.WEAPON))) &&
			!owns(snapshot.owned(), item.id) &&
			(!item.previewEligible(lv, range, view() == 2) || (notableLocked(item) && !prices.containsKey(item.id)))
		);
	}

	private ItemList.Locked locked(Item item)
	{
		Long price = prices.get(item.id);
		boolean known = notableLocked(item) || item.rewardCape();
		boolean tooExpensive = view() == 1 || price == null || price > spendingLimit();
		String why = item.rewardCape() ? item.requirements() : item.missingRequirements(levels);
		String cost = item.rewardCape() ? "" : price == null ? "Price unavailable" : num(price) + " GP";
		return new ItemList.Locked(item.kind(), why + (why.isEmpty() ? "" : "<br>") + cost, !known && tooExpensive);
	}

	/** One of each item that does the same under the same name, such as poisoned darts: the cheapest to get, then to use. Copies of what's in use only if they're cheaper. */
	static List<Plan> distinct(List<Plan> choices, Plan current, GearSlot slot, ToDoubleFunction<Plan> cost)
	{
		var best = new HashMap<List<?>, Plan>();
		Comparator<Plan> cheapest = Comparator.comparingLong((Plan q) -> q.cost).thenComparingDouble(q ->
		{
			double c = cost.applyAsDouble(q);
			return Double.isFinite(c) ? c : Double.MAX_VALUE;
		});
		Function<Plan, List<?>> kind = q -> q.kit.get(slot) == null ? List.of() : List.of(q.kit.get(slot).kind(), Math.round(q.xp * 1000));
		for (var q : choices)
		{
			if (q.kit.get(slot) != null)
			{
				best.merge(kind.apply(q), q, (a, b) -> cheapest.compare(b, a) < 0 ? b : a);
			}
		}
		var same = best.get(kind.apply(current));
		if (same != null && same.cost >= current.cost && !Upkeep.cheaper(cost.applyAsDouble(current), cost.applyAsDouble(same)))
		{
			best.remove(kind.apply(current));
		}
		var out = new ArrayList<>(choices);
		out.removeIf(q -> q.kit.get(slot) == null || best.get(kind.apply(q)) != q);
		return out;
	}

	/** The ammunition slot is free, so it can hold a blessing for its prayer bonus. */
	private void renderBlessings()
	{
		int id = physicalAmmo();
		itemList.open("Blessings", id == 0 ? "Empty ammunition slot" : physicalAmmoName(id) + "<br>Not used as a projectile");
		var rows = new ArrayList<ItemList.Row>();
		var owned = new ArrayList<Integer>(snapshot.owned());
		owned.retainAll(BLESSINGS.keySet());
		if (id != 0)
		{
			owned.add(0);
		}
		owned.sort(
			Comparator.comparingInt((Integer b) -> blessingPrayer(b))
				.reversed()
				.thenComparingInt(Integer::intValue)
		);
		for (int blessing : owned)
		{
			if (blessing != id)
			{
				Runnable pick = () ->
				{
					manualBlessing = blessing;
					render();
				};
				rows.add(
					new ItemList.Row(
						blessing,
						blessing == 0 ? "Empty slot" : BLESSINGS.get(blessing),
						0,
						false,
						"+" + blessingPrayer(blessing) + " Prayer",
						null,
						pick,
						pick
					)
				);
			}
		}
		itemList.show(rows, List.of(), query -> List.of(), "Prayer bonus makes prayer last longer; it adds no XP.");
	}

	/** Pin an item, or choose the ammunition. The worn view only shows a preview. */
	private void use(Plan candidate, Item item)
	{
		if (view() == 0)
		{
			displayed = candidate;
			manualBlessing = null;
			render();
			return;
		}
		pinPreview = candidate;
		if (item.slot == GearSlot.AMMO)
		{
			selectedAmmo = item.id;
			schedule();
			return;
		}
		selectedSlot = null;
		dash.pins.pin(item.slot, item.id);
	}

	String missing(int id)
	{
		var item = ITEMS.get(id);
		long cost = item == null || levels == null ? Long.MAX_VALUE : acquisition(item, snapshot.owned(), prices, levels);
		return item != null && item.rewardCape()
			? " · " + item.capeUnlock().split(";")[0]
			: cost == Long.MAX_VALUE
				? ""
				: " · " + BudgetScale.compact(cost) + " not counted";
	}

	// Comparing what kits cost

	private void compareEconomics()
	{
		if (view() == 0 || basePlan == null || levels == null || worker.active())
		{
			return;
		}
		var selected = displayed == null ? basePlan : displayed;
		int currentWeapon = selected.kit.get(GearSlot.WEAPON).id;
		final int weaponScope = economicWeaponOnly.isSelected() ? currentWeapon : 0;
		costs.show(true);
		final boolean r = range,
			p = potion.isSelected(),
			preview = view() == 2;
		final var lv = futureLevels(scenarioLevels(), preview && future);
		final var owned = searchOwned(r);
		final var quotes = prices;
		final long budgetLimit = preview ? dash.budget : 0;
		final var spell = selectedSpell;
		final int ammo = selectedAmmo,
			points = prayerLevel;
		final double active = uptime;
		final var boosts = boosts(lv);
		final int drain = PrayerSupply.styleDrain(r, boosts);
		final boolean restoreBoost = PrayerSupply.inventoryBoost(snapshot.inventory);
		costs.compare(
			() ->
			{
				var found = WholeKitWinners.style(
					r,
					lv,
					owned,
					quotes,
					budgetLimit,
					p,
					boosts,
					active,
					ammo,
					spell,
					preview,
					points,
					drain,
					false,
					restoreBoost,
					weaponScope
				);
				return found.complete
					? found
					: WholeKitWinners.style(
							r,
							lv,
							owned,
							quotes,
							budgetLimit,
							p,
							boosts,
							active,
							ammo,
							spell,
							preview,
							points,
							drain,
							true,
							restoreBoost,
							weaponScope
						);
			},
			". Try \"Only with this weapon\" or a smaller budget.",
			drain > 0,
			(title, kit) ->
				costs.add(
					title,
					kit.plan.kit.get(GearSlot.WEAPON).gear.getName(),
					kit.plan.xp,
					attack(kit.plan),
					kit.upkeep,
					ReleaseModelNotes.style(kit.plan),
					kit.plan.cost,
					drain > 0 ? kit.prayerMinutes : Double.NaN,
					() ->
					{
						displayed = kit.plan;
						manualBlessing = null;
						render();
					}
				)
		);
	}
}
