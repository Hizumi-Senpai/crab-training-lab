package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.OWNED_QUEST_PROJECTILES;
import static com.keida.ctl.StyleAcquisition.*;

import com.bestdps.data.GearSlot;
import com.keida.ctl.OtherStyleOptimizer.Item;
import java.util.*;
import net.runelite.api.gameval.ItemID;

/** The items a search may choose from, with their prices. */
final class StyleCandidates
{
	private StyleCandidates() {}

	/** Shared eligibility, price and ownership policy. Prices must be scenario-adjusted. */
	static final class Candidates
	{
		final Map<GearSlot, List<Item>> by;
		final Map<Item, Long> costs;

		Candidates(Map<GearSlot, List<Item>> by, Map<Item, Long> costs)
		{
			this.by = by;
			this.costs = costs;
		}
	}

	static Candidates eligibleCandidates(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean allowLevels
	)
	{
		if (budget < 0)
		{
			throw new IllegalArgumentException("negative budget");
		}
		var by = new EnumMap<GearSlot, List<Item>>(GearSlot.class);
		var index = StyleIndex.of(range);
		var ordered = new ArrayList<>(index.ordered);
		if (allowLevels)
		{
			ordered.sort(Comparator.comparing((Item i) -> !i.eligible(lv, range)));
		}
		var unitCosts = new HashMap<Item, Long>();
		for (var i : ordered)
		{
			if (i.previewEligible(lv, range, allowLevels))
			{
				long c = acquisition(i, owned, prices, lv);
				int id = i.id;
				// Ordinary ammunition counts as supplies, not gear. Quest ammunition has to be owned.
				if (
					(i.slot == GearSlot.AMMO && !OWNED_QUEST_PROJECTILES.contains(id)) ||
					owns(owned, id) ||
					((!i.ownedOnly() || (crystalComponent(id) && owned.contains(inactiveCrystal(id)))) &&
						budget > 0 &&
						c != Long.MAX_VALUE &&
						c <= budget &&
						(!i.thrown() || prices.getOrDefault(id, 0L) > 0))
				)
				{
					by.computeIfAbsent(i.slot, k -> new ArrayList<>()).add(i);
					unitCosts.put(i, c);
				}
			}
		}
		for (var row : by.values())
		{
			if (row.stream().anyMatch(i -> pinned(i, lv)))
			{
				row.removeIf(i -> !pinned(i, lv));
			}
		}
		if (range)
		{
			keepSavingAmmo(by.getOrDefault(GearSlot.CAPE, List.of()));
		}
		if (forced(by, GearSlot.SHIELD, lv) && by.containsKey(GearSlot.WEAPON))
		{
			by.get(GearSlot.WEAPON).removeIf(i -> i.gear.isTwoHanded());
		}
		return new Candidates(by, unitCosts);
	}

	/** With an Ava's device at hand, the bit of accuracy on a mixed hide cape isn't worth losing the ammunition. */
	private static void keepSavingAmmo(List<Item> capes)
	{
		if (capes.stream().anyMatch(OtherStyleOptimizer::savesAmmo))
		{
			capes.removeIf(i -> i.id == ItemID.HIDE_CAPE);
		}
	}

	private static boolean pinned(Item i, GearCatalog.Levels lv)
	{
		return i.id == Pins.at(lv, i.slot);
	}

	/** A pinned item must be worn, so its slot may not stay empty. */
	static boolean forced(Map<GearSlot, List<Item>> by, GearSlot slot, GearCatalog.Levels lv)
	{
		return (
			by.containsKey(slot) &&
			by
				.get(slot)
				.stream()
				.anyMatch(i -> pinned(i, lv))
		);
	}
}
