package com.keida.ctl;

import com.bestdps.data.Tables;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.EnumID;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.ItemManager;

/** Counts what's in the inventory, bank and equipment, and in the rune pouch and quiver. Any of them can be missing. */
final class Containers
{
	private static final Set<Integer> RUNE_POUCHES = Set.of(12791, 24416, 27281, 27509);
	private static final int[] POUCH_TYPES = {
		VarbitID.RUNE_POUCH_TYPE_1,
		VarbitID.RUNE_POUCH_TYPE_2,
		VarbitID.RUNE_POUCH_TYPE_3,
		VarbitID.RUNE_POUCH_TYPE_4,
		VarbitID.RUNE_POUCH_TYPE_5,
		VarbitID.RUNE_POUCH_TYPE_6,
	};
	private static final int[] POUCH_AMOUNTS = {
		VarbitID.RUNE_POUCH_QUANTITY_1,
		VarbitID.RUNE_POUCH_QUANTITY_2,
		VarbitID.RUNE_POUCH_QUANTITY_3,
		VarbitID.RUNE_POUCH_QUANTITY_4,
		VarbitID.RUNE_POUCH_QUANTITY_5,
		VarbitID.RUNE_POUCH_QUANTITY_6,
	};

	private static final Map<Integer, Integer> LOCKED = Tables.rows("locked-items.tsv")
		.stream()
		.collect(Collectors.toMap(row -> Integer.valueOf(row[0]), row -> Integer.valueOf(row[1])));

	private final Client client;
	private final ItemManager items;

	@Inject
	Containers(Client client, ItemManager items)
	{
		this.client = client;
		this.items = items;
	}

	/** Everything that's really there, so no empty spots. */
	private static List<Item> in(ItemContainer container)
	{
		return container == null ? List.of() : Arrays.stream(container.getItems()).filter(Containers::isThere).collect(Collectors.toList());
	}

	private static boolean isThere(Item item)
	{
		return item != null && item.getId() > 0 && item.getQuantity() > 0;
	}

	static Set<Integer> ids(ItemContainer container)
	{
		return in(container)
			.stream()
			.map(item -> unlocked(item.getId()))
			.collect(Collectors.toSet());
	}

	/** An item locked with a trouver parchment is as good as the normal one. */
	static int unlocked(int id)
	{
		return LOCKED.getOrDefault(id, id);
	}

	/** What's worn in a slot, or 0. */
	static int itemAt(ItemContainer worn, EquipmentInventorySlot slot)
	{
		Item item = worn == null ? null : worn.getItem(slot.getSlotIdx());
		return isThere(item) ? unlocked(item.getId()) : 0;
	}

	static Map<GearCatalog.Slot, Integer> wornSlots(ItemContainer worn)
	{
		var out = new EnumMap<GearCatalog.Slot, Integer>(GearCatalog.Slot.class);
		for (var slot : GearCatalog.Slot.values())
		{
			int id = itemAt(worn, inGame(slot));
			if (id > 0)
			{
				out.put(slot, id);
			}
		}
		return out;
	}

	private static EquipmentInventorySlot inGame(GearCatalog.Slot slot)
	{
		switch (slot)
		{
			case NECK:
				return EquipmentInventorySlot.AMULET;
			case HANDS:
				return EquipmentInventorySlot.GLOVES;
			case FEET:
				return EquipmentInventorySlot.BOOTS;
			default:
				return EquipmentInventorySlot.valueOf(slot.name());
		}
	}

	/** The first thing in the quiver that can be fired, or 0. */
	static int firstProjectile(ItemContainer quiver)
	{
		return in(quiver).stream().map(Item::getId).filter(OtherStyleOptimizer.ITEMS::containsKey).findFirst().orElse(0);
	}

	/** Items the player has, with notes as the item itself. */
	Set<Integer> owned(ItemContainer container)
	{
		var out = new HashSet<Integer>();
		for (int id : ids(container))
		{
			int real = withoutNote(id);
			if (real > 0)
			{
				out.add(real);
			}
		}
		return out;
	}

	/** The item that a note stands for, the item itself, or 0 for the placeholder it left behind. */
	private int withoutNote(int id)
	{
		var composition = items.getItemComposition(id);
		if (composition == null || composition.getPlaceholderTemplateId() != -1)
		{
			return 0;
		}
		return composition.getNote() != -1 ? composition.getLinkedNoteId() : id;
	}

	/** What can be used right away, so without notes. */
	Map<Integer, Long> usable(ItemContainer... containers)
	{
		var out = new HashMap<Integer, Long>();
		for (var container : containers)
		{
			for (var item : in(container))
			{
				var composition = items.getItemComposition(item.getId());
				if (composition != null && composition.getNote() == -1 && composition.getPlaceholderTemplateId() == -1)
				{
					out.merge(item.getId(), (long) item.getQuantity(), Long::sum);
				}
			}
		}
		return out;
	}

	/** Runes, shards and the like that gear can be made from. */
	Map<Integer, Integer> materials(ItemContainer container)
	{
		var out = new HashMap<Integer, Integer>();
		for (Item item : in(container))
		{
			int id = withoutNote(item.getId());
			if (CraftingLedger.TRACKED.contains(id))
			{
				out.merge(id, item.getQuantity(), (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
			}
		}
		return out;
	}

	/** What's in the rune pouch and the quiver. */
	Map<Integer, Long> stored(ItemContainer inventory, ItemContainer quiver)
	{
		var out = new HashMap<Integer, Long>();
		var runes = client.getEnum(EnumID.RUNEPOUCH_RUNE);
		if (
			runes != null &&
			in(inventory)
				.stream()
				.anyMatch(i -> RUNE_POUCHES.contains(i.getId()))
		)
		{
			out.putAll(EquipmentSnapshot.runeCounts(varbits(POUCH_TYPES), varbits(POUCH_AMOUNTS), runes::getIntValue));
		}
		in(quiver).forEach(item -> out.merge(item.getId(), (long) item.getQuantity(), Long::sum));
		return Map.copyOf(out);
	}

	private int[] varbits(int[] ids)
	{
		return Arrays.stream(ids).map(client::getVarbitValue).toArray();
	}
}
