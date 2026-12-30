package com.keida.ctl;

import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import com.keida.ctl.OtherStyleOptimizer.Item;
import com.keida.ctl.StyleWinnerSearch.SetBonus;
import com.keida.ctl.StyleWinnerSearch.StyleAttack;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.Test;

/** Guards the shortcut used by the Ranged and Magic winner searches. For
 * every item in the catalog, arbitrary legal kits must get the same XP,
 * running cost, prayer time and capital from the additive projection as from
 * the full scorer. A new item with an unrepresented effect fails here. */
public class StyleWinnerModelTest
{
	private static boolean near(double a, double b)
	{
		return (Double.isNaN(a) && Double.isNaN(b)) || WinnerSearch.near(a, b);
	}

	private static final class Kit
	{
		final EnumMap<GearSlot, Item> items = new EnumMap<>(GearSlot.class);
		long cost, repair;
		int accuracy, damage, guard, prayer, flags;

		Kit(StyleAttack a)
		{
			cost = a.cost;
			items.put(GearSlot.WEAPON, a.weapon);
			if (a.ammo != null)
			{
				items.put(GearSlot.AMMO, a.ammo);
			}
		}

		void add(WinnerSearch.Choice<Item> c)
		{
			cost = CraftingLedger.add(cost, c.cost);
			accuracy += c.accuracy;
			damage += c.damage;
			guard += c.guard;
			prayer += c.prayer;
			repair += c.repair;
			flags |= c.flags;
			for (var i : new Item[] { c.first, c.second })
			{
				if (i != null)
				{
					items.put(i.gear.getSlot(), i);
				}
			}
		}
	}

	@Test
	public void magicProjectionMatchesFullScorerForEveryItem()
	{
		check(false);
	}

	@Test
	public void rangedProjectionMatchesFullScorerForEveryItem()
	{
		check(true);
	}

	private static void check(boolean range)
	{
		var g = new Random(4);
		var expected = catalog(range)
			.stream()
			.map(i -> i.gear.getId())
			.collect(Collectors.toSet());
		var unseen = new HashSet<>(expected);
		long kits = 0;
		for (int scenario : new int[] { 0, 1, 4, 7 })
		{
			boolean charge = (scenario & 1) != 0,
				defence = scenario == 7,
				potion = (scenario & 4) != 0,
				low = scenario == 4;
			var extra = new HashMap<String, Integer>();
			for (var i : catalog(range))
			{
				for (String k : i.extra.keySet())
				{
					extra.put(k, 99);
				}
			}
			for (String k : List.of(
				"ancient",
				"kingdom",
				"underground_pass",
				"ctl_god_1",
				"ctl_god_2",
				"ctl_god_3",
				"fragment_fire",
				"fragment_water",
				"fragment_earth",
				"fragment_air"
			))
			{
				extra.put(k, 1);
			}
			for (String k : List.of("prayer", "slayer", "crafting", "smithing", "runecraft"))
			{
				extra.put(k, 99);
			}
			extra.put("ctl_god_charge", charge ? 1 : 0);
			if (defence)
			{
				extra.put("ctl_defence_training", 1);
			}
			extra.put("ctl_crystal_hits", new int[] { 120, -1, 0, 0, 400, 0, 0, 55 }[scenario]);
			extra.put("ctl_quiver_recovery", scenario == 0 ? 0 : scenario == 1 ? 72 : 80);
			extra.put("ctl_skillcape_vorkath", scenario & 1);
			extra.put("kandarin_hard", scenario & 1);
			extra.put("ctl_atlatl_boost", scenario & 1);
			extra.put("ctl_chin_distance", 1 + scenario);
			extra.put("ctl_ruby_low_hp", low ? 1 : 0);
			extra.put(CraftingLedger.ACTIVE, scenario % 3 == 0 ? 0 : 1);
			extra.put(CraftingLedger.key(CraftingLedger.TEARS), 7000);
			extra.put(CraftingLedger.key(CraftingLedger.SHARDS), 130);
			var lv = low ? new GearCatalog.Levels(70, 70, 60, 70, 72, 70, extra) : new GearCatalog.Levels(99, 99, 99, 99, 99, 99, extra);
			var prices = new HashMap<Integer, Long>();
			for (var i : catalog(range))
			{
				prices.put(i.gear.getId(), 1000L + g.nextInt(900_000));
			}
			for (int id : new TreeSet<>(OtherStyleOptimizer.ITEMS.keySet()))
			{
				prices.putIfAbsent(id, 5L + g.nextInt(900));
			}
			for (int id : new TreeSet<>(OtherStyleOptimizer.SUPPLIES))
			{
				prices.put(id, 5L + g.nextInt(700));
			}
			prices.put(23956, 900_000L);
			prices.put(25859, 40_000_000L);
			var owned = new HashSet<Integer>(Set.of(31109, 23977, 22947));
			for (var i : catalog(range))
			{
				if (!StyleAcquisition.crystalComponent(i.gear.getId()) && (i.ownedOnly() || g.nextInt(8) == 0))
				{
					owned.add(i.gear.getId());
				}
			}
			if (scenario == 1)
			{
				// Next to an Ava's device, a mixed hide cape isn't offered.
				owned.removeIf(id -> OtherStyleOptimizer.savesAmmo(OtherStyleOptimizer.ITEMS.get(id)));
			}
			var search = new StyleWinnerSearch.Query(
				range,
				lv,
				owned,
				prices,
				Long.MAX_VALUE - 1,
				potion,
				PrayerBonuses.NONE,
				.9,
				0,
				null,
				false,
				99,
				12,
				true,
				false,
				0
			).search(Long.MAX_VALUE, 1);
			@SuppressWarnings("unchecked")
			var attacks = (List<StyleAttack>) search.attacks();
			var rows = new HashMap<List<Object>, List<List<WinnerSearch.Choice<Item>>>>();
			assertFalse(attacks.isEmpty());
			for (int pass = 0; pass < 2; pass++)
			{
				for (var a : attacks)
				{
					var choices = rows.computeIfAbsent(a.slotKey(), k -> a.choices());
					if (choices.stream().anyMatch(List::isEmpty) || (pass == 1 && unseen.isEmpty()))
					{
						continue;
					}
					// The second pass guarantees that every item is used.
					var kit = new Kit(a);
					boolean fresh = pass == 0 || unseen.contains(a.weapon.gear.getId());
					for (var row : choices)
					{
						var pick = row.get(g.nextInt(row.size()));
						if (pass == 1)
						{
							for (var c : row)
							{
								for (var i : new Item[] { c.first, c.second })
								{
									if (i != null && unseen.contains(i.gear.getId()))
									{
										pick = c;
										fresh = true;
									}
								}
							}
						}
						kit.add(pick);
					}
					if (!fresh)
					{
						continue;
					}
					check(a, kit, attacks, range, lv, owned, prices, potion);
					kits++;
					kit.items.values().forEach(i -> unseen.remove(i.gear.getId()));
				}
			}
		}
		// Recolours of a crystal piece share its stats; only the cheapest is offered.
		unseen.removeIf(StyleAcquisition::crystalComponent);
		assertEquals("Items never compared with the full scorer", Set.of(), unseen);
		assertTrue(kits > 1000);
		System.out.println((range ? "ranged" : "magic") + " projection checked " + kits + " kits");
	}

