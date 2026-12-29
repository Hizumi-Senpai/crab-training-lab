package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;

import com.bestdps.data.*;
import com.keida.ctl.GearCatalog.Levels;
import com.keida.ctl.OtherStyleOptimizer.Item;
import java.util.*;

/** Spells and who can cast them. Saved choices depend on this order. */
enum Spell
{
	STRIKE("Wind Strike", 1, 2, 5.5, 558, 1)
,
	BOLT("Wind Bolt", 17, 9, 13.5, 562, 2)
,
	BLAST("Wind Blast", 41, 13, 25.5, 560, 3)
,
	WAVE("Wind Wave", 62, 17, 36, 565, 5)
,
	SURGE("Wind Surge", 81, 21, 44.5, 21880, 7)
,
	WATER_STRIKE("Water Strike", 5, 4, 7.5, 558, 1, 555, 1)
,
	WATER_BOLT("Water Bolt", 23, 10, 16.5, 562, 2, 555, 2)
,
	WATER_BLAST("Water Blast", 47, 14, 28.5, 560, 3, 555, 3)
,
	WATER_WAVE("Water Wave", 65, 18, 37.5, 565, 5, 555, 7)
,
	WATER_SURGE("Water Surge", 85, 22, 46.5, 21880, 7, 555, 10)
,
	EARTH_STRIKE("Earth Strike", 9, 6, 9.5, 558, 1, 557, 2)
,
	EARTH_BOLT("Earth Bolt", 29, 11, 19.5, 562, 2, 557, 3)
,
	EARTH_BLAST("Earth Blast", 53, 15, 31.5, 560, 3, 557, 4)
,
	EARTH_WAVE("Earth Wave", 70, 19, 40, 565, 5, 557, 7)
,
	EARTH_SURGE("Earth Surge", 90, 23, 48.5, 21880, 7, 557, 10)
,
	FIRE_STRIKE("Fire Strike", 13, 8, 11.5, 558, 2, 554, 3)
,
	FIRE_BOLT("Fire Bolt", 35, 12, 22.5, 562, 3, 554, 4)
,
	FIRE_BLAST("Fire Blast", 59, 16, 34.5, 560, 4, 554, 5)
,
	FIRE_WAVE("Fire Wave", 75, 20, 42.5, 565, 5, 554, 7)
,
	FIRE_SURGE("Fire Surge", 95, 24, 50.5, 21880, 7, 554, 10)
,
	ICE_RUSH("Ice Rush", 58, 16, 34, Map.of(555, 2, 562, 2, 560, 2))
,
	ICE_BURST("Ice Burst", 70, 22, 40, Map.of(555, 4, 562, 4, 560, 2))
,
	ICE_BLITZ("Ice Blitz", 82, 26, 46, Map.of(555, 3, 565, 2, 560, 2))
,
	ICE_BARRAGE("Ice Barrage", 94, 30, 52, Map.of(555, 6, 565, 2, 560, 4))
,
	BLOOD_RUSH("Blood Rush", 56, 15, 33, Map.of(565, 1, 562, 2, 560, 2))
,
	BLOOD_BURST("Blood Burst", 68, 21, 39, Map.of(565, 2, 562, 4, 560, 2))
,
	BLOOD_BLITZ("Blood Blitz", 80, 25, 45, Map.of(565, 4, 560, 2))
,
	BLOOD_BARRAGE("Blood Barrage", 92, 29, 51, Map.of(565, 4, 560, 4, 566, 1))
,
	SMOKE_RUSH("Smoke Rush", 50, 13, 30, Map.of(556, 1, 554, 1, 562, 2, 560, 2))
,
	SMOKE_BURST("Smoke Burst", 62, 17, 36, Map.of(556, 2, 554, 2, 562, 4, 560, 2))
,
	SMOKE_BLITZ("Smoke Blitz", 74, 23, 42, Map.of(556, 2, 554, 2, 565, 2, 560, 2))
,
	SMOKE_BARRAGE("Smoke Barrage", 86, 27, 48, Map.of(556, 4, 554, 4, 565, 2, 560, 4))
,
	SHADOW_RUSH("Shadow Rush", 52, 14, 31, Map.of(556, 1, 562, 2, 560, 2, 566, 1))
,
	SHADOW_BURST("Shadow Burst", 64, 18, 37, Map.of(556, 2, 562, 4, 560, 2, 566, 1))
,
	SHADOW_BLITZ("Shadow Blitz", 76, 24, 43, Map.of(556, 2, 565, 2, 560, 2, 566, 2))
,
	SHADOW_BARRAGE("Shadow Barrage", 88, 28, 49, Map.of(556, 4, 565, 2, 560, 4, 566, 3))
,
	GHOSTLY_GRASP("Ghostly Grasp", 35, 12, 22.5, Map.of(556, 4, 562, 1), "arceuus")
,
	SKELETAL_GRASP("Skeletal Grasp", 56, 17, 33, Map.of(557, 8, 560, 1), "arceuus")
,
	UNDEAD_GRASP("Undead Grasp", 79, 24, 46.5, Map.of(554, 12, 565, 1), "arceuus")
,
	IBAN_BLAST("Iban Blast", 50, 25, 30, Map.of(554, 5, 560, 1), "standard")
,
	MAGIC_DART("Magic Dart", 50, 15, 30, Map.of(558, 4, 560, 1), "standard")
,
	SARADOMIN_STRIKE("Saradomin Strike", 60, 20, 35, Map.of(556, 4, 554, 2, 565, 2), "standard")
,
	CLAWS_OF_GUTHIX("Claws of Guthix", 60, 20, 35, Map.of(556, 4, 554, 1, 565, 2), "standard")
,
	FLAMES_OF_ZAMORAK("Flames of Zamorak", 60, 20, 35, Map.of(556, 1, 554, 4, 565, 2), "standard")
,
	SEARING_STRIKE(FIRE_STRIKE, 1)
,
	SEARING_BOLT(FIRE_BOLT, 1)
,
	SEARING_BLAST(FIRE_BLAST, 1)
,
	SEARING_WAVE(FIRE_WAVE, 1)
,
	SEARING_SURGE(FIRE_SURGE, 1)
,
	SUNFIRE_STRIKE(FIRE_STRIKE, 2)
,
	SUNFIRE_BOLT(FIRE_BOLT, 2)
,
	SUNFIRE_BLAST(FIRE_BLAST, 2)
,
	SUNFIRE_WAVE(FIRE_WAVE, 2)
,
	SUNFIRE_SURGE(FIRE_SURGE, 2)
;

