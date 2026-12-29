package com.keida.ctl;

import com.keida.ctl.GearCatalog.Entry;
import com.keida.ctl.GearCatalog.Levels;
import com.keida.ctl.UpgradePlanner.Quote;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.client.game.ItemManager;

/** What gear and supplies cost, from the prices RuneLite already has. Gear that's charged or assembled is priced by its parts. */
final class GearPrices
{

	private static final long MARKET_AGE = 300_000_000_000L; // five minutes
	/** Crystal gear that's never sold. It's listed so that a pinned one keeps its stats. */
	private static final Set<Integer> NEVER_SOLD = Set.of(23987, 23995, 24551);
	/** Parts that aren't gear themselves. */
	private static final Set<Integer> PARTS = Set.of(23997, 25862, 31088, 31111, 13239, 13237, 13235, 23956, 25859, 20716, 25576, 30066);

	private final ItemManager items;
	/** Melee gear with a price, and why the rest has none. */
	private List<Quote> quotes = List.of();
	private Map<Integer, String> reasons = Map.of();
	private boolean read;
	/** Ranged and Magic gear and supplies. They change far less often than the inventory. */
	private Map<Integer, Long> market = Map.of();
	private long marketRead;

	@Inject
	GearPrices(ItemManager items)
	{
		this.items = items;
	}

	void reset()
	{
		quotes = List.of();
		reasons = Map.of();
		read = false;
		market = Map.of();
	}

	List<Quote> quotes()
	{
		return quotes;
	}

	Map<Integer, String> reasons()
	{
		return reasons;
	}

	/** Whether melee prices have been asked for since logging in. */
	boolean isRead()
	{
		return read;
	}

	/** Prices all melee gear for these levels and what the player owns. */
	void readMelee(Levels lv, Set<Integer> owned)
	{
		read = true;
		var found = new ArrayList<Quote>();
		var missing = new HashMap<Integer, String>();
		for (var entry : GearCatalog.ITEMS.values())
		{
			String reason = NEVER_SOLD.contains(entry.id) ? listUnsold(entry, lv, found) : price(entry, lv, owned, found);
			if (reason != null)
			{
				missing.put(entry.id, reason);
			}
		}
		quotes = List.copyOf(found);
		reasons = Map.copyOf(missing);
	}

	private String listUnsold(Entry entry, Levels lv, List<Quote> out)
	{
		if (lv.has("elves") && (entry.id != 23987 || lv.has("western_hard")))
		{
			var gear = gear(entry);
			if (gear != null)
			{
				out.add(new Quote(gear, Long.MAX_VALUE, true));
			}
		}
		return null;
	}

	/** Adds a price, or tells why there is none. Locked gear gets one too, so that it can be explained. */
	private String price(Entry entry, Levels lv, Set<Integer> owned, List<Quote> out)
	{
		int purchaseId = GearCatalog.purchaseId(entry);
		boolean has = owned.contains(purchaseId);
		boolean scythe = GearCatalog.chargedScythe(entry);
		boolean charged = scythe || GearCatalog.chargedObligator(entry);
		boolean treads = entry.id >= 31091 && entry.id <= 31097;
		// The recoloured ones only come from owning them.
		if (scythe && entry.id != 22325 && !has)
		{
			return null;
		}
		var composition = items.getItemComposition(purchaseId);
		if (composition == null)
		{
			return "Item definition unavailable.";
		}
		boolean sold = composition.isGeTradeable() && composition.getNote() == -1 && composition.getPlaceholderTemplateId() == -1;
		if (!sold && !treads && !(charged && has))
		{
			return "No direct GE purchase for this state; acquire or unlock separately.";
		}
		long price = items.getItemPrice(purchaseId);
		if (treads)
		{
			var parts = prices(31088, 31111, 13239, 13237, 13235);
			price = CraftingLedger.treads(entry.id, owned, parts, lv, CraftingLedger.count(lv, CraftingLedger.TEARS));
			if (price == Long.MAX_VALUE)
			{
				return "Missing crafting material quote or requirement.";
			}
		}
		if (charged)
		{
			if (!has && price <= 0)
			{
				return "No cached GE price.";
			}
			price = CraftingLedger.add(has ? 0 : price, firstCharges(scythe, lv));
		}
		if (price == Long.MAX_VALUE || price < 0 || (price == 0 && !treads && !charged))
		{
			return "Missing cached price or charge materials.";
		}
		var gear = gear(entry);
		if (gear == null)
		{
			return "Equipment stats unavailable.";
		}
		out.add(new Quote(gear, price, (treads || charged) && price == 0));
		return null;
	}

	/** Enough for 100 attacks with a Scythe, or 30 with an Obligator. */
	private long firstCharges(boolean scythe, Levels lv)
	{
		var parts = scythe ? Map.of(565, 200, 22446, 1) : Map.of(34669, 1, 561, 60, 560, 60);
		return StarterCharges.materials(parts, prices(parts.keySet().stream().mapToInt(Integer::intValue).toArray()), lv);
	}

