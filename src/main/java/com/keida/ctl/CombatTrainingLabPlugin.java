package com.keida.ctl;

import com.bestdps.data.Tables;
import com.keida.ctl.GearCatalog.Levels;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.ItemContainer;
import net.runelite.api.Skill;
import net.runelite.api.events.AccountHashChanged;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneScapeProfileType;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;

/**
 * Reads the player's levels, gear and prices, and shows them to the sidebar, which works out the best gear. It never clicks,
 * equips or buys anything.
 */
@PluginDescriptor(
	name = "Crab Training Lab",
	internalName = "crab-training-lab",
	description = "Best gear and XP/hr for Gemstone Crab training, for any budget",
	tags = { "combat", "training", "xp", "gear" }
)
public class CombatTrainingLabPlugin extends Plugin
{

	/** Ticks between looking for newly finished quests, since each one runs a game script. */
	private static final int RECHECK_TICKS = 10;
	/** Uncharged and broken gear, and parts. The bank is saved without anything else that isn't gear. */
	private static final Set<Integer> GEAR_PARTS = Tables.ids("saved-gear-parts");

	@Inject
	private Client client;

	@Inject
	private ClientToolbar toolbar;

	@Inject
	private ItemManager itemManager;

	@Inject
	private ConfigManager configManager;

	@Inject
	private Unlocks unlocks;

	@Inject
	private Containers containers;

	@Inject
	private GearPrices prices;

	private volatile TrainingPanel panel;
	private NavigationButton nav;
	private final SessionPublication uiSession = new SessionPublication();

	/** Asked for from the sidebar or by a game event, and dealt with on the next tick. */
	private final AtomicBoolean pricesRequested = new AtomicBoolean();
	private final AtomicBoolean forgetRequested = new AtomicBoolean();
	private final AtomicBoolean containersDirty = new AtomicBoolean(true);

	/** The profile, account and mode that were last confirmed to belong together. */
	private List<?> matched;
	private String bankProfile;

	/** What the sidebar was last told. */
	private int[] lastXp;
	private CrabOptimizer.Boost lastPrayer;
	private Levels lastLevels;
	private Map<Integer, String> lastQuestLocks = Map.of();
	private int ticksSinceRecheck;

	private EquipmentSnapshot equipment = EquipmentSnapshot.empty();
	private final BankVisit bankVisit = new BankVisit();
	private final CraftingLedger.Snapshot materialSnapshot = new CraftingLedger.Snapshot();
	private Map<Integer, Integer> materials = Map.of();

	// Turning the plugin on

	@Override
	protected void startUp()
	{
		containersDirty.set(true);
		SwingUtilities.invokeLater(() ->
		{
			panel = new TrainingPanel(() -> pricesRequested.set(true), itemManager);
			restorePreferences(panel);
			panel.setPreferencesSink(prefs -> save(SavedState.PREFS).accept(prefs.encode()));
			panel.setForgetBankAction(() -> forgetRequested.set(true));
			nav = NavigationButton.builder().tooltip("Crab Training Lab").icon(ImageUtil.loadImageResource(getClass(), "icon.png")).panel(panel).build();
			toolbar.addNavigation(nav);
		});
	}

	private void restorePreferences(TrainingPanel p)
	{
		p.restorePreferences(SavedState.Preferences.decode(saved(SavedState.PREFS)));
		p.rememberPins(saved(SavedState.PINS), save(SavedState.PINS));
		p.rememberBoosts(saved(SavedState.BOOSTS), save(SavedState.BOOSTS));
	}

	private String saved(String key)
	{
		return configManager.getConfiguration(SavedState.GROUP, key);
	}

	private Consumer<String> save(String key)
	{
		return text -> configManager.setConfiguration(SavedState.GROUP, key, text);
	}

	@Subscribe
	public void onProfileChanged(ProfileChanged event)
	{
		update(this::restorePreferences);
	}

