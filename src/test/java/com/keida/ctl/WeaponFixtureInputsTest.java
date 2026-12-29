package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;

/** Export only synthetic legal-profile inputs; external calculator computes the rolls. */
public class WeaponFixtureInputsTest
{

	static GearCatalog.Levels max(Item... items)
	{
		var extra = new HashMap<String, Integer>();
		extra.put("prayer", 99);
		for (Item i : items)
		{
			if (i != null)
			{
				i.extra.forEach((k, v) -> extra.merge(k, v, Math::max));
			}
		}
		return new GearCatalog.Levels(99, 99, 99, 99, 99, 99, extra);
	}

	static Plan scoreKit(Item w, Item a, boolean ranged, Spell spell)
	{
		var kit = new EnumMap<GearSlot, Item>(GearSlot.class);
		kit.put(GearSlot.WEAPON, w);
		if (a != null)
		{
			kit.put(GearSlot.AMMO, a);
		}
		return score(kit, ranged, max(w, a), false, PrayerBonuses.NONE, 1, spell, 0, Map.of());
	}

	static Item weapon(int id, boolean ranged)
	{
		return ranged ? THROWN.getOrDefault(id, ITEMS.get(id)) : ITEMS.get(id);
	}

	private static String row(Plan p, boolean ranged, int target)
	{
		var w = p.kit.get(GearSlot.WEAPON);
		var a = p.kit.get(GearSlot.AMMO);
		String stance = ranged
			? p.result.getAttackType().contains("accurate") || p.result.getAttackType().contains("short fuse")
				? "Accurate"
				: "Rapid"
			: w.salamander()
				? "Defensive"
				: w.powered()
					? "Accurate"
					: "Autocast";
		return String.join(
			"\t",
			ranged ? "ranged" : "magic",
			String.valueOf(target),
			String.valueOf(w.gear.getId()),
			String.valueOf(a == null ? 0 : a.gear.getId()),
			stance,
			p.spell == null ? "-" : p.spell.name(),
			p.spell == null ? "-" : p.spell.stats.getName()
		);
	}

	@Test
	public void exportWeaponAndAmmoInputs() throws Exception
	{
		var rows = new TreeSet<String>();
		for (boolean ranged : new boolean[] { true, false })
		{
			var idx = StyleIndex.of(ranged);
			var coveredAmmo = new HashSet<Integer>();
			for (var w : idx.slot(GearSlot.WEAPON))
			{
				var options = idx.projectiles(w);
				var a = options.isEmpty() ? null : options.get(0);
				Plan p = scoreKit(
					w,
					a,
					ranged,
					ranged || w.powered() ? null : Set.of(9013, 21276).contains(w.gear.getId()) ? Spell.GHOSTLY_GRASP : Spell.FIRE_SURGE
				);
				if (p != null)
				{
					rows.add(row(p, ranged, w.gear.getId()));
					if (a != null)
					{
						rows.add(row(p, ranged, a.gear.getId()));
						coveredAmmo.add(a.gear.getId());
					}
				}
			}
			for (var a : idx.slot(GearSlot.AMMO))
			{
				if (coveredAmmo.contains(a.gear.getId()))
				{
					continue;
				}
				for (var w : idx.slot(GearSlot.WEAPON))
				{
					if (!idx.projectiles(w).contains(a))
					{
						continue;
					}
					var p = scoreKit(
						w,
						a,
						ranged,
						ranged || w.powered() ? null : Set.of(9013, 21276).contains(w.gear.getId()) ? Spell.GHOSTLY_GRASP : Spell.FIRE_SURGE
					);
					if (p != null)
					{
						rows.add(row(p, ranged, a.gear.getId()));
						break;
					}
				}
			}
		}
		var output = new ArrayList<String>();
		output.add("style\ttarget\tweapon\tammo\tstance\tspell\tspell_name");
		output.addAll(rows);
		Files.createDirectories(Path.of("build/reports"));
		Files.write(Path.of("build/reports/ctl-weapon-inputs.tsv"), output);
		assertTrue(rows.size() > 300);
	}
}
