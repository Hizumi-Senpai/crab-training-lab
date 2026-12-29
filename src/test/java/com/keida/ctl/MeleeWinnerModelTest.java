package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

/** Guards the shortcut used by MeleeWinnerSearch. For every melee catalog
 * item, arbitrary legal kits must get the same XP, running cost, prayer time
 * and capital from the additive projection as from the full scorer. A new
 * item with an unrepresented effect fails here. */
public class MeleeWinnerModelTest
{

	private static boolean near(double a, double b)
	{
		return (Double.isNaN(a) && Double.isNaN(b)) || WinnerSearch.near(a, b);
	}

	private static final class Kit
	{

		final List<BudgetOptimizer.Choice> items = new ArrayList<>();
		long cost, repair;
		int accuracy, damage, guard, prayer, flags;

		Kit(MeleeWinnerSearch.Swing s)
		{
			items.add(s.weapon);
			cost = s.cost;
		}

		void add(WinnerSearch.Choice<BudgetOptimizer.Choice> c)
		{
			cost += c.cost;
			accuracy += c.accuracy;
			damage += c.damage;
			guard += c.guard;
			prayer += c.prayer;
			repair += c.repair;
			flags |= c.flags;
			if (c.first != null)
			{
				items.add(c.first);
			}
		}
	}

	@Test
	public void projectionMatchesFullScorerForEveryItem()
	{
		var g = new Random(8);
		var seen = new HashSet<Integer>();
		long kits = 0;
		var prices = MeleeFixture.prices(350);
		// Every entry gets quotes, so none is hidden by an owned equivalent.
		for (int scenario = 0; scenario < 6; scenario++)
		{
			var f = new MeleeFixture(50 + scenario, 0, 1, Set.of());
			var boost = CrabOptimizer.Boost.values()[new int[] { 0, 1, 6, 13, 17, 19 }[scenario]];
			boolean wrench = scenario % 2 == 1;
			var lv = MeleeFixture.levels(
				scenario == 2 ? 60 : 99,
				scenario == 3 ? 55 : 99,
				Map.of("dharok_hp", scenario % 2 == 0 ? 1 : 40, "ctl_soulreaper_stacks", scenario % 6)
			);
			var search = new MeleeWinnerSearch(
				f.owned,
				f.ids,
				f.quotes,
				lv,
				TrainingMath.Skill.values()[scenario % 3],
				true,
				.9,
				boost,
				Long.MAX_VALUE,
				true,
				prices,
				scenario * 10,
				Long.MAX_VALUE,
				1,
				true,
				wrench
			);
			var swings = search.attacks();
			var rows = new HashMap<List<Object>, List<List<WinnerSearch.Choice<BudgetOptimizer.Choice>>>>();
			var sets = EnumSet.noneOf(MeleeWinnerSearch.SetBonus.class);
			for (var s : swings)
			{
				sets.add(s.set);
				var choices = rows.computeIfAbsent(s.slotKey(), k -> s.choices());
				for (int n = 0; n < 2; n++)
				{
					var kit = new Kit(s);
					for (var row : choices)
					{
						kit.add(row.get(g.nextInt(row.size())));
					}
					check(s, kit, swings, lv, TrainingMath.Skill.values()[scenario % 3], boost, prices, scenario * 10, wrench);
					kits++;
					kit.items.forEach(i -> seen.add(i.gear.entry.id));
				}
			}
			assertEquals("set cases", EnumSet.allOf(MeleeWinnerSearch.SetBonus.class), sets);
			// Full Void is rare in random draws. Wear it wherever a case allows,
			// or as much of it as a case without the bonus permits.
			for (var s : swings)
			{
				if (s.set == MeleeWinnerSearch.SetBonus.NONE && (s.offenceCosts || s.bulwark || seen.size() % 7 == 0))
				{
					var kit = new Kit(s);
					for (var row : rows.get(s.slotKey()))
					{
						var pick = row.get(g.nextInt(row.size()));
						for (var c : row)
						{
							if (c.first != null && MeleeWinnerSearch.SetBonus.VOID.has(c.first.gear.entry))
							{
								pick = c;
							}
						}
						kit.add(pick);
					}
					check(s, kit, swings, lv, TrainingMath.Skill.values()[scenario % 3], boost, prices, scenario * 10, wrench);
					kits++;
				}
			}
			if (scenario == 0)
			{
				for (var s : swings)
				{
					// Guarantee every accessory is used, not merely likely drawn.
					var choices = rows.get(s.slotKey());
					for (var row : choices)
					{
						for (var c : row)
						{
							if (c.first != null && seen.add(c.first.gear.entry.id))
							{
								var kit = new Kit(s);
								for (var other : choices)
								{
									kit.add(other == row ? c : other.get(g.nextInt(other.size())));
								}
								check(s, kit, swings, lv, TrainingMath.Skill.values()[0], boost, prices, 0, wrench);
								kits++;
							}
						}
					}
				}
			}
		}
		// Same-scoring weapon copies are merged, so compare weapons by name.
		var names = new HashSet<String>();
		for (int id : seen)
		{
			names.add(ITEMS.get(id).name);
		}
		var missing = new TreeSet<String>();
		for (var e : ITEMS.values())
		{
			if (
				!names.contains(e.name) &&
				(e.slot != Slot.WEAPON ||
					e.styles
						.stream()
						.anyMatch(
							x ->
								x.stance.share(TrainingMath.Skill.ATTACK) > 0 ||
								x.stance.share(TrainingMath.Skill.STRENGTH) > 0 ||
								x.stance.share(TrainingMath.Skill.DEFENCE) > 0
						))
			)
			{
				missing.add(e.name);
			}
		}
		assertEquals("Melee items never compared with the full scorer", Set.of(), missing);
		System.out.println("melee projection checked " + kits + " kits");
	}

