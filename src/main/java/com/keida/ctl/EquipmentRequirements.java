package com.keida.ctl;

import com.keida.ctl.GearCatalog.Levels;
import java.util.*;

/** Level and unlock rules. Previews ignore levels, not quests. */
final class EquipmentRequirements
{
	private EquipmentRequirements() {}

	static boolean permits(Levels l, int a, int s, int d, int r, int m, int h, Map<String, Integer> extra, boolean preview)
	{
		if (!preview && (l.attack < a || l.strength < s || l.defence < d || l.ranged < r || l.magic < m || l.hp < h))
		{
			return false;
		}
		for (var e : extra.entrySet())
		{
			if (!(preview && SKILLS.contains(e.getKey())) && actual(l, e.getKey()) < e.getValue())
			{
				return false;
			}
		}
		return true;
	}

	private static final Set<String> SKILLS = Set.of(
		"attack",
		"strength",
		"defence",
		"ranged",
		"magic",
		"hitpoints",
		"prayer",
		"agility",
		"slayer",
		"mining",
		"woodcutting",
		"fishing",
		"hunter",
		"thieving",
		"runecraft",
		"herblore",
		"crafting",
		"fletching",
		"construction",
		"smithing",
		"cooking",
		"firemaking",
		"farming",
		"sailing"
	);

	static int actual(Levels l, String key)
	{
		switch (key)
		{
			case "attack":
				return l.attack;
			case "strength":
				return l.strength;
			case "defence":
				return l.defence;
			case "ranged":
				return l.ranged;
			case "magic":
				return l.magic;
			case "hitpoints":
				return l.hp;
			default:
				return l.get(key);
		}
	}

	/** An unlock, rank or level in words, such as "Complete The Final Dawn" or "50 Agility". */
	static String describe(String key, int value)
	{
		String unlock = Text.unlock(key);
		if (unlock != null)
		{
			return unlock;
		}
		switch (key)
		{
			case "collection_rank":
				return CollectionRank.requirement(value);
			case "rfd_equip_stage":
				return value >= 9 ? "Complete Recipe for Disaster" : "Finish " + value + " of the first 7 parts of Recipe for Disaster";
			default:
				return value + " " + Character.toUpperCase(key.charAt(0)) + key.substring(1);
		}
	}

	/** The same, with the player's own level if it's a level. */
	static String missing(String key, int value, Levels lv)
	{
		return describe(key, value) + (SKILLS.contains(key) ? " (you: " + actual(lv, key) + ")" : "");
	}
}
