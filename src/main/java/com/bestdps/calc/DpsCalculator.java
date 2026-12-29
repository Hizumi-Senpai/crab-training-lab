/* Derived from Best DPS by Noid (2026), BSD-2-Clause. See META-INF/licenses/best-dps.txt. */
package com.bestdps.calc;

import com.bestdps.data.*;
import java.util.Locale;

/**
 * Damage against the Gemstone Crab with the OSRS Wiki's combat formulas
 * (https://oldschool.runescape.wiki/w/Damage_per_second). Rules for other monsters are left out; the tests compare this
 * with the full calculator. No special attacks.
 */
public final class DpsCalculator
{
	// Defence and Magic level 1, no defensive bonuses or flat armour: (1 + 9) * (0 + 64).
	public static final long DEFENCE_ROLL = 640;
	// Gemstone Crab is larger than 3x3, so Scythe lands three splats and Colossal blade gains its full bonus.
	private static final int SCYTHE_SPLATS = 3;
	private static final int COLOSSAL_BONUS = 10;
	// Ruby bolts use a fixed 300 Hitpoints for this monster: 20%, or 22% with Zaryte crossbow.
	private static final int RUBY_HIT = 60;
	private static final int ZARYTE_RUBY_HIT = 66;
	// Twisted bow scaling for a target with 1 Magic, in percent.
	private static final int TWISTED_BOW_ACCURACY = 40;
	private static final int TWISTED_BOW_DAMAGE = 54;
	private static final String[] VERAC = {"verac's helm", "verac's brassard", "verac's plateskirt", "verac's flail"};
	private static final String[] DHAROK = {"dharok's greataxe", "dharok's helm", "dharok's platebody", "dharok's platelegs"};
	private static final String[] BLOOD_MOON = {"dual macuahuitl", "blood moon helm", "blood moon chestplate", "blood moon tassets"};
	private static final String[] KARIL = {"karil's crossbow", "karil's coif", "karil's leathertop", "karil's leatherskirt", "amulet of the damned"};
	private static final String[] AHRIM = {"ahrim's staff", "ahrim's hood", "ahrim's robetop", "ahrim's robeskirt", "amulet of the damned"};
	private static final String[] TWO_ROLLS = {"earthbound tecpatl", "sulphur blades", "glacial temotli", "torag's hammers"};
	private static final String[] MELEE_RULES = {"soulreaper axe", "bulwark", "keris partisan of amascut", "colossal blade", "osmumten's fang",
		"scythe of vitur", "dual macuahuitl", "verac's flail", "dharok's greataxe"};
	private static final String[] TZHAAR = {"tzhaar-ket-em", "tzhaar-ket-om", "toktz-xil-ak", "toktz-xil-ek", "toktz-mej-tal"};
	private static final String[] OBSIDIAN = {"obsidian helmet", "obsidian platebody", "obsidian platelegs"};
	private static final String[] POWERED = {"trident", "thammaron", "accursed sceptre", "sanguinesti", "tumeken", "warped sceptre", "eye of ayak"};
	private static final DpsResult UNAVAILABLE = new DpsResult(0, 0, 0, 0, 4, "Unavailable", 0, "");

	public static final double HOPPER_CHANCE = .11;
	private final boolean includeNonXpDamage;

	public DpsCalculator() { this(true); }
	public DpsCalculator(boolean includeNonXpDamage) { this.includeNonXpDamage = includeNonXpDamage; }

	/** Whether a melee weapon has a rule of its own below. All others differ only in stats and speed. */
	public static boolean hasMeleeRule(GearItem weapon)
	{
		for (String[] group : new String[][]{MELEE_RULES, TWO_ROLLS, TZHAAR})
		{
			for (String name : group) if (weapon.getNormalizedName().contains(name)) return true;
		}
		return false;
	}

