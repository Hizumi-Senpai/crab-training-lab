package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleCandidates.eligibleCandidates;
import static com.keida.ctl.StyleScoring.*;

import com.bestdps.calc.*;
import com.bestdps.data.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.runelite.api.gameval.ItemID;

/** Shorter forms of OtherStyleOptimizer calls, used only by tests. */
final class OtherStyleOptimizerCalls
{

	private OtherStyleOptimizerCalls() {}

	static List<Plan> slotAlternatives(
		Plan base,
		GearSlot slot,
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime
	)
	{
		return OtherStyleOptimizer.slotAlternatives(base, slot, range, lv, owned, prices, budget, potion, prayers, uptime, false);
	}

	static List<Plan> rewardCapeAlternatives(
		Plan base,
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime
	)
	{
		return OtherStyleOptimizer.rewardCapeAlternatives(base, range, lv, owned, prices, budget, potion, prayers, uptime, false);
	}

	static List<State> prune(List<State> states)
	{
		return OtherStyleOptimizer.prune(states, -1L, false, Set.of(), false);
	}

	static double crystalArmourUpkeep(Map<GearSlot, Item> kit, GearCatalog.Levels lv, Map<Integer, Long> prices, double uptime)
	{
		long pieces = crystalArmourPieces(kit);
		int hits = lv.extra.getOrDefault("ctl_crystal_hits", -1);
		if (pieces == 0 || hits == 0 || uptime == 0)
		{
			return 0;
		}
		if (hits < 0)
		{
			return Double.NaN;
		}
		return (pieces * hits * uptime * price(prices, 23959)) / 15000;
	}

	// Compare known alternative charge methods; missing quotes never imply free charges.
	static double ayakCharge(Map<Integer, Long> prices)
	{
		var cost = new TrainingResources.Cost(prices);
		TrainingResources.ayak(cost, 1, prices);
		return cost.total;
	}

	static double chargeCost(Item staff, Item shield, Map<Integer, Long> prices)
	{
		var cost = new TrainingResources.Cost(prices);
		TrainingResources.charge(cost, staff, shield, 1);
		return cost.total;
	}

	static double spellCost(Spell spell, Item staff, Map<Integer, Long> prices)
	{
		return spellCost(spell, staff, null, prices);
	}

	static double spellCost(Spell spell, Item staff, Item shield, Map<Integer, Long> prices)
	{
		var cost = new TrainingResources.Cost(prices);
		TrainingResources.spell(cost, spell, staff, shield, 1);
		return cost.total;
	}

	static List<Plan> search(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime
	)
	{
		return search(range, lv, owned, prices, budget, potion, prayers, uptime, 0, null);
	}

	static List<Plan> search(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int selectedAmmo,
		Spell selectedSpell
	)
	{
		return search(range, lv, owned, prices, budget, potion, prayers, uptime, selectedAmmo, selectedSpell, false);
	}

	static List<Plan> search(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int selectedAmmo,
		Spell selectedSpell,
		boolean allowLevels
	)
	{
		return frontier(range, lv, owned, prices, budget, potion, prayers, uptime, selectedAmmo, selectedSpell, allowLevels).at(budget);
	}

	static StyleFrontier frontier(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int selectedAmmo,
		Spell selectedSpell,
		boolean allowLevels
	)
	{
		return OtherStyleOptimizer.frontier(
			range,
			lv,
			owned,
			prices,
			budget,
			potion,
			prayers,
			uptime,
			selectedAmmo,
			selectedSpell,
			allowLevels,
			new XpSearchGuard()
		);
	}

	/** The slow way: every weapon on its own, no effect left out, every kit fully scored. */
	static StyleFrontier reference(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> quotes,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int selectedAmmo,
		Spell selectedSpell,
		boolean allowLevels
	)
	{
		var guard = new XpSearchGuard(Long.MAX_VALUE, Long.MAX_VALUE);
		var prices = scenarioPrices(quotes, owned, selectedSpell, lv);
		var candidates = StyleCandidates.eligibleCandidates(range, lv, owned, prices, budget, allowLevels);
		var out = new ArrayList<List<Plan>>();
		for (var w : candidates.by.getOrDefault(GearSlot.WEAPON, List.of()))
		{
			long cost = candidates.costs.get(w);
			if (cost > budget || (defenceTraining(lv) && w.salamander()) || (w.selfAmmo() && selectedAmmo != 0) || (w.powered() && selectedSpell != null))
			{
				continue;
			}
			var attacks = new ArrayList<Map.Entry<Item, Spell>>();
			if ((range && !w.selfAmmo()) || w.salamander())
			{
				for (var ammo : StyleIndex.of(range).projectiles(w))
				{
					if (candidates.costs.containsKey(ammo) && (!range || selectedAmmo == 0 || ammo.id == selectedAmmo))
					{
						attacks.add(new AbstractMap.SimpleEntry<>(ammo, null));
					}
				}
			}
			else if (range || w.powered())
			{
				attacks.add(new AbstractMap.SimpleEntry<>(null, null));
			}
			else
			{
				for (var spell : StyleIndex.casts(w, lv, selectedSpell))
				{
					attacks.add(new AbstractMap.SimpleEntry<>(null, spell));
				}
			}
			var changes = new ArrayList<Plan>();
			Plan best = null;
			for (var state : accessories(w, -1, cost, true, range, lv, owned, prices, budget, CraftingLedger.active(lv), candidates, guard))
			{
				for (var attack : attacks)
				{
					var kit = attack.getKey() == null ? state : state.add(attack.getKey(), 0, range);
					var plan = score(kit.kit, range, lv, potion, prayers, uptime, attack.getValue(), state.cost, prices, allowLevels);
					if (better(plan, best))
					{
						best = plan;
						StyleFrontier.append(changes, plan);
					}
				}
			}
			if (best != null)
			{
				out.add(changes);
			}
		}
		return new StyleFrontier(budget, out);
	}
}