	/** An item with its bonuses, or null if RuneLite doesn't know them or it can't be worn. */
	CrabOptimizer.Gear gear(Entry e)
	{
		var stats = items.getItemStats(e.id);
		if (stats == null || !stats.isEquipable() || stats.getEquipment() == null)
		{
			return null;
		}
		var g = stats.getEquipment();
		return new CrabOptimizer.Gear(
			e,
			g.getAstab(),
			g.getAslash(),
			g.getAcrush(),
			g.getStr(),
			g.getDstab(),
			g.getDslash(),
			g.getDcrush(),
			g.getDrange(),
			g.getPrayer()
		);
	}

	private Map<Integer, Long> prices(int... ids)
	{
		var out = new HashMap<Integer, Long>();
		for (int id : ids)
		{
			out.put(id, items.getItemPrice(id));
		}
		return out;
	}

	/** Ranged and Magic gear and supplies for these levels and what the player owns. */
	Map<Integer, Long> styles(Levels lv, Set<Integer> owned, boolean fresh)
	{
		if (fresh || market.isEmpty() || System.nanoTime() - marketRead > MARKET_AGE)
		{
			readMarket();
		}
		var out = new HashMap<>(market);
		addCrafted(out, lv, owned);
		addCharged(out, lv, owned);
		return Map.copyOf(out);
	}

	private void readMarket()
	{
		marketRead = System.nanoTime();
		var ids = new HashSet<>(OtherStyleOptimizer.ITEMS.keySet());
		ids.addAll(OtherStyleOptimizer.SUPPLIES);
		ids.addAll(OtherStyleOptimizer.THROWN.keySet());
		ids.addAll(PARTS);
		var out = new HashMap<Integer, Long>();
		for (int id : ids)
		{
			int purchaseId = StyleAcquisition.purchaseId(id);
			var composition = items.getItemComposition(purchaseId);
			long price = composition != null && composition.isGeTradeable() ? items.getItemPrice(purchaseId) : 0;
			if (price > 0)
			{
				out.put(id, price);
			}
		}
		market = out;
	}

	/** Gear that's made from parts. The gauntlets keep their market price; crafting them is compared across the whole kit. */
	private static void addCrafted(Map<Integer, Long> out, Levels lv, Set<Integer> owned)
	{
		for (int id : List.of(25865, 23971, 23975, 23979))
		{
			long cost = StyleAcquisition.crystalAcquisition(id, out, lv, owned);
			if (cost > 0)
			{
				out.put(id, cost);
			}
		}
		for (int id : List.of(24423, 24424, 24425))
		{
			long cost = StyleAcquisition.nightmareAcquisition(id, out, owned);
			set(out, id, cost, cost >= 0);
		}
		for (int id = 31091; id <= 31097; id++)
		{
			long cost = StyleAcquisition.treadsAcquisition(id, out, lv, owned);
			if (cost > 0)
			{
				out.put(id, cost);
			}
		}
	}

	/** Gear that needs a first charge before it does anything. */
	private static void addCharged(Map<Integer, Long> out, Levels lv, Set<Integer> owned)
	{
		for (int id : List.of(20714, 25574, 30064))
		{
			int tome = StyleAcquisition.purchaseId(id);
			long book = owned.contains(tome) ? 0 : CraftingLedger.buy(out, tome, 1);
			long cost = CraftingLedger.add(book, StarterCharges.materials(Map.of(OtherStyleOptimizer.tomePage(id), 1), out, lv));
			set(out, id, cost, cost != Long.MAX_VALUE);
		}
		for (int id : List.of(12926, 11905, 12899, 22323, 27275, 34725, 31113, 28585, 22555, 27665, 22550, 27655, 28922))
		{
			long cost = StarterCharges.quote(id, owned, out, lv);
			set(out, id, cost, cost != Long.MAX_VALUE);
		}
		for (int id : List.of(12902, 22296))
		{
			long cost = StaffRecipes.quote(id, owned, out, lv);
			set(out, id, cost, cost != Long.MAX_VALUE);
		}
	}

	private static void set(Map<Integer, Long> out, int id, long cost, boolean known)
	{
		if (known)
		{
			out.put(id, cost);
		}
		else
		{
			out.remove(id);
		}
	}

	/** Potions, runes and charges that melee training uses up. */
	TrainingUpkeep.Prices supplies()
	{
		return new TrainingUpkeep.Prices(
			items.getItemPrice(12695),
			items.getItemPrice(23685),
			items.getItemPrice(2434),
			items.getItemPrice(565),
			items.getItemPrice(22446),
			items.getItemPrice(4151),
			items.getItemPrice(34669),
			items.getItemPrice(561),
			items.getItemPrice(560),
			items.getItemPrice(21820),
			prices(23959, 23956, 4207, 25859, 10142, 10143, 10144, 10145, 28837)
		);
	}
}