	/** Stance bonus: 3 accurate or aggressive, 1 controlled, 0 otherwise. */
	public DpsResult melee(AttackRequest request, Loadout loadout, String attackType, int accurate, int aggressive)
	{
		PlayerLevels levels = request.levels;
		PrayerBonuses prayers = request.prayers;
		int effectiveAttack = RollMath.effectiveLevel(levels.getAttack(), prayers.getMeleeAccuracy(), accurate);
		int effectiveStrength = RollMath.effectiveDamageLevel(levels.getStrength(), prayers.getMeleeStrength(), aggressive);
		if (wearing(loadout, "soulreaper axe"))
		{
			effectiveStrength += multiply(levels.getStrength(), 6 * request.context.getSoulreaperStacks(), 100);
		}
		if (isWearingVoid(loadout, "void melee helm"))
		{
			effectiveAttack = multiply(effectiveAttack, 11, 10);
			effectiveStrength = multiply(effectiveStrength, 11, 10);
		}
		boolean stab = attackType.equals("stab");
		boolean crush = attackType.equals("crush");
		int attackBonus = stab ? loadout.getOffensive().getStab() : crush ? loadout.getOffensive().getCrush() : loadout.getOffensive().getSlash();
		int strengthBonus = loadout.getBonuses().getStrength();
		if (wearing(loadout, "bulwark"))
		{
			int totalDefence = 0;
			for (GearItem item : loadout.items())
			{
				totalDefence += item.getDefensive().getStab() + item.getDefensive().getSlash()
					+ item.getDefensive().getCrush() + item.getDefensive().getRanged();
			}
			strengthBonus += Math.max(0, (totalDefence - 800) / 12 - 38);
		}
		if (wearing(loadout, "keris partisan of amascut"))
		{
			// Its listed bonuses only count in full inside Tombs of Amascut.
			strengthBonus -= 22;
			if (stab) attackBonus -= 50;
		}
		long attackRoll = RollMath.attackRoll(effectiveAttack, attackBonus);
		int maxHit = RollMath.maxHitFromEffective(effectiveStrength, strengthBonus);
		boolean tzhaar = wearingAny(loadout, TZHAAR);
		if (tzhaar && fullSet(loadout, OBSIDIAN))
		{
			attackRoll += multiply(attackRoll, 1, 10);
			maxHit += multiply(maxHit, 1, 10);
		}
		if (wearing(loadout, "colossal blade")) maxHit += COLOSSAL_BONUS;
		if (crush)
		{
			attackRoll = applyInquisitorBonus(loadout, attackRoll);
			maxHit = (int) applyInquisitorBonus(loadout, maxHit);
		}

		boolean fang = wearing(loadout, "osmumten's fang");
		double accuracy = fang && stab ? RollMath.fangAccuracy(attackRoll, DEFENCE_ROLL) : RollMath.normalAccuracy(attackRoll, DEFENCE_ROLL);
		int minHit = 0;
		if (fang)
		{
			minHit = (int) Math.floor(maxHit * 3.0 / 20.0);
			maxHit -= minHit;
		}
		int dharok = 10000;
		if (fullSet(loadout, DHAROK))
		{
			CombatContext context = request.context;
			dharok += Math.max(0, context.getMaxHp() - context.getCurrentHp()) * context.getMaxHp();
		}
		boolean berserker = tzhaar && wearing(loadout, "berserker necklace");
		double expected = expectedMelee(accuracy, minHit, maxHit, dharok, berserker);
		int maximum = meleeHit(maxHit, dharok, berserker);
		boolean macuahuitl = wearing(loadout, "dual macuahuitl");
		if (wearing(loadout, "scythe of vitur"))
		{
			for (int splat = 1; splat < SCYTHE_SPLATS; splat++)
			{
				expected += expectedMelee(accuracy, 0, maxHit / (1 << splat), dharok, berserker);
				maximum += meleeHit(maxHit / (1 << splat), dharok, berserker);
			}
		}
		else if (macuahuitl || wearingAny(loadout, TWO_ROLLS))
		{
			int first = maxHit / 2;
			expected = expectedMelee(accuracy, 0, first, dharok, berserker)
				+ expectedMelee(macuahuitl ? accuracy * accuracy : accuracy, 0, maxHit - first, dharok, berserker);
			maximum = meleeHit(first, dharok, berserker) + meleeHit(maxHit - first, dharok, berserker);
		}
		if (fullSet(loadout, VERAC))
		{
			expected = expected * 0.75 + expectedMelee(1, 1, maxHit + 1, dharok, berserker) * 0.25;
			maximum = meleeHit(maxHit + 1, dharok, berserker);
		}

		int speed = attackSpeed(loadout, 4);
		double expectedSpeed = speed;
		if (fullSet(loadout, BLOOD_MOON))
		{
			expectedSpeed -= accuracy * .33 + accuracy * accuracy * .33 * .67;
		}
		return new DpsResult(expected / (expectedSpeed * RollMath.SECONDS_PER_TICK), accuracy, expected, maximum, speed, attackType, attackRoll, "");
	}

