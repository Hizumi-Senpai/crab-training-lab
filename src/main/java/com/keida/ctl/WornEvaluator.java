package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleScoring.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;

/** Pure one-kit path. No bank, price-based equipment selection or global optimizer. */
final class WornEvaluator
{
	enum Status
	{
		MODELED,
		PARTIAL,
		NO_LEGAL_SETUP,
	}

	// Items that only count when they're worn; no search ever suggests them.
	private static final class Raw
	{
		static final Map<Integer, Item> ACCESSORIES = load("worn-accessory-stats.tsv");
	}

	final Status status;
	final Plan plan;
	final String description;

	private WornEvaluator(Plan plan, List<String> omitted, String detail)
	{
		this.plan = plan;
		status = plan == null ? Status.NO_LEGAL_SETUP : omitted.isEmpty() ? Status.MODELED : Status.PARTIAL;
		description = detail + (omitted.isEmpty() ? "" : "<br>Not fully counted: " + String.join(", ", omitted));
	}

	static WornEvaluator evaluate(
		EquipmentSnapshot snap,
		boolean range,
		GearCatalog.Levels lv,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int choice,
		Spell selected,
		Map<Integer, Long> quotes
	)
	{
		var kit = new EnumMap<GearSlot, Item>(GearSlot.class);
		var omitted = new ArrayList<String>();
		int primary = snap.ammo;
		if (snap.wornSlots.isEmpty())
		{
			// Legacy snapshots have only IDs, including the physical ammo.
			for (int id : new TreeSet<>(snap.worn))
			{
				var item = ITEMS.get(id);
				if (item == null || !item.eligible(lv, range))
				{
					var raw = observedAccessory(id, null);
					if (raw != null)
					{
						kit.put(raw.slot, raw);
						omitted.add(name(id) + " (stats only)");
					}
					else if (!BLESSINGS.containsKey(id))
					{
						omitted.add(name(id));
					}
					continue;
				}
				if (item.slot == GearSlot.AMMO)
				{
					if (primary == 0)
					{
						primary = id;
					}
					continue;
				}
				if (item.eligible(lv, range))
				{
					kit.put(item.slot, item);
				}
				else
				{
					omitted.add(name(id));
				}
			}
		}
		else
		{
			for (var entry : new TreeMap<>(snap.wornSlots).entrySet())
			{
				var slot = GearSlot.valueOf(entry.getKey().name());
				int id = entry.getValue();
				var item = range && slot == GearSlot.WEAPON ? THROWN.getOrDefault(id, ITEMS.get(id)) : ITEMS.get(id);
				if (item != null && item.slot == slot && item.eligible(lv, range))
				{
					kit.put(slot, item);
				}
				else
				{
					var raw = observedAccessory(id, slot);
					if (raw != null)
					{
						kit.put(slot, raw);
						omitted.add(name(id) + " (stats only)");
					}
					else
					{
						omitted.add(name(id));
					}
				}
			}
		}
		var w = kit.get(GearSlot.WEAPON);
		if (w == null)
		{
			return new WornEvaluator(null, List.of(), range ? "You are not wearing a Ranged weapon." : "You are not wearing a Magic weapon.");
		}
		for (var slot : new ArrayList<>(kit.keySet()))
		{
			var item = kit.get(slot);
			if (supportsWeapon(item, w, range))
			{
				continue;
			}
			var raw = observedAccessory(item.id, slot);
			if (raw != null)
			{
				kit.put(slot, raw);
				omitted.add(name(item.id) + " (stats only)");
			}
			else
			{
				kit.remove(slot);
				omitted.add(name(item.id));
			}
		}
		String supply = "";
		if (range && w.blowpipe())
		{
			var dart =
				choice == 0
					? ITEMS.values()
							.stream()
							.filter(a -> a.slot == GearSlot.AMMO && a.eligible(lv, true) && compatibleAmmo(a, w))
							.max(Comparator.comparingInt(a -> a.gear.getBonuses().getRangedStrength()))
							.orElse(null)
					: ITEMS.get(choice);
			if (dart == null || !compatibleAmmo(dart, w))
			{
				return new WornEvaluator(null, omitted, "No compatible dart");
			}
			kit.put(GearSlot.AMMO, dart);
			supply = "<br>Assumed loaded darts";
		}
		else if ((range || w.salamander()) && !w.selfAmmo())
		{
			var ammo = wornProjectile(w, kit.get(GearSlot.CAPE), primary, lv.get("ctl_quiver_ammo_id"), choice);
			if (ammo == null)
			{
				return new WornEvaluator(null, omitted, "Check worn ammo or fuel");
			}
			kit.put(GearSlot.AMMO, ammo);
			supply = ammo.id == primary ? "<br>Equipped projectile" : "<br>Quiver secondary ammo";
		}
		if (primary != 0 && !BLESSINGS.containsKey(primary) && !kit.containsKey(GearSlot.AMMO))
		{
			omitted.add(name(primary));
		}
		Plan best = null;
		if (range || w.powered())
		{
			if (range || selected == null)
			{
				best = score(kit, range, lv, potion, prayers, uptime, null, 0, quotes);
			}
		}
		else
		{
			supply = "<br>Assumed spell";
			for (var spell : Spell.values())
			{
				if (selected != null ? spell != selected : spell.manualSupply() || spell.manualCast(w))
				{
					continue;
				}
				var next = score(kit, false, lv, potion, prayers, uptime, spell, 0, quotes);
				if (better(next, best))
				{
					best = next;
				}
			}
		}
		return new WornEvaluator(
			best,
			omitted,
			best == null
				? "No legal worn setup for selection"
				: "Worn · modeled estimate" + supply + (potion || prayers != PrayerBonuses.NONE || lv.has("ctl_atlatl_boost") ? "<br>Assumed boosts" : "")
		);
	}

	private static Item observedAccessory(int id, GearSlot slot)
	{
		var item = Raw.ACCESSORIES.get(id);
		return item != null && (slot == null || item.slot == slot) ? item : null;
	}

	private static String name(int id)
	{
		return ITEMS.containsKey(id) ? ITEMS.get(id).label() : GearCatalog.ITEMS.containsKey(id) ? GearCatalog.ITEMS.get(id).name : "item " + id;
	}
}
