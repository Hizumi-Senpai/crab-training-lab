package com.keida.ctl;

import static com.keida.ctl.StyleAcquisition.*;

import com.bestdps.data.GearSlot;
import com.keida.ctl.GearCatalog.Levels;
import java.util.*;

/** What a kit costs when its items are made from shared materials. A material the player has is only counted once. */
final class CraftingLedger
{
	static final int TEARS = 31111,
		SHARDS = 23962,
		ARMOUR_SEED = 23956,
		ENHANCED_SEED = 25859;
	static final Set<Integer> TRACKED = Set.of(
		TEARS,
		SHARDS,
		ARMOUR_SEED,
		ENHANCED_SEED,
		4207,
		556,
		558,
		560,
		562,
		565,
		566,
		554,
		555,
		557,
		561,
		9075,
		12934,
		21820,
		20718,
		25578,
		30068,
		28931,
		28924,
		22446,
		34669
	);
	static final String ACTIVE = "ctl_material_ledger";

	static boolean active(Levels lv)
	{
		return lv.has(ACTIVE);
	}

	/** Only what a recipe could use. Otherwise every rune spent would restart the searches. */
	static Map<Integer, Integer> useful(Map<Integer, Integer> counts)
	{
		var out = new HashMap<Integer, Integer>();
		counts.forEach((id, qty) -> out.put(id, Math.min(qty, id == TEARS ? 25_000 : id == SHARDS || id == 21820 ? 1_001 : 250)));
		return out;
	}

	static boolean recipe(int id)
	{
		return treadsMask(id) > 0 || id == 31106 || crystalComponent(id) || id == 31113;
	}

	static long cost(Map<GearSlot, OtherStyleOptimizer.Item> kit, Set<Integer> owned, Map<Integer, Long> prices, Levels lv)
	{
		long total = 0;
		int boots = 0;
		boolean gloves = false,
			eye = false;
		var crystal = new ArrayList<Integer>();
		for (var i : kit.values())
		{
			int id = i.id;
			if (i.slot == GearSlot.AMMO || i.thrown() || owns(owned, id))
			{
				continue;
			}
			if (id == 31113 && (owned.contains(31115) || prices.getOrDefault(31115, 0L) > 0))
			{
				eye = true;
				continue;
			}
			if (i.ownedOnly() && !(crystalComponent(id) && owned.contains(inactiveCrystal(id))))
			{
				return Long.MAX_VALUE;
			}
			if (treadsMask(id) > 0)
			{
				boots = id;
				continue;
			}
			if (id == 31106)
			{
				gloves = true;
				continue;
			}
			if (crystalComponent(id))
			{
				crystal.add(id);
				continue;
			}
			long p = prices.getOrDefault(id, -1L);
			if (p < 0 || (p == 0 && !knownZero(id)))
			{
				return Long.MAX_VALUE;
			}
			total = add(total, p);
		}
		long shared = bootsAndGloves(boots, gloves, owned, prices, lv);
		if (eye)
		{
			long base = owned.contains(31115) ? 0 : buy(prices, 31115, 1);
			long rune = StarterCharges.materials(Map.of(560, 2, 562, 1), prices, lv);
			int available = count(lv, TEARS);
			long tear = add(bootsAndGloves(boots, gloves, owned, prices, lv, 1), buy(prices, TEARS, available > 0 ? 0 : 1));
			shared = add(base, Math.min(add(shared, rune), tear));
		}
		return add(add(total, shared), crystals(crystal, owned, prices, lv));
	}

	static long bootsAndGloves(int boots, boolean gloves, Set<Integer> owned, Map<Integer, Long> prices, Levels lv)
	{
		return bootsAndGloves(boots, gloves, owned, prices, lv, 0);
	}

	static long bootsAndGloves(int boots, boolean gloves, Set<Integer> owned, Map<Integer, Long> prices, Levels lv, int reservedTears)
	{
		int tears = Math.max(0, count(lv, TEARS) - reservedTears);
		long direct = add(treads(boots, owned, prices, lv, tears), gloves ? buy(prices, 31106, 1) : 0);
		if (!gloves || !owned.contains(31109) || !CraftingFacts.canCraftGloves(lv))
		{
			return direct;
		}
		// All tears cost the same, so it doesn't matter which item gets them first.
		long craft = owned.contains(19544) ? 0 : buy(prices, 19544, 1);
		craft = add(craft, buy(prices, TEARS, Math.max(0, CraftingFacts.GLOVE_TEARS - tears)));
		craft = add(craft, treads(boots, owned, prices, lv, Math.max(0, tears - CraftingFacts.GLOVE_TEARS)));
		return Math.min(direct, craft);
	}