	private static int meleeHit(int damage, int dharok, boolean berserker)
	{
		if (dharok != 10000) damage = multiply(damage, dharok, 10000);
		if (berserker) damage = multiply(damage, 6, 5);
		return Math.max(1, damage);
	}

	private static double expectedMelee(double accuracy, int minHit, int maxHit, int dharok, boolean berserker)
	{
		if (maxHit <= 0 || accuracy <= 0) return 0;
		if (dharok == 10000 && !berserker) return RollMath.expectedHit(accuracy, minHit, maxHit, 1);
		int low = Math.max(0, Math.min(minHit, maxHit));
		double total = 0;
		for (int hit = low; hit <= maxHit; hit++) total += meleeHit(hit, dharok, berserker);
		return accuracy * total / (maxHit - low + 1.0);
	}

	/** The better of rapid and accurate, which salamanders do not distinguish. */
	public DpsResult ranged(AttackRequest request, Loadout loadout)
	{
		DpsResult rapid = rangedStance(request, loadout, true);
		DpsResult accurate = rangedStance(request, loadout, false);
		return accurate.getDps() > rapid.getDps() ? accurate : rapid;
	}

	public DpsResult rangedStance(AttackRequest request, Loadout loadout, boolean rapid)
	{
		if (!canShoot(loadout) || !rapid && isCategory(loadout, "salamander")) return UNAVAILABLE;
		return rangedVariant(request, loadout, rapid ? 0 : 3, rapid, false);
	}

	/** Explicit longrange attack: no Accurate bonus and no Rapid speed reduction. */
	public DpsResult rangedLongrange(AttackRequest request, Loadout loadout)
	{
		return !canShoot(loadout) || isCategory(loadout, "salamander") ? UNAVAILABLE : rangedVariant(request, loadout, 0, false, true);
	}

	private static boolean canShoot(Loadout loadout)
	{
		return loadout.getWeapon() != null && RangedAmmo.compatible(loadout.get(GearSlot.AMMO), loadout.getWeapon());
	}