	private static void check(
		MeleeWinnerSearch.Swing s,
		Kit k,
		List<MeleeWinnerSearch.Swing> swings,
		Levels lv,
		TrainingMath.Skill skill,
		CrabOptimizer.Boost boost,
		TrainingUpkeep.Prices prices,
		double fixed,
		boolean wrench
	)
	{
		var gear = new ArrayList<CrabOptimizer.Gear>();
		int prayer = 0;
		boolean restore = wrench;
		long cost = 0;
		for (var c : k.items)
		{
			gear.add(c.gear);
			prayer += c.gear.prayer;
			restore |= PrayerSupply.equippedBoost(c.gear.entry.id);
			cost += c.price;
		}
		String label =
			s.style +
			" " +
			s.set +
			" gap" +
			s.voidGap +
			" " +
			gear
				.stream()
				.map(x -> x.entry.name + "#" + x.entry.id)
				.collect(java.util.stream.Collectors.toList());
		var r = CrabOptimizer.score(gear, s.style, lv, skill, .9, boost);
		assertEquals("capital " + label, cost, k.cost);
		double xp = s.xp(k.flags, k.accuracy, k.damage, k.guard);
		// A kit that happens to complete a set is undervalued here, but its
		// own set case must value the identical kit exactly.
		if (!near(xp, r.xp))
		{
			assertTrue("xp " + xp + " vs " + r.xp + " " + label, xp < r.xp && setCaseCovers(s, k, swings, r.xp));
			assertFalse("cost " + label, s.offenceCosts);
		}
		int drain = PrayerSustain.meleeDrain(boost),
			points = lv.extra.get("prayer");
		assertTrue("prayer " + label, near(PrayerSustain.minutes(points, drain, prayer), s.minutes(k.prayer)));
		double upkeep = TrainingUpkeep.melee(r, prices, .9) + fixed + PrayerSupply.gpPerHour(prices.prayer, points, drain, prayer, restore);
		assertTrue(
			"upkeep " + upkeep + " vs " + s.upkeep(k.repair, k.prayer, k.flags, k.accuracy, k.damage) + " " + label,
			near(
				Double.isFinite(upkeep) ? upkeep : Double.POSITIVE_INFINITY,
				s.upkeep(k.repair, k.prayer, k.flags | (wrench ? WinnerSearch.RESTORE : 0), k.accuracy, k.damage)
			)
		);
	}

	private static boolean setCaseCovers(MeleeWinnerSearch.Swing a, Kit k, List<MeleeWinnerSearch.Swing> swings, double xp)
	{
		for (var b : swings)
		{
			if (
				b.set != MeleeWinnerSearch.SetBonus.NONE &&
				b.weapon == a.weapon &&
				b.style == a.style &&
				b.set.pieces
					.keySet()
					.stream()
					.allMatch(slot -> k.items.stream().anyMatch(i -> i.gear.entry.slot == slot && b.set.has(i.gear.entry))) &&
				near(b.xp(k.flags, k.accuracy, k.damage, k.guard), xp)
			)
			{
				return true;
			}
		}
		return false;
	}
}
