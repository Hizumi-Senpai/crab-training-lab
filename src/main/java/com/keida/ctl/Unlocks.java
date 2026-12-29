package com.keida.ctl;

import com.keida.ctl.GearCatalog.Levels;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.ItemContainer;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.WorldType;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;

/** The player's levels and what they've unlocked: quests, prayers, diaries and boss rewards. Only reads. */
final class Unlocks
{

	/** The names that the gear tables use for quests. */
	private static final Map<String, Quest> QUESTS = Map.ofEntries(
		Map.entry("final_dawn", Quest.THE_FINAL_DAWN),
		Map.entry("elves", Quest.SONG_OF_THE_ELVES),
		Map.entry("roving", Quest.ROVING_ELVES),
		Map.entry("secrets", Quest.SECRETS_OF_THE_NORTH),
		Map.entry("kingdom", Quest.A_KINGDOM_DIVIDED),
		Map.entry("monkey2", Quest.MONKEY_MADNESS_II),
		Map.entry("underground_pass", Quest.UNDERGROUND_PASS),
		Map.entry("ancient", Quest.DESERT_TREASURE_I),
		Map.entry("recruitment_drive", Quest.RECRUITMENT_DRIVE),
		Map.entry("slug_menace", Quest.THE_SLUG_MENACE),
		Map.entry("dragon_slayer", Quest.DRAGON_SLAYER_I),
		Map.entry("while_guthix_sleeps", Quest.WHILE_GUTHIX_SLEEPS),
		Map.entry("haunted_mine", Quest.HAUNTED_MINE),
		Map.entry("desert_treasure_ii", Quest.DESERT_TREASURE_II__THE_FALLEN_EMPIRE),
		Map.entry("wanted", Quest.WANTED),
		Map.entry("legends", Quest.LEGENDS_QUEST),
		Map.entry("chompy", Quest.BIG_CHOMPY_BIRD_HUNTING),
		Map.entry("zogre", Quest.ZOGRE_FLESH_EATERS)
	);

	private final Client client;
	private Map<Quest, Boolean> finished = new EnumMap<>(Quest.class);

	@Inject
	Unlocks(Client client)
	{
		this.client = client;
	}

	/** Another character may be logging in. */
	void reset()
	{
		finished = new EnumMap<>(Quest.class);
	}

	/** Finished quests stay finished. Ask about the others again. */
	void recheck()
	{
		finished.values().removeIf(done -> !done);
	}

	int level(Skill skill)
	{
		return client.getRealSkillLevel(skill);
	}

	private boolean isMember()
	{
		return client.getWorldType().contains(WorldType.MEMBERS);
	}

	/** The best melee prayer that can be used now. */
	CrabOptimizer.Boost prayer()
	{
		return AvailableBoosts.prayer(
			level(Skill.PRAYER),
			level(Skill.DEFENCE),
			level(Skill.ATTACK),
			level(Skill.STRENGTH),
			client.getVarbitValue(VarbitID.KR_KNIGHTWAVES_STATE) == 8,
			on(VarbitID.PRAYER_ZEAL_UNLOCKED),
			isMember()
		);
	}

	/** Levels with every unlock that gear can ask for. */
	Levels read(ItemContainer worn, ItemContainer quiver)
	{
		var out = new HashMap<String, Integer>();
		readSkills(out);
		readQuests(out);
		readRewards(out, worn);
		readPrayers(out);
		out.put("ctl_ruby_low_hp", client.getBoostedSkillLevel(Skill.HITPOINTS) < 10 ? 1 : 0);
		int ammo = Containers.firstProjectile(quiver);
		if (ammo > 0)
		{
			out.put("ctl_quiver_ammo_id", ammo);
		}
		return new Levels(
			level(Skill.ATTACK),
			level(Skill.STRENGTH),
			level(Skill.DEFENCE),
			level(Skill.RANGED),
			level(Skill.MAGIC),
			level(Skill.HITPOINTS),
			out
		);
	}

	private void readSkills(Map<String, Integer> out)
	{
		for (Skill skill : Skill.values())
		{
			if (skill != Skill.OVERALL)
			{
				out.put(skill.name().toLowerCase(Locale.ROOT), level(skill));
			}
		}
	}

	private void readQuests(Map<String, Integer> out)
	{
		QUESTS.forEach((key, quest) -> put(out, key, done(quest)));
		out.put("rfd_equip_stage", kitchenStage());
	}

	/** Each question runs a game script, so the answers are kept. */
	private boolean done(Quest quest)
	{
		return finished.computeIfAbsent(quest, q -> q.getState(client) == QuestState.FINISHED);
	}