	private DpsResult rangedVariant(AttackRequest request, Loadout loadout, int stanceBonus, boolean rapid, boolean longrange)
	{
		PlayerLevels levels = request.levels;
		PrayerBonuses prayers = request.prayers;
		GearItem ammo = loadout.get(GearSlot.AMMO);
		int effectiveAccuracy = RollMath.effectiveLevel(levels.getRanged(), prayers.getRangedAccuracy(), stanceBonus);
		// Atlatl/spear use the Strength level and equipment, but still use ranged prayers.
		boolean strengthWeapon = wearing(loadout, "eclipse atlatl") || wearing(loadout, "hunter's spear");
		int effectiveDamage = RollMath.effectiveDamageLevel(strengthWeapon ? levels.getStrength() : levels.getRanged(),
			prayers.getRangedStrength(), stanceBonus);
		if (isWearingVoid(loadout, "void ranger helm"))
		{
			effectiveAccuracy = multiply(effectiveAccuracy, 11, 10);
			effectiveDamage = isWearingEliteVoid(loadout) ? multiply(effectiveDamage, 9, 8) : multiply(effectiveDamage, 11, 10);
		}

		long attackRoll = RollMath.attackRoll(effectiveAccuracy, loadout.getOffensive().getRanged() + (quiverApplies(loadout) ? 10 : 0));
		int maxHit = RollMath.maxHitFromEffective(effectiveDamage, strengthWeapon ? loadout.getBonuses().getStrength() : effectiveRangedStrength(loadout));
		boolean crystalBow = wearing(loadout, "crystal bow") || wearing(loadout, "bow of faerdhinen");
		boolean twistedBow = wearing(loadout, "twisted bow");
		if (crystalBow) attackRoll = multiply(attackRoll, 20 + crystalArmourPieces(loadout), 20);
		if (twistedBow) attackRoll = Math.floorDiv(attackRoll * TWISTED_BOW_ACCURACY, 100);
		boolean chin = isCategory(loadout, "chinchompas");
		if (chin)
		{
			int distance = request.context.getChinchompaDistance();
			int numerator = longrange ? (distance < 4 ? 2 : distance < 7 ? 3 : 4)
				: rapid ? (distance >= 4 && distance <= 6 ? 4 : 3) : (distance >= 7 ? 2 : distance >= 4 ? 3 : 4);
			attackRoll = multiply(attackRoll, numerator, 4);
		}
		String weaponName = name(loadout.getWeapon());
		boolean ralos = weaponName.contains("tonalztics of ralos");
		if (weaponName.equals("ogre bow") || weaponName.equals("comp ogre bow"))
		{
			// Ogre bows ignore prayers, stance, armour strength and ordinary equipment multipliers.
			maxHit = RollMath.maxHitFromEffective(levels.getRanged() + 10, ammo == null ? 0 : ammo.getBonuses().getRangedStrength());
		}
		else
		{
			if (crystalBow) maxHit = multiply(maxHit, 40 + crystalArmourPieces(loadout), 40);
			if (twistedBow) maxHit = (int) Math.floorDiv((long) maxHit * TWISTED_BOW_DAMAGE, 100);
			if (ralos) maxHit = multiply(maxHit, 3, 4);
		}
		double accuracy = RollMath.normalAccuracy(attackRoll, DEFENCE_ROLL);
		int speed = attackSpeed(loadout, 4);
		if (rapid) speed = Math.max(1, speed - 1);
		// Seeking projectiles raise every successful hit to at least three.
		int minimum = name(ammo).startsWith("seeking ") && RangedAmmo.strengthApplies(ammo, loadout.getWeapon()) ? 3 : 1;
		boolean zaryte = wearing(loadout, "zaryte crossbow");
		double expected = rangedExpected(request, loadout, name(ammo), zaryte, accuracy, maxHit, minimum);
		int maximum = Math.max(minimum, maxHit);
		if (name(ammo).endsWith("(e)") && isCategory(loadout, "crossbow"))
		{
			maximum = Math.max(maximum, enchantedMaximum(request, name(ammo), zaryte, maxHit));
		}
		if (hopperApplies(loadout))
		{
			expected += hopperExtra(request, name(ammo), zaryte, accuracy, maxHit, minimum);
			if (maxHit > 0) maximum += Math.max(1, maxHit / 3);
		}
		if (wearing(loadout, "dark bow") || ralos && isCharged(loadout.getWeapon()))
		{
			expected *= 2;
			maximum *= 2;
		}
		if (fullSet(loadout, KARIL))
		{
			if (includeNonXpDamage) expected += expectedScaledHit(accuracy, 0, maxHit, 1, 2, minimum) * 0.25;
			maximum += Math.max(minimum, maxHit / 2);
		}
		String attackType = chin ? longrange ? "ranged long fuse" : rapid ? "ranged medium fuse" : "ranged short fuse"
			: longrange ? "ranged longrange" : isCategory(loadout, "salamander") ? "ranged Flare" : rapid ? "ranged rapid" : "ranged accurate";
		return new DpsResult(expected / (speed * RollMath.SECONDS_PER_TICK), accuracy, expected, maximum, speed, attackType, attackRoll, "");
	}

	private static int enchantedMaximum(AttackRequest request, String ammo, boolean zaryte, int maxHit)
	{
		if (ammo.startsWith("ruby")) return request.context.getCurrentHp() < 10 ? 0 : zaryte ? ZARYTE_RUBY_HIT : RUBY_HIT;
		if (ammo.startsWith("diamond")) return multiply(maxHit, zaryte ? 126 : 115, 100);
		if (ammo.startsWith("onyx")) return multiply(maxHit, zaryte ? 132 : 120, 100);
		return maxHit + flatBoltBonus(request, ammo, zaryte);
	}

	private static int flatBoltBonus(AttackRequest request, String ammo, boolean zaryte)
	{
		int ranged = request.levels.getRanged();
		return ammo.startsWith("dragonstone") ? ranged * 2 / (zaryte ? 9 : 10)
			: ammo.startsWith("opal") ? ranged / (zaryte ? 9 : 10)
			: ammo.startsWith("pearl") ? ranged / (zaryte ? 18 : 20) : 0;
	}