	private static void check(
		StyleAttack a,
		Kit k,
		List<StyleAttack> attacks,
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		boolean potion
	)
	{
		String label =
			a.slotKey() +
			" " +
			a.spell +
			" " +
			a.stance +
			" " +
			k.items
				.values()
				.stream()
				.map(i -> i.gear.getName() + "#" + i.gear.getId())
				.collect(Collectors.toList());
		assertEquals("capital " + label, StyleAcquisition.kitCost(k.items, owned, prices, lv), k.cost);
		double xp = a.xp(k.flags, k.accuracy, k.damage, k.guard);
		var plan = StyleScoring.score(k.items, range, lv, potion, PrayerBonuses.NONE, .9, a.spell, 0, prices, false, a.stance);
		if (plan == null)
		{
			assertFalse("scorer rejects " + label, xp > 0);
			return;
		}
		// A kit that happens to complete a set is undervalued here, but its
		// own set case must value the identical kit exactly.
		if (!near(xp, plan.xp))
		{
			assertTrue("xp " + xp + " vs " + plan.xp + " " + label, xp < plan.xp && setCaseCovers(a, k, attacks, plan.xp, range));
		}
		int prayer = OtherStyleOptimizer.freeAmmoSlot(plan, range) ? OtherStyleOptimizer.blessingPrayer(OtherStyleOptimizer.bestBlessing(owned, 0)) : 0;
		boolean restore = false;
		for (var i : k.items.values())
		{
			prayer += i.gear.getBonuses().getPrayer();
			restore |= PrayerSupply.equippedBoost(i.gear.getId());
		}
		assertTrue("prayer " + label, near(PrayerSustain.minutes(99, 12, prayer), a.minutes(k.prayer)));
		double upkeep = plan.upkeep + PrayerSupply.gpPerHour(prices.get(2434), 99, 12, prayer, restore),
			got = a.upkeep(k.repair, k.prayer, k.flags, k.accuracy, k.damage);
		assertTrue("upkeep " + upkeep + " vs " + got + " " + label, near(Double.isFinite(upkeep) ? upkeep : Double.POSITIVE_INFINITY, got));
	}

	private static boolean setCaseCovers(StyleAttack a, Kit k, List<StyleAttack> attacks, double xp, boolean range)
	{
		for (var b : attacks)
		{
			if (
				b.set.ordinal() > a.set.ordinal() &&
				b.weapon == a.weapon &&
				b.ammo == a.ammo &&
				b.spell == a.spell &&
				b.stance == a.stance &&
				b.cost == a.cost &&
				b.fixed.get(GearSlot.SHIELD) == a.fixed.get(GearSlot.SHIELD) &&
				b.fixed.get(GearSlot.CAPE) == a.fixed.get(GearSlot.CAPE) &&
				StyleWinnerSearch.SET_SLOTS.get(b.set).stream().allMatch(k.items::containsKey) &&
				k.items
					.values()
					.stream()
					.allMatch(i -> StyleWinnerSearch.inSet(i, b.set, range)) &&
				near(b.xp(k.flags, k.accuracy, k.damage, k.guard), xp)
			)
			{
				return true;
			}
		}
		return false;
	}

	private static Collection<Item> catalog(boolean range)
	{
		var all = new ArrayList<>(new TreeMap<>(OtherStyleOptimizer.ITEMS).values());
		if (range)
		{
			all.addAll(new TreeMap<>(OtherStyleOptimizer.THROWN).values());
		}
		all.removeIf(i -> !i.matches(range) || i.gear.getSlot() == GearSlot.AMMO);
		return all;
	}
}
