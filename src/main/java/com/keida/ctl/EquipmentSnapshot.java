package com.keida.ctl;

import com.keida.ctl.GearCatalog.Slot;
import java.util.*;
import java.util.stream.Collectors;

/** Live containers plus optional remembered bank snapshot; no account names. */
final class EquipmentSnapshot
{
	final Set<Integer> bank, worn, inventory;
	final boolean bankScanned;
	final long bankTimestamp;
	final boolean rememberedBank;
	final Map<Slot, Integer> wornSlots;
	final int ammo;
	final boolean neutralAmmo;
	final Map<Integer, Long> carriedSupplies;
	/** In the rune pouch and the quiver. */
	final Map<Integer, Long> stored;
	final boolean carriedSuppliesKnown;

	EquipmentSnapshot(Set<Integer> bank, Set<Integer> worn, Set<Integer> inventory, boolean scanned)
	{
		this(bank, worn, inventory, scanned, Map.of(), 0, false, scanned ? System.currentTimeMillis() : 0, false, Map.of(), false, Map.of());
	}

	private EquipmentSnapshot(
		Set<Integer> bank,
		Set<Integer> worn,
		Set<Integer> inventory,
		boolean scanned,
		Map<Slot, Integer> slots,
		int ammo,
		boolean neutralAmmo,
		long timestamp,
		boolean remembered,
		Map<Integer, Long> supplies,
		boolean suppliesKnown,
		Map<Integer, Long> stored
	)
	{
		bankTimestamp = timestamp;
		rememberedBank = remembered;
		carriedSupplies = Map.copyOf(supplies);
		carriedSuppliesKnown = suppliesKnown;
		this.stored = Map.copyOf(stored);
		this.wornSlots = Map.copyOf(slots);
		this.ammo = ammo;
		this.neutralAmmo = neutralAmmo;
		this.bank = Set.copyOf(bank);
		this.worn = Set.copyOf(worn);
		this.inventory = Set.copyOf(inventory);
		bankScanned = scanned;
	}

	static EquipmentSnapshot empty()
	{
		return new EquipmentSnapshot(Set.of(), Set.of(), Set.of(), false);
	}

	EquipmentSnapshot containers(Set<Integer> worn, Set<Integer> inventory)
	{
		return new EquipmentSnapshot(bank, worn, inventory, bankScanned, Map.of(), 0, false, bankTimestamp, rememberedBank, Map.of(), false, Map.of());
	}

	EquipmentSnapshot containers(Set<Integer> worn, Set<Integer> inventory, Map<Slot, Integer> slots, int ammo, boolean neutralAmmo)
	{
		return new EquipmentSnapshot(bank, worn, inventory, bankScanned, slots, ammo, neutralAmmo, bankTimestamp, rememberedBank, Map.of(), false, Map.of());
	}

	EquipmentSnapshot withCarriedSupplies(Map<Integer, Long> counts, boolean known)
	{
		return new EquipmentSnapshot(bank, worn, inventory, bankScanned, wornSlots, ammo, neutralAmmo, bankTimestamp, rememberedBank, counts, known, stored);
	}

	EquipmentSnapshot withStored(Map<Integer, Long> stocks)
	{
		return new EquipmentSnapshot(
			bank,
			worn,
			inventory,
			bankScanned,
			wornSlots,
			ammo,
			neutralAmmo,
			bankTimestamp,
			rememberedBank,
			carriedSupplies,
			carriedSuppliesKnown,
			stocks
		);
	}

	long carriedCount(int id)
	{
		return carriedSuppliesKnown ? carriedSupplies.getOrDefault(id, 0L) + stored.getOrDefault(id, 0L) : -1;
	}

	static Map<Integer, Long> runeCounts(int[] types, int[] amounts, java.util.function.IntUnaryOperator decode)
	{
		var out = new HashMap<Integer, Long>();
		for (int i = 0; i < types.length; i++)
		{
			if (types[i] > 0 && amounts[i] > 0)
			{
				int id = decode.applyAsInt(types[i]);
				if (id > 0)
				{
					out.merge(id, (long) amounts[i], Long::sum);
				}
			}
		}
		return out;
	}

	Set<Integer> modeledWorn()
	{
		var ids = new HashSet<>(worn);
		if (neutralAmmo && ammo > 0 && !wornSlots.containsValue(ammo))
		{
			ids.remove(ammo);
		}
		return ids;
	}

	int missingMeleeFuel()
	{
		var weapon = GearCatalog.ITEMS.get(wornSlots.getOrDefault(Slot.WEAPON, 0));
		if (weapon == null)
		{
			return 0;
		}
		int fuel = GearCatalog.fuel(weapon);
		return fuel != 0 && ammo != fuel ? fuel : 0;
	}

	EquipmentSnapshot bank(Set<Integer> bank)
	{
		return new EquipmentSnapshot(
			bank,
			worn,
			inventory,
			true,
			wornSlots,
			ammo,
			neutralAmmo,
			System.currentTimeMillis(),
			false,
			carriedSupplies,
			carriedSuppliesKnown,
			stored
		);
	}

	EquipmentSnapshot restore(SavedState.Bank saved)
	{
		return new EquipmentSnapshot(
			saved.ids.stream().map(Containers::unlocked).collect(Collectors.toSet()),
			worn,
			inventory,
			true,
			wornSlots,
			ammo,
			neutralAmmo,
			saved.timestamp,
			true,
			carriedSupplies,
			carriedSuppliesKnown,
			stored
		);
	}

	EquipmentSnapshot forgetBank()
	{
		return new EquipmentSnapshot(Set.of(), worn, inventory, false, wornSlots, ammo, neutralAmmo, 0, false, carriedSupplies, carriedSuppliesKnown, stored);
	}

	String bankLabel()
	{
		if (!bankScanned)
		{
			return "Bank not scanned";
		}
		if (!rememberedBank)
		{
			return "Scanned bank (" + scanDate() + ")";
		}
		return "Saved bank (" + scanDate() + "); may be stale";
	}

	private String scanDate()
	{
		return java.time.format.DateTimeFormatter.ofPattern("MMM d HH:mm", Locale.US)
			.withZone(java.time.ZoneId.systemDefault())
			.format(java.time.Instant.ofEpochMilli(bankTimestamp));
	}

	Set<Integer> owned()
	{
		Set<Integer> ids = new HashSet<>(bank);
		ids.addAll(worn);
		ids.addAll(inventory);
		if (ids.remove(13280))
		{
			ids.add(13342);
		}
		return ids;
	}
}