	/** Enchanted bolts. The Kandarin diary makes effects 10% more likely. */
	private static double rangedExpected(AttackRequest request, Loadout loadout, String ammo, boolean zaryte, double accuracy, int maxHit, int minimum)
	{
		double ordinary = RollMath.expectedHit(accuracy, 0, maxHit, minimum);
		if (!ammo.endsWith("(e)")) return ordinary;
		boolean diary = request.context.isKandarinDiary();
		double sixPercent = diary ? 0.066 : 0.06;
		double ascensionFactor = wearing(loadout, "ascension crossbows") ? 0.5 : 1.0;
		int bonus = flatBoltBonus(request, ammo, zaryte);
		if (ammo.startsWith("ruby") && request.context.getCurrentHp() >= 10)
		{
			return ordinary * (1 - sixPercent) + (zaryte ? ZARYTE_RUBY_HIT : RUBY_HIT) * sixPercent;
		}
		if (ammo.startsWith("opal") || ammo.startsWith("pearl"))
		{
			double chance = (ammo.startsWith("opal") ? 0.05 : 0.06) * (diary ? 1.1 : 1.0);
			double proc = RollMath.expectedHit(accuracy, bonus, maxHit + bonus, minimum) + (1 - accuracy) * bonus;
			return ordinary * (1 - chance) + proc * chance;
		}
		if (ammo.startsWith("diamond"))
		{
			double chance = (diary ? 0.11 : 0.10) * ascensionFactor;
			return ordinary * (1 - chance) + RollMath.expectedHit(1, 0, multiply(maxHit, zaryte ? 126 : 115, 100), minimum) * chance;
		}
		if (ammo.startsWith("onyx"))
		{
			double chance = (diary ? 0.121 : 0.11) * ascensionFactor;
			return ordinary * (1 - chance) + RollMath.expectedHit(accuracy, 0, multiply(maxHit, zaryte ? 132 : 120, 100), minimum) * chance;
		}
		if (ammo.startsWith("dragonstone"))
		{
			return ordinary * (1 - sixPercent) + RollMath.expectedHit(accuracy, bonus, maxHit + bonus, minimum) * sixPercent;
		}
		return ordinary;
	}

	/** Current Hopper effect applies only to one-handed crossbows. */
	public static boolean hopperApplies(Loadout loadout)
	{
		GearItem shield = loadout.get(GearSlot.SHIELD);
		return shield != null && shield.getId() == 32879 && loadout.getWeapon() != null
			&& !loadout.getWeapon().isTwoHanded() && isCategory(loadout, "crossbow");
	}

	// The Wiki gives the Hopper's reduced accuracy, damage and effect chance, but not how they round. Not confirmed in
	// game.
	private static double hopperExtra(AttackRequest request, String ammo, boolean zaryte, double accuracy, int maxHit, int minimum)
	{
		double a = accuracy * 2 / 3;
		double ordinary = expectedScaledHit(a, 0, maxHit, 1, 3, minimum);
		if (!ammo.endsWith("(e)")) return HOPPER_CHANCE * ordinary;
		double diary = request.context.isKandarinDiary() ? 1.1 : 1;
		int bonus = flatBoltBonus(request, ammo, zaryte);
		double p = 0;
		double proc = ordinary;
		if (ammo.startsWith("ruby") && request.context.getCurrentHp() >= 10)
		{
			p = .06 * diary;
			proc = (zaryte ? ZARYTE_RUBY_HIT : RUBY_HIT) / 3;
		}
		else if (ammo.startsWith("diamond"))
		{
			p = .10 * diary;
			proc = expectedScaledHit(1, 0, multiply(maxHit, zaryte ? 126 : 115, 100), 1, 3, minimum);
		}
		else if (ammo.startsWith("onyx"))
		{
			p = .11 * diary;
			proc = expectedScaledHit(a, 0, multiply(maxHit, zaryte ? 132 : 120, 100), 1, 3, minimum);
		}
		else if (ammo.startsWith("dragonstone"))
		{
			p = .06 * diary;
			proc = expectedScaledHit(a, bonus, maxHit + bonus, 1, 3, minimum);
		}
		else if (ammo.startsWith("opal") || ammo.startsWith("pearl"))
		{
			p = (ammo.startsWith("opal") ? .05 : .06) * diary;
			proc = expectedScaledHit(a, bonus, maxHit + bonus, 1, 3, minimum) + (1 - a) * (bonus / 3);
		}
		// Conditional: first bolt must not proc for a second proc to occur.
		return HOPPER_CHANCE * (ordinary + (1 - p) * p / 3 * (proc - ordinary));
	}

	public DpsResult magic(AttackRequest request, Loadout loadout) { return magicVariant(request, loadout, false); }

	/** Defensive autocast / powered longrange: no powered Accurate +2. */
	public DpsResult magicDefensive(AttackRequest request, Loadout loadout)
	{
		return loadout.getWeapon() == null || isCategory(loadout, "salamander") ? UNAVAILABLE : magicVariant(request, loadout, true);
	}

