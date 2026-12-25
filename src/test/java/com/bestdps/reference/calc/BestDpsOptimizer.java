/* Best DPS, Noid (2026), BSD-2-Clause. See META-INF/licenses/best-dps.txt. */
package com.bestdps.reference.calc;

import com.bestdps.reference.data.GearItem;
import com.bestdps.reference.data.SpellStats;
import java.util.Locale;
import net.runelite.api.Quest;
import net.runelite.api.Skill;

/** Only the spell legality rules the reference calculator needs. */
final class BestDpsOptimizer
{
	private BestDpsOptimizer() { }

	static boolean spellAllowed(OptimizationRequest request, Loadout loadout, SpellStats spell)
	{
		if (!spellUnlocked(request, spell))
		{
			return false;
		}
		String spellName = spell.getName();
		String weapon = label(loadout.getWeapon());
		if (request.isAutoSpell() && isPoweredStaff(loadout.getWeapon()))
		{
			return false;
		}
		if (spellName.contains("Demonbane") && (request.getMonster() == null || !request.getMonster().hasAttribute("demon")))
		{
			return false;
		}
		if ("Crumble Undead".equals(spellName) && (request.getMonster() == null || !request.getMonster().hasAttribute("undead")))
		{
			return false;
		}
		if ("Iban Blast".equals(spellName))
		{
			return weapon.contains("iban's staff");
		}
		if ("Saradomin Strike".equals(spellName))
		{
			return weapon.contains("saradomin staff") || weapon.contains("staff of light");
		}
		if ("Claws of Guthix".equals(spellName))
		{
			return weapon.contains("guthix staff") || weapon.contains("void knight mace") || weapon.contains("staff of balance");
		}
		if ("Flames of Zamorak".equals(spellName))
		{
			return weapon.contains("zamorak staff")
				|| weapon.contains("staff of the dead")
				|| weapon.contains("toxic staff of the dead")
				|| weapon.contains("thammaron")
				|| weapon.contains("accursed sceptre");
		}
		if ("Magic Dart".equals(spellName))
		{
			return weapon.contains("slayer's staff")
				|| weapon.contains("staff of the dead")
				|| weapon.contains("toxic staff of the dead")
				|| weapon.contains("staff of light")
				|| weapon.contains("staff of balance");
		}
		return true;
	}

	private static boolean spellUnlocked(OptimizationRequest request, SpellStats spell)
	{
		if (spell == null || request.getLevels().getMagic() < spell.getMagicLevel())
		{
			return false;
		}
		RequirementProfile profile = request.getRequirementProfile();
		String name = spell.getName();
		if (spell.getSpellbook().equalsIgnoreCase("ancient") && !profile.hasCompletedQuest(Quest.DESERT_TREASURE_I))
		{
			return false;
		}
		if (spell.getSpellbook().equalsIgnoreCase("arceuus") && !name.equals("Ghostly Grasp") && !name.equals("Inferior Demonbane")
			&& !profile.hasCompletedQuest(Quest.A_KINGDOM_DIVIDED))
		{
			return false;
		}
		if (name.equals("Iban Blast") && !profile.hasCompletedQuest(Quest.UNDERGROUND_PASS))
		{
			return false;
		}
		if (name.equals("Magic Dart") && profile.level(Skill.SLAYER) < 55)
		{
			return false;
		}
		if (name.equals("Saradomin Strike") || name.equals("Claws of Guthix") || name.equals("Flames of Zamorak"))
		{
			// The snapshot does not capture each spell's 100 arena casts. Mage Arena II
			// completion proves all three unlocks; MAXED includes every completed quest.
			return profile.hasCompletedQuest(Quest.MAGE_ARENA_II);
		}
		return true;
	}

	private static boolean isPoweredStaff(GearItem weapon)
	{
		String category = weapon == null ? "" : weapon.getCategory().toLowerCase(Locale.ROOT);
		String name = label(weapon);
        if(name.contains("accursed sceptre (a)")||name.contains("thammaron's sceptre (a)"))return false;
		return category.contains("powered staff")
			|| name.contains("trident")
			|| name.contains("thammaron")
			|| name.contains("accursed sceptre")
			|| name.contains("sanguinesti")
			|| name.contains("tumeken")
			|| name.contains("warped sceptre")
			|| name.contains("bone staff");
	}

	private static String label(GearItem item)
	{
		return item == null ? "" : item.getNormalizedLabel();
	}
}