	final SpellStats stats;
	int fireSupply = 0;
	final double baseXp;
	final int rune, air;
	final Map<Integer, Integer> ancientRunes;

	Spell(String n, int level, int hit, double xp, int rune, int air)
	{
		stats = new SpellStats(n, hit, level, "standard", "air");
		baseXp = xp;
		this.rune = rune;
		this.air = air;
		ancientRunes = Map.of();
	}

	Spell(String n, int level, int hit, double xp, int rune, int air, int elemental, int qty)
	{
		stats = new SpellStats(n, hit, level, "standard", n.substring(0, n.indexOf(' ')).toLowerCase(Locale.ROOT));
		baseXp = xp;
		this.rune = rune;
		this.air = air;
		ancientRunes = Map.of(rune, 1, 556, air, elemental, qty);
	}

	Spell(String n, int level, int hit, double xp, Map<Integer, Integer> runes)
	{
		this(n, level, hit, xp, runes, "ancient");
	}

	Spell(String n, int level, int hit, double xp, Map<Integer, Integer> runes, String book)
	{
		stats = new SpellStats(n, hit, level, book, "");
		baseXp = xp;
		rune = 0;
		air = 0;
		ancientRunes = runes;
	}

	Spell(Spell original, int supply)
	{
		stats = original.stats;
		baseXp = original.baseXp;
		rune = original.rune;
		air = original.air;
		ancientRunes = original.ancientRunes;
		fireSupply = supply;
	}

	Map<Integer, Integer> runes()
	{
		return ancientRunes.isEmpty() ? Map.of(rune, 1, 556, air) : ancientRunes;
	}

	boolean manualSupply()
	{
		return fireSupply != 0;
	}

	boolean manualCast(Item staff)
	{
		return staff.powered() || (god() != 0 && Set.of(2415, 2416, 2417).contains(staff.id));
	}

	boolean charge(Levels lv, Map<GearSlot, Item> kit)
	{
		return god() != 0 && lv.magic >= 80 && lv.has("ctl_god_charge") && godCape(kit.get(GearSlot.CAPE)) == god();
	}

	String displayName()
	{
		return stats.getName() + (fireSupply == 1 ? " (searing pages)" : fireSupply == 2 ? " (sunfire runes)" : "");
	}

	String bookLabel()
	{
		return ancient() ? "Ancient" : arceuus() ? "Arceuus" : "Standard";
	}

	boolean ancient()
	{
		return stats.getSpellbook().equals("ancient");
	}

	boolean arceuus()
	{
		return stats.getSpellbook().equals("arceuus");
	}

	boolean allowed(Item staff, Levels lv, Map<GearSlot, Item> kit)
	{
		if (!unlocked(lv))
		{
			return false;
		}
		int id = staff.id;
		if (fireSupply == 1 && tomeRune(kit.get(GearSlot.SHIELD)) != 554)
		{
			return false;
		}
		if (god() != 0)
		{
			return godStaff(id);
		}
		if (this == IBAN_BLAST)
		{
			return Set.of(1409, 12658, 33330, 33332).contains(id);
		}
		if (this == MAGIC_DART)
		{
			return Set.of(4170, 21255, 11791, 12902, 12904, 22296, 24144).contains(id);
		}
		boolean ahrim = barrowsSet(kit, "ahrim's") && damned(kit);
		if (ancient())
		{
			return staff.ancientStaff() || ahrim;
		}
		if (arceuus())
		{
			return ahrim || Set.of(9013, 21276, 28988, 11791, 12902, 12904, 29594, 6914, 21006, 24422, 24424, 24425).contains(staff.id);
		}
		return id != 9013 && id != 21276; // sceptres only autocast Arceuus
	}

	boolean unlocked(Levels lv)
	{
		return (
			lv.magic >= stats.getMagicLevel() &&
			(god() == 0 || lv.has("ctl_god_" + god())) &&
			(this != IBAN_BLAST || lv.has("underground_pass")) &&
			(this != MAGIC_DART || lv.get("slayer") >= 55) &&
			(!ancient() || lv.has("ancient")) &&
			(!arceuus() || this == GHOSTLY_GRASP || lv.has("kingdom"))
		);
	}

	boolean godStaff(int id)
	{
		return (
			god() == 1 ? Set.of(2415, 22296) : god() == 2 ? Set.of(2416, 8841, 24144) : Set.of(2417, 11791, 12902, 12904, 27788, 27679, 27785, 27676)
		).contains(id);
	}

	int god()
	{
		return this == SARADOMIN_STRIKE ? 1 : this == CLAWS_OF_GUTHIX ? 2 : this == FLAMES_OF_ZAMORAK ? 3 : 0;
	}
}