	private DpsResult magicVariant(AttackRequest request, Loadout loadout, boolean defensive)
	{
		SpellStats spell = request.spell;
		boolean powered = spell == null && isPoweredStaff(loadout);
		boolean standard = spell != null && spell.getSpellbook().equals("standard");
		int effectiveAccuracy = RollMath.prayerLevel(request.levels.getMagic(), request.prayers.getMagicAccuracy()) + (powered && !defensive ? 11 : 9);
		if (isWearingVoid(loadout, "void mage helm")) effectiveAccuracy = multiply(effectiveAccuracy, 29, 20);
		int attackBonus = loadout.getOffensive().getMagic();
		if (powered && wearing(loadout, "tumeken")) attackBonus *= 3;
		boolean twinflame = wearing(loadout, "twinflame staff");
		boolean smoke = standard && (twinflame || wearing(loadout, "smoke battlestaff") || wearing(loadout, "mystic smoke staff"));
		GearItem shield = loadout.get(GearSlot.SHIELD);
		boolean tome = standard && isCharged(shield) && name(shield).equals("tome of " + spell.getElement());
		long attackRoll = RollMath.attackRoll(effectiveAccuracy, attackBonus);
		if (smoke) attackRoll = multiply(attackRoll, 110, 100);
		if (tome && spell.getElement().equals("water")) attackRoll = multiply(attackRoll, 11, 10);

		int maxHit = magicDamageBonuses(request, loadout, magicMaxHit(request, loadout, powered), smoke);
		int minHit = spell != null && spell.isSunfire() && spell.getElement().equals("fire") ? maxHit / 10 : 0;
		if (tome) maxHit = multiply(maxHit, 11, 10);
		boolean confliction = wearing(loadout, "confliction gauntlets") && (loadout.getWeapon() == null || !loadout.getWeapon().isTwoHanded());
		double accuracy = magicAccuracy(attackRoll, DEFENCE_ROLL, confliction);
		if (wearing(loadout, "brimstone ring"))
		{
			accuracy = accuracy * 0.75 + magicAccuracy(attackRoll, multiply(DEFENCE_ROLL, 9, 10), confliction) * 0.25;
		}
		double expected = RollMath.expectedHit(accuracy, minHit, maxHit, 1);
		int maximum = Math.max(1, maxHit);
		if (wearing(loadout, "sanguinesti"))
		{
			expected = expected * 0.8 + RollMath.expectedHit(accuracy, minHit + 8, maxHit + 8, 1) * 0.2;
			maximum = maxHit + 8;
		}
		if (fullSet(loadout, AHRIM))
		{
			expected = expected * 0.75 + expectedScaledHit(accuracy, minHit, maxHit, 13, 10, 1) * 0.25;
			maximum = Math.max(1, multiply(maxHit, 13, 10));
		}
		if (standard && twinflame && (spell.getName().endsWith("Bolt") || spell.getName().endsWith("Blast") || spell.getName().endsWith("Wave")))
		{
			// The second splat copies the already-clamped main hit and may be zero.
			if (includeNonXpDamage) expected += expectedTwinflameHit(accuracy, minHit, maxHit);
			maximum += multiply(Math.max(1, maxHit), 2, 5);
		}
		int speed = twinflame ? 6 : powered ? attackSpeed(loadout, 5) : standard && wearing(loadout, "harmonised nightmare staff") ? 4 : 5;
		String poweredName = powered || spell == null && isCategory(loadout, "salamander") ? loadout.getWeapon().getName() : "";
		String attackName = spell == null ? poweredName : spell.getName();
		String attackType = defensive ? (powered ? "magic longrange: " : "defensive autocast: ") + attackName
			: attackName.isEmpty() ? "magic" : "magic: " + attackName;
		return new DpsResult(expected / (speed * RollMath.SECONDS_PER_TICK), accuracy, expected, maximum, speed, attackType, attackRoll,
			spell == null ? "" : spell.getName());
	}