	// While playing

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		int id = event.getContainerId();
		if (id == InventoryID.INV || id == InventoryID.WORN || id == InventoryID.BANK)
		{
			containersDirty.set(true);
		}
	}

	/** Tells the sidebar what's different since the last tick. */
	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (client.getGameState() != GameState.LOGGED_IN || panel == null || !isRightCharacter())
		{
			return;
		}
		showXp();
		showPrayer();
		boolean recheck = ++ticksSinceRecheck >= RECHECK_TICKS;
		if (recheck)
		{
			unlocks.recheck();
		}

		var levels = unlocks.read(worn(), quiver());
		var stored = containers.stored(inventory(), quiver());
		var changes = findChanges(levels, recheck);
		if (!changes.any())
		{
			showStored(stored);
			return;
		}

		var ownedBefore = equipment.owned();
		var materialsBefore = materials;
		readCarried(stored);
		String message = "";
		if (changes.forget)
		{
			message = forgetBank();
		}
		else if (changes.isBankRead())
		{
			readBank(changes.bank);
		}
		readMaterials(changes);
		levels = withMaterials(levels);

		boolean ownsOther = !ownedBefore.equals(equipment.owned()) || !materialsBefore.equals(materials);
		if (changes.prices || (prices.isRead() && (changes.levels || ownsOther)))
		{
			prices.readMelee(levels, equipment.owned());
			message += "Cached price snapshot read. ";
		}
		show(levels, message, changes.prices);
	}

	/**
	 * While switching character, RuneLite can briefly report the old profile. Nothing is read or saved until account, profile
	 * and mode belong together. The check reads every saved profile, so it's only repeated when one changes.
	 */
	private boolean isRightCharacter()
	{
		String profile = configManager.getRSProfileKey();
		var type = RuneScapeProfileType.getCurrent(client);
		long hash = client.getAccountHash();
		var account = Arrays.asList(profile, hash, type);
		if (!account.equals(matched) && !SavedState.matchesProfile(configManager.getRSProfiles(), profile, hash, type))
		{
			if (bankProfile != null)
			{
				reset();
			}
			return false;
		}
		if (!Objects.equals(profile, bankProfile))
		{
			switchTo(profile);
		}
		matched = account;
		return true;
	}

	private void switchTo(String profile)
	{
		if (bankProfile != null)
		{
			reset();
		}
		bankProfile = profile;
		update(p -> p.character(profile));
		var bank = SavedState.loadBank(configManager, profile);
		if (bank != null)
		{
			equipment = equipment.restore(bank);
		}
		containersDirty.set(true);
	}

	private void showXp()
	{
		int[] xp = {
			client.getSkillExperience(Skill.ATTACK),
			client.getSkillExperience(Skill.STRENGTH),
			client.getSkillExperience(Skill.DEFENCE),
			client.getSkillExperience(Skill.RANGED),
			client.getSkillExperience(Skill.MAGIC),
		};
		if (!Arrays.equals(lastXp, xp))
		{
			lastXp = xp;
			update(p -> p.updateXp(xp));
		}
	}

	private void showPrayer()
	{
		var prayer = unlocks.prayer();
		if (prayer != lastPrayer)
		{
			lastPrayer = prayer;
			update(p -> p.updateAvailablePrayer(prayer));
		}
	}

	/** What's different since the last tick. */
	private static final class Changes
	{

		boolean levels, items, prices, forget, locks;
		BankVisit.Action bank;

		boolean isBankRead()
		{
			return bank != BankVisit.Action.NONE;
		}

		boolean any()
		{
			return levels || items || prices || forget || locks || isBankRead();
		}
	}

	private Changes findChanges(Levels levels, boolean recheck)
	{
		var changes = new Changes();
		changes.levels = !Levels.same(lastLevels, levels);
		lastLevels = levels;
		changes.items = containersDirty.getAndSet(false);
		changes.prices = pricesRequested.getAndSet(false);
		changes.forget = forgetRequested.getAndSet(false);
		changes.bank = bankVisit.tick(isBankOpen(), bank() != null, changes.items, changes.forget);
		if (changes.any() || recheck)
		{
			ticksSinceRecheck = 0;
			var locks = unlocks.locked(worn());
			changes.locks = !locks.equals(lastQuestLocks);
			lastQuestLocks = locks;
		}
		return changes;
	}

	private boolean isBankOpen()
	{
		var items = client.getWidget(InterfaceID.Bankmain.ITEMS);
		return items != null && !items.isHidden();
	}

	/** Runes and ammunition go down all the time, and don't change what the best gear is. */
	private void showStored(Map<Integer, Long> stored)
	{
		if (!equipment.stored.equals(stored))
		{
			equipment = equipment.withStored(stored);
			update(p -> p.updateStored(stored));
		}
	}

	private void readCarried(Map<Integer, Long> stored)
	{
		var worn = worn();
		int ammo = Containers.itemAt(worn, EquipmentInventorySlot.AMMO);
		equipment = equipment
			.containers(Containers.ids(worn), containers.owned(inventory()), Containers.wornSlots(worn), ammo, isNeutral(ammo))
			.withCarriedSupplies(containers.usable(inventory(), worn), inventory() != null && worn != null)
			.withStored(stored);
	}

	/** Ammo isn't part of melee. It can only be ignored if it gives no melee bonus. */
	private boolean isNeutral(int ammo)
	{
		var stats = ammo > 0 ? itemManager.getItemStats(ammo) : null;
		var bonus = stats == null ? null : stats.getEquipment();
		return bonus != null && bonus.getAstab() == 0 && bonus.getAslash() == 0 && bonus.getAcrush() == 0 && bonus.getStr() == 0;
	}

	/** @return what to tell the player */
	private String forgetBank()
	{
		if (bankProfile != null)
		{
			configManager.unsetConfiguration(SavedState.GROUP, bankProfile, SavedState.BANK);
		}
		equipment = equipment.forgetBank();
		return isBankOpen() ? "Saved bank cleared. Close and reopen your bank to scan again. " : "Saved bank cleared. ";
	}

	/** Keeps the gear that's in the bank, and nothing else. */
	private void readBank(BankVisit.Action action)
	{
		var ids = containers.owned(bank());
		ids.removeIf(id -> !isGear(id));
		if (action == BankVisit.Action.OPEN || !equipment.bankScanned || equipment.rememberedBank || !equipment.bank.equals(ids))
		{
			equipment = equipment.bank(ids);
			SavedState.saveBank(configManager, bankProfile, new SavedState.Bank(equipment.bankTimestamp, ids));
		}
	}

	private static boolean isGear(int id)
	{
		return (
			GearCatalog.ITEMS.containsKey(id) ||
			GearCatalog.DISCOVERED.contains(id) ||
			OtherStyleOptimizer.ITEMS.containsKey(id) ||
			OtherStyleOptimizer.THROWN.containsKey(id) ||
			OtherStyleOptimizer.BLESSINGS.containsKey(id) ||
			GEAR_PARTS.contains(id)
		);
	}

	private void readMaterials(Changes changes)
	{
		var banked = changes.isBankRead() ? containers.materials(bank()) : Map.<Integer, Integer>of();
		materials = CraftingLedger.useful(materialSnapshot.update(banked, containers.materials(inventory()), changes.isBankRead(), changes.forget));
	}

	/** The searches read materials from the levels, so that remembered results never mix. */
	private Levels withMaterials(Levels levels)
	{
		var extra = new HashMap<>(levels.extra);
		extra.put(CraftingLedger.ACTIVE, 1);
		materials.forEach((id, amount) -> extra.put(CraftingLedger.key(id), amount));
		return levels.with(extra);
	}

	/** Sends everything to the sidebar, which works out what's best. */
	private void show(Levels levels, String message, boolean freshPrices)
	{
		var usable = new ArrayList<CrabOptimizer.Gear>();
		var locked = new ArrayList<CrabOptimizer.Gear>();
		for (int id : equipment.owned())
		{
			var entry = GearCatalog.ITEMS.get(id);
			var gear = entry == null ? null : prices.gear(entry);
			if (gear != null)
			{
				(lastQuestLocks.containsKey(id) ? locked : usable).add(gear);
			}
		}
		var names = wornNames();
		var locks = lastQuestLocks;
		var snapshot = equipment;
		var quotes = prices.quotes();
		var reasons = prices.reasons();
		var supplies = prices.supplies();
		var styles = prices.styles(levels, equipment.owned(), freshPrices);
		int prayer = unlocks.level(Skill.PRAYER);
		update(p ->
		{
			p.updateSupplyPrices(supplies);
			p.updateWornNames(names);
			p.updateEligibility(reasons);
			p.updateFutureGear(locks, List.copyOf(locked));
			p.updateEquipment(List.copyOf(usable), levels, message, snapshot, quotes);
			p.updateOtherStyles(
				levels,
				snapshot,
				styles,
				prayer,
				levels.has("ctl_rigour"),
				levels.has("ctl_augury"),
				levels.has("ctl_deadeye"),
				levels.has("ctl_vigour")
			);
		});
	}

	private Map<Integer, String> wornNames()
	{
		var out = new HashMap<Integer, String>();
		for (int id : equipment.modeledWorn())
		{
			var composition = itemManager.getItemComposition(id);
			if (composition != null)
			{
				out.put(id, composition.getName());
			}
		}
		return Map.copyOf(out);
	}

	private ItemContainer worn()
	{
		return client.getItemContainer(InventoryID.WORN);
	}

	private ItemContainer inventory()
	{
		return client.getItemContainer(InventoryID.INV);
	}

	private ItemContainer quiver()
	{
		return client.getItemContainer(InventoryID.DIZANAS_QUIVER_AMMO);
	}

	private ItemContainer bank()
	{
		return client.getItemContainer(InventoryID.BANK);
	}

	/** Runs on the Swing thread, unless the panel or login session has changed. */
	private void update(Consumer<TrainingPanel> change)
	{
		var target = panel;
		if (target != null)
		{
			SwingUtilities.invokeLater(
				uiSession.guarded(() ->
				{
					if (target == panel)
					{
						change.accept(target);
					}
				})
			);
		}
	}

	// Logging out and turning the plugin off

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		switch (event.getGameState())
		{
			case LOGIN_SCREEN:
			case LOGIN_SCREEN_AUTHENTICATOR:
			case LOGGING_IN:
			case HOPPING:
			case CONNECTION_LOST:
				reset();
				break;
			default:
				break;
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		reset();
	}

	@Subscribe
	public void onAccountHashChanged(AccountHashChanged event)
	{
		reset();
	}

	/** Forgets everything about this login. What's saved stays saved. */
	private void reset()
	{
		uiSession.invalidate();
		bankProfile = null;
		matched = null;
		lastXp = null;
		lastPrayer = null;
		lastLevels = null;
		lastQuestLocks = Map.of();
		ticksSinceRecheck = 0;
		equipment = EquipmentSnapshot.empty();
		bankVisit.reset();
		materialSnapshot.reset();
		materials = Map.of();
		unlocks.reset();
		prices.reset();
		pricesRequested.set(false);
		forgetRequested.set(false);
		containersDirty.set(true);
		update(TrainingPanel::resetSession);
	}

	@Override
	protected void shutDown()
	{
		SwingUtilities.invokeLater(() ->
		{
			if (nav != null)
			{
				toolbar.removeNavigation(nav);
			}
			if (panel != null)
			{
				panel.dispose();
			}
			nav = null;
			panel = null;
		});
		reset();
	}
}