	/**
	 * The number of finished Recipe for Disaster parts, which unlock kitchen weapons. Awowogei isn't counted until the
	 * final battle is done, since it can be finished in a way that unlocks nothing.
	 */
	private int kitchenStage()
	{
		if (done(Quest.RECIPE_FOR_DISASTER__CULINAROMANCER))
		{
			return 9;
		}
		int count = 0;
		for (Quest q : List.of(
			Quest.RECIPE_FOR_DISASTER__MOUNTAIN_DWARF,
			Quest.RECIPE_FOR_DISASTER__WARTFACE__BENTNOZE,
			Quest.RECIPE_FOR_DISASTER__PIRATE_PETE,
			Quest.RECIPE_FOR_DISASTER__LUMBRIDGE_GUIDE,
			Quest.RECIPE_FOR_DISASTER__EVIL_DAVE,
			Quest.RECIPE_FOR_DISASTER__SKRACH_UGLOGWEE,
			Quest.RECIPE_FOR_DISASTER__SIR_AMIK_VARZE
		))
		{
			if (done(q))
			{
				count++;
			}
		}
		return count;
	}

	/** Diaries, bosses, the collection log and miniquests. What can't be read is proven by wearing something that needs it. */
	private void readRewards(Map<String, Integer> out, ItemContainer worn)
	{
		int offhand = Containers.itemAt(worn, EquipmentInventorySlot.SHIELD);
		var weapon = GearCatalog.ITEMS.get(Containers.itemAt(worn, EquipmentInventorySlot.WEAPON));
		out.put(
			"collection_rank",
			isMember() ? CollectionRank.rank(client.getVarpValue(VarPlayerID.COLLECTION_COUNT), client.getVarpValue(VarPlayerID.COLLECTION_COUNT_MAX)) : 0
		);
		put(out, "western_hard", on(VarbitID.WESTERN_DIARY_HARD_COMPLETE));
		put(out, "kandarin_hard", on(VarbitID.KANDARIN_HARD_REWARD));
		put(out, "leviathan", client.getVarpValue(VarPlayerID.TOTAL_LEVIATHAN_KILLS) > 0);
		put(out, "duke", client.getVarpValue(VarPlayerID.TOTAL_DUKE_SUCELLUS_KILLS) > 0);
		put(out, "fragment_air", on(VarbitID.TFA_MOTE_AIR_UNLOCKED));
		put(out, "fragment_water", on(VarbitID.TFA_MOTE_WATER_UNLOCKED));
		put(out, "fragment_earth", on(VarbitID.TFA_MOTE_EARTH_UNLOCKED));
		put(out, "fragment_fire", on(VarbitID.TFA_MOTE_FIRE_UNLOCKED));
		put(out, "ghommal_master", offhand == 27550 || offhand == 27552);
		put(out, "ghommal_grandmaster", offhand == 27552);
		put(out, "ward_access", done(Quest.DRAGON_SLAYER_I) || offhand == ItemID.DRAGONFIRE_WARD || offhand == ItemID.DRAGONFIRE_WARD_UNCHARGED);
		put(out, "barbarian_smithing", done(Quest.BARBARIAN_TRAINING) || (weapon != null && weapon.extra.containsKey("barbarian_smithing")));
	}

	private void readPrayers(Map<String, Integer> out)
	{
		boolean member = isMember();
		put(out, "ctl_rigour", member && on(VarbitID.PRAYER_RIGOUR_UNLOCKED));
		put(out, "ctl_augury", member && on(VarbitID.PRAYER_AUGURY_UNLOCKED));
		put(out, "ctl_deadeye", member && on(VarbitID.PRAYER_DEADEYE_UNLOCKED));
		put(out, "ctl_vigour", member && on(VarbitID.PRAYER_MYSTIC_VIGOUR_UNLOCKED));
	}

	private boolean on(int varbit)
	{
		return client.getVarbitValue(varbit) > 0;
	}

	private static void put(Map<String, Integer> out, String key, boolean unlocked)
	{
		out.put(key, unlocked ? 1 : 0);
	}

	/** Melee gear that still needs a quest or a boss, with what's missing. */
	Map<Integer, String> locked(ItemContainer worn)
	{
		var out = new HashMap<Integer, String>();
		for (var entry : GearCatalog.ITEMS.values())
		{
			String missing = missing(entry, Containers.itemAt(worn, EquipmentInventorySlot.RING));
			if (missing != null)
			{
				out.put(entry.id, missing);
			}
		}
		return Map.copyOf(out);
	}

	private String missing(GearCatalog.Entry e, int ring)
	{
		if (e.name.equals("Ultor ring"))
		{
			return client.getVarpValue(VarPlayerID.TOTAL_VARDORVIS_KILLS) > 0 || ring == e.id
				? null
				: "Defeat Vardorvis (Desert Treasure II); kill not confirmed";
		}
		if (e.name.equals("Bellator ring"))
		{
			return client.getVarpValue(VarPlayerID.TOTAL_WHISPERER_KILLS) > 0 || ring == e.id
				? null
				: "Defeat the Whisperer (Desert Treasure II); kill not confirmed";
		}
		for (Quest q : GearExplanation.requiredQuests(e))
		{
			if (!done(q))
			{
				return q.getName();
			}
		}
		return null;
	}
}