	private static int magicMaxHit(AttackRequest request, Loadout loadout, boolean powered)
	{
		GearItem weapon = loadout.getWeapon();
		int magic = request.levels.getMagic();
		SpellStats spell = request.spell;
		if (spell != null)
		{
			if (spell.getName().equals("Magic Dart")) return magic / 10 + 10;
			return elementalMaxHit(spell, magic) + (spell.getSpellbook().equals("standard") && !spell.getElement().isEmpty() ? spell.getElementalUnlockBonus() : 0);
		}
		if (isCategory(loadout, "salamander"))
		{
			if (!RangedAmmo.strengthApplies(loadout.get(GearSlot.AMMO), weapon)) return 0;
			int bonus;
			switch (weapon.getId())
			{
				case 10149: bonus = 56; break;
				case 10146: bonus = 59; break;
				case 10147: bonus = 77; break;
				case 10148: bonus = 92; break;
				case 28834: bonus = 104; break;
				default: return 0;
			}
			return (magic * (64 + bonus) + 320) / 640;
		}
		if (!powered) return 0;
		String staff = name(weapon);
		if (staff.contains("warped sceptre")) return Math.max(1, (8 * magic + 96) / 37);
		int offset = staff.contains("trident of the seas") ? -5 : staff.contains("thammaron") ? -8 : staff.contains("accursed sceptre") ? -6
			: staff.contains("trident of the swamp") ? -2 : staff.contains("sanguinesti") ? 0 : staff.contains("tumeken") ? 1
			: staff.contains("eye of ayak") ? -6 : staff.contains("zorya's tome") ? -10 : Integer.MIN_VALUE;
		return offset == Integer.MIN_VALUE ? 0 : Math.max(1, magic / 3 + offset);
	}

	/** Everything except the charged tome, which is applied after the Sunfire minimum. */
	private static int magicDamageBonuses(AttackRequest request, Loadout loadout, int maxHit, boolean smoke)
	{
		if (maxHit <= 0) return 0;
		SpellStats spell = request.spell;
		if (spell != null && spell.getName().endsWith("Bolt") && wearing(loadout, "chaos gauntlets")) maxHit += 3;
		if (spell != null && !spell.getElement().isEmpty()
			&& (wearing(loadout, "elemental amulet") || name(loadout.get(GearSlot.NECK)).equals("amulet of " + spell.getElement()))) maxHit += 2;
		int magicDamage = loadout.getBonuses().getMagicDamage();
		if (isWearingVoid(loadout, "void mage helm") && isWearingEliteVoid(loadout)) magicDamage += 50;
		if (spell != null && spell.getSpellbook().equals("ancient"))
		{
			for (String piece : new String[]{"virtus mask", "virtus robe top", "virtus robe bottom"})
			{
				if (wearing(loadout, piece)) magicDamage += 30;
			}
		}
		if (spell == null && wearing(loadout, "tumeken")) magicDamage = Math.min(1000, magicDamage * 3);
		if (smoke) magicDamage += 100;
		return maxHit + multiply(maxHit, magicDamage + (int) Math.round(request.prayers.getMagicDamagePercent() * 10), 1000);
	}

	public static int elementalMaxHit(SpellStats spell, int magic)
	{
		String name = spell.getName();
		if (spell.getElement().isEmpty()) return spell.getMaxHit();
		if (name.endsWith("Strike")) return magic >= 13 ? 8 : magic >= 9 ? 6 : magic >= 5 ? 4 : 2;
		if (name.endsWith("Bolt")) return magic >= 35 ? 12 : magic >= 29 ? 11 : magic >= 23 ? 10 : 9;
		if (name.endsWith("Blast")) return magic >= 59 ? 16 : magic >= 53 ? 15 : magic >= 47 ? 14 : 13;
		if (name.endsWith("Wave")) return magic >= 75 ? 20 : magic >= 70 ? 19 : magic >= 65 ? 18 : 17;
		return magic >= 95 ? 24 : magic >= 90 ? 23 : magic >= 85 ? 22 : 21;
	}

	private static double magicAccuracy(long attack, long defence, boolean confliction)
	{
		return confliction ? conflictionAccuracy(attack, defence) : RollMath.normalAccuracy(attack, defence);
	}

	public static double conflictionAccuracy(long attack, long defence)
	{
		double one = RollMath.normalAccuracy(attack, defence);
		double two = RollMath.fangAccuracy(attack, defence);
		return two / (1 + two - one);
	}

	private static double expectedScaledHit(double accuracy, int minHit, int maxHit, int numerator, int denominator, int minimum)
	{
		if (maxHit <= 0 || accuracy <= 0) return 0;
		double total = 0;
		for (int hit = minHit; hit <= maxHit; hit++) total += Math.max(minimum, multiply(hit, numerator, denominator));
		return accuracy * total / (maxHit - minHit + 1.0);
	}

	private static double expectedTwinflameHit(double accuracy, int minHit, int maxHit)
	{
		if (maxHit <= 0 || accuracy <= 0) return 0;
		double total = 0;
		for (int hit = minHit; hit <= maxHit; hit++) total += multiply(Math.max(1, hit), 2, 5);
		return accuracy * total / (maxHit - minHit + 1.0);
	}