	static int count(Levels lv, int id)
	{
		return Math.max(0, lv.get(key(id)));
	}

	static String key(int id)
	{
		return "ctl_material_" + id;
	}

	static long treads(int id, Set<Integer> owned, Map<Integer, Long> prices, Levels lv, int tears)
	{
		if (id == 0)
		{
			return 0;
		}
		int mask = treadsMask(id);
		if (mask <= 0 || !CraftingFacts.canUpgradeTreads(lv))
		{
			return Long.MAX_VALUE;
		}
		long best = Long.MAX_VALUE;
		for (int base : CraftingFacts.TREAD_STATES)
		{
			int installed = treadsMask(base);
			if ((installed & mask) != installed || (base != 31088 && !owned.contains(base)))
			{
				continue;
			}
			int missing = mask & ~installed;
			long cost = owned.contains(base) ? 0 : buy(prices, 31088, 1);
			for (int j = 0; j < 3; j++)
			{
				if ((missing & (1 << j)) != 0)
				{
					int boot = CraftingFacts.componentBoot(j);
					cost = add(cost, owned.contains(boot) ? 0 : buy(prices, boot, 1));
				}
			}
			cost = add(cost, buy(prices, TEARS, Math.max(0, CraftingFacts.tears(missing) - tears)));
			best = Math.min(best, cost);
		}
		return best;
	}

	static long crystals(Collection<Integer> ids, Set<Integer> owned, Map<Integer, Long> prices, Levels lv)
	{
		int seeds = 0,
			enhanced = 0,
			shards = 0;
		for (int id : ids)
		{
			// A depleted item needs one shard, not a second set of seeds or creation fees.
			if (inactiveCrystal(id) > 0 && owned.contains(inactiveCrystal(id)))
			{
				shards++;
				continue;
			}
			var recipe = CraftingFacts.Crystal.of(id);
			if (recipe == null)
			{
				return Long.MAX_VALUE;
			}
			if (recipe.seed == ENHANCED_SEED)
			{
				enhanced += recipe.seeds;
			}
			else
			{
				seeds += recipe.seeds;
			}
			shards += recipe.shards(lv);
		}
		long cost = buy(prices, ARMOUR_SEED, Math.max(0, seeds - count(lv, ARMOUR_SEED)));
		cost = add(cost, buy(prices, ENHANCED_SEED, Math.max(0, enhanced - Math.max(count(lv, ENHANCED_SEED), owned.contains(ENHANCED_SEED) ? 1 : 0))));
		int deficit = Math.max(0, shards - count(lv, SHARDS));
		if (deficit > 0)
		{
			// Same documented prorated enhanced teleport seed exchange valuation as before.
			long raw = buy(prices, 23959, deficit);
			cost = add(cost, raw == Long.MAX_VALUE ? raw : raw / 150 + (raw % 150 == 0 ? 0 : 1));
		}
		return cost;
	}

	static long add(long a, long b)
	{
		return a < 0 || b < 0 || a == Long.MAX_VALUE || b == Long.MAX_VALUE || a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
	}

	static long buy(Map<Integer, Long> prices, int id, int qty)
	{
		if (qty <= 0)
		{
			return 0;
		}
		long p = prices.getOrDefault(id, 0L);
		if (p <= 0 || p > Long.MAX_VALUE / qty)
		{
			return Long.MAX_VALUE;
		}
		return p * qty;
	}

	/**
	 * Material counts, never saved. Outside the bank, what leaves the inventory is subtracted and withdrawals aren't
	 * counted twice.
	 */
	static final class Snapshot
	{
		private Map<Integer, Integer> combined = Map.of(),
			previousInventory = Map.of();
		private boolean scanned;

		Map<Integer, Integer> update(Map<Integer, Integer> bank, Map<Integer, Integer> inventory, boolean scan, boolean forget)
		{
			if (forget)
			{
				scanned = false;
			}
			if (scan && !forget)
			{
				scanned = true;
			}
			var out = new HashMap<Integer, Integer>();
			for (int id : TRACKED)
			{
				int inv = inventory.getOrDefault(id, 0);
				int value =
					scan && !forget
						? (int) Math.min(Integer.MAX_VALUE, (long) bank.getOrDefault(id, 0) + inv)
						: !scanned
							? inv
							: Math.max(inv, combined.getOrDefault(id, 0) - Math.max(0, previousInventory.getOrDefault(id, 0) - inv));
				if (value > 0)
				{
					out.put(id, value);
				}
			}
			combined = Map.copyOf(out);
			previousInventory = Map.copyOf(inventory);
			return combined;
		}

		void reset()
		{
			combined = Map.of();
			previousInventory = Map.of();
			scanned = false;
		}
	}
}