	private static int effectiveRangedStrength(Loadout loadout)
	{
		int rangedStrength = loadout.getBonuses().getRangedStrength() + (quiverApplies(loadout) ? 1 : 0);
		GearItem ammo = loadout.get(GearSlot.AMMO);
		if (ammo != null && ammo.getBonuses().getRangedStrength() > 0 && !RangedAmmo.strengthApplies(ammo, loadout.getWeapon()))
		{
			rangedStrength -= ammo.getBonuses().getRangedStrength();
		}
		if (wearing(loadout, "toxic blowpipe") || wearing(loadout, "blazing blowpipe"))
		{
			// The empty blowpipe has no strength of its own; a charged one adds 20 plus its darts.
			rangedStrength += Math.max(0, 20 - loadout.getWeapon().getBonuses().getRangedStrength());
		}
		return rangedStrength;
	}

	public static boolean quiverApplies(Loadout loadout)
	{
		GearItem cape = loadout.get(GearSlot.CAPE);
		GearItem ammo = loadout.get(GearSlot.AMMO);
		if (cape == null || ammo == null || !RangedAmmo.strengthApplies(ammo, loadout.getWeapon())) return false;
		String ammunition = name(ammo);
		if (!ammunition.contains("arrow") && !ammunition.contains("bolt") || ammo.getId() == 4740) return false;
		String name = name(cape);
		return name.contains("blessed dizana") || name.contains("dizana's max cape") || name.contains("dizana's quiver") && isCharged(cape);
	}

	private static int attackSpeed(Loadout loadout, int fallback)
	{
		GearItem weapon = loadout.getWeapon();
		return weapon == null || weapon.getSpeed() <= 0 ? fallback : weapon.getSpeed();
	}

	private static boolean isPoweredStaff(Loadout loadout)
	{
		String weapon = name(loadout.getWeapon());
		if (weapon.contains("accursed sceptre (a)") || weapon.contains("thammaron's sceptre (a)")) return false;
		return isCategory(loadout, "powered staff") || isCategory(loadout, "powered book") || wearingAny(loadout, POWERED);
	}

	private static boolean isWearingVoid(Loadout loadout, String helm)
	{
		return wearing(loadout, helm) && wearing(loadout, "void knight gloves")
			&& (wearing(loadout, "void knight top") || wearing(loadout, "elite void top"))
			&& (wearing(loadout, "void knight robe") || wearing(loadout, "elite void robe"));
	}

	private static boolean isWearingEliteVoid(Loadout loadout)
	{
		return wearing(loadout, "elite void top") && wearing(loadout, "elite void robe") && wearing(loadout, "void knight gloves");
	}

	private static int crystalArmourPieces(Loadout loadout)
	{
		return (wearing(loadout, "crystal helm") ? 1 : 0) + (wearing(loadout, "crystal legs") ? 2 : 0) + (wearing(loadout, "crystal body") ? 3 : 0);
	}

	private static long applyInquisitorBonus(Loadout loadout, long value)
	{
		int pieces = (wearing(loadout, "inquisitor's great helm") ? 1 : 0) + (wearing(loadout, "inquisitor's hauberk") ? 2 : 0)
			+ (wearing(loadout, "inquisitor's plateskirt") ? 2 : 0);
		return pieces == 0 ? value : multiply(value, 200 + pieces, 200);
	}

	private static boolean wearing(Loadout loadout, String marker) { return loadout.containsName(marker); }

	private static boolean wearingAny(Loadout loadout, String... pieces)
	{
		for (String piece : pieces)
		{
			if (wearing(loadout, piece)) return true;
		}
		return false;
	}

	private static boolean fullSet(Loadout loadout, String... pieces)
	{
		for (String piece : pieces)
		{
			if (!wearing(loadout, piece)) return false;
		}
		return true;
	}

	private static String name(GearItem item) { return item == null ? "" : item.getNormalizedName(); }

	private static boolean isCategory(Loadout loadout, String category)
	{
		return loadout.getWeapon() != null && loadout.getWeapon().getCategory().toLowerCase(Locale.ROOT).equals(category);
	}

	private static boolean isCharged(GearItem item) { return item != null && item.getVersion().equalsIgnoreCase("charged"); }

	private static int multiply(int value, int numerator, int denominator)
	{
		return (int) Math.floor((double) value * numerator / denominator);
	}

	private static long multiply(long value, int numerator, int denominator)
	{
		return (long) Math.floor((double) value * numerator / denominator);
	}
}
