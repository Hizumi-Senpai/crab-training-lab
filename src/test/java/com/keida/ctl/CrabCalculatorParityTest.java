package com.keida.ctl;

import static org.junit.Assert.*;

import com.bestdps.calc.*;
import com.bestdps.data.*;
import com.bestdps.reference.calc.CandidateMode;
import com.bestdps.reference.calc.CombatStyle;
import com.bestdps.reference.calc.OptimizationRequest;
import com.bestdps.reference.calc.OwnedItems;
import com.bestdps.reference.data.GearRequirements;
import com.bestdps.reference.data.MonsterDefences;
import com.bestdps.reference.data.MonsterStats;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.Test;

/** The shipped calculator only knows Gemstone Crab. The unreduced Best DPS
 * calculator, kept in the test sources, must give exactly the same answer for
 * every weapon in the catalogs with varied kits, levels, prayers and settings. */
public class CrabCalculatorParityTest
{

	static final MonsterStats CRAB = new MonsterStats(14779, "Gemstone Crab", "", 160, 50000, 5, 1, 1, 0, MonsterDefences.ZERO, List.of(), false, "", 0);
	static final List<String> FAMILIES = List.of(
		"void ",
		"elite void",
		"crystal ",
		"karil's",
		"ahrim's",
		"dharok's",
		"verac's",
		"inquisitor's",
		"obsidian ",
		"blood moon",
		"virtus",
		"amulet of the damned",
		"berserker necklace",
		"tome of",
		"brimstone",
		"confliction",
		"chaos gauntlets",
		"elemental amulet",
		"amulet of ",
		"dizana",
		"hopper",
		"bulwark",
		"defender",
		"twinflame"
	);
	final Random random = new Random(20261225);
	long compared, positive;

	static com.bestdps.reference.data.StatBlock stats(StatBlock s)
	{
		return new com.bestdps.reference.data.StatBlock(
			s.getStab(),
			s.getSlash(),
			s.getCrush(),
			s.getMagic(),
			s.getRanged(),
			s.getStrength(),
			s.getRangedStrength(),
			s.getMagicDamage(),
			s.getPrayer()
		);
	}

	static com.bestdps.reference.data.GearSlot slot(GearSlot s)
	{
		return com.bestdps.reference.data.GearSlot.valueOf(s.name());
	}

	static com.bestdps.reference.data.GearItem full(GearItem i)
	{
		return new com.bestdps.reference.data.GearItem(
			i.getId(),
			i.getName(),
			i.getVersion(),
			slot(i.getSlot()),
			i.getCategory(),
			i.getSpeed(),
			i.isTwoHanded(),
			true,
			false,
			0,
			stats(i.getOffensive()),
			stats(i.getDefensive()),
			stats(i.getBonuses()),
			GearRequirements.NONE
		);
	}

	static com.bestdps.reference.calc.Loadout full(Map<GearSlot, GearItem> kit)
	{
		var out = new EnumMap<com.bestdps.reference.data.GearSlot, com.bestdps.reference.data.GearItem>(com.bestdps.reference.data.GearSlot.class);
		kit.forEach((k, v) -> out.put(slot(k), full(v)));
		return new com.bestdps.reference.calc.Loadout(out);
	}

	private void same(String what, com.bestdps.reference.calc.DpsResult want, DpsResult got, boolean labels)
	{
		compared++;
		if (got.getDps() > 0)
		{
			positive++;
		}
		// Exact equality: both must do the same arithmetic in the same order.
		assertEquals(what + " dps", want.getDps(), got.getDps(), 0);
		assertEquals(what + " accuracy", want.getAccuracy(), got.getAccuracy(), 0);
		assertEquals(what + " hit", want.getExpectedHit(), got.getExpectedHit(), 0);
		assertEquals(what + " max", want.getMaxHit(), got.getMaxHit());
		assertEquals(what + " ticks", want.getAttackSpeed(), got.getAttackSpeed());
		assertEquals(what + " roll", want.getAttackRoll(), got.getAttackRoll());
		assertEquals(what + " spell", want.getSpellName(), got.getSpellName());
		if (labels && want.getDps() > 0)
		{
			assertEquals(what, want.getAttackType(), got.getAttackType());
		}
	}

	private double pick(double... values)
	{
		return values[random.nextInt(values.length)];
	}

	private int level()
	{
		return random.nextInt(5) == 0 ? 1 + random.nextInt(25) : 40 + random.nextInt(82);
	}

	private final class State
	{

		final int atk = level(),
			str = level(),
			rng = level(),
			mag = level(),
			hp = 10 + random.nextInt(90),
			now = 1 + random.nextInt(hp),
			stacks = random.nextInt(6),
			chin = 1 + random.nextInt(7);
		final boolean diary = random.nextBoolean();
		final double[] p = {
			pick(1, 1.05, 1.1, 1.15, 1.2, 1.25),
			pick(1, 1.05, 1.1, 1.15, 1.18, 1.23, 1.28),
			pick(1, 1.05, 1.1, 1.15, 1.18, 1.2),
			pick(1, 1.05, 1.1, 1.15, 1.18, 1.23),
			pick(1, 1.05, 1.1, 1.15, 1.18, 1.25),
			pick(0, 1, 2, 3, 4),
		};

		AttackRequest slim(SpellStats spell)
		{
			return new AttackRequest(
				new PlayerLevels(atk, str, rng, mag),
				new PrayerBonuses(p[0], p[1], p[2], p[3], p[4], p[5]),
				spell,
				new CombatContext(now, hp, stacks, diary, chin)
			);
		}

		OptimizationRequest full(CombatStyle style, SpellStats s)
		{
			var spell =
				s == null
					? null
					: new com.bestdps.reference.data.SpellStats(
							s.getName(),
							s.getMaxHit(),
							s.getMagicLevel(),
							s.getSpellbook(),
							s.getElement(),
							s.getElementalUnlockBonus(),
							s.isSunfire()
						);
			return new OptimizationRequest(
				CRAB,
				style,
				new com.bestdps.reference.calc.PlayerLevels(atk, str, 70, rng, mag, 1, hp),
				new com.bestdps.reference.calc.PrayerBonuses(p[0], p[1], p[2], p[3], p[4], p[5]),
				spell,
				0,
				CandidateMode.OWNED_ONLY,
				true,
				false,
				OwnedItems.EMPTY,
				1
			).withCombatContext(new com.bestdps.reference.calc.CombatContext(now, hp, stacks, false, diary, false, chin));
		}
	}

	/** Random accessories, biased towards completing the sets that have special rules. */
	private <T> void accessories(Map<GearSlot, T> kit, Map<GearSlot, List<T>> by, java.util.function.Function<T, GearItem> gear, boolean shield)
	{
		String family = random.nextInt(3) == 0 ? "" : FAMILIES.get(random.nextInt(FAMILIES.size()));
		for (var e : by.entrySet())
		{
			if (e.getKey() == GearSlot.WEAPON || e.getKey() == GearSlot.AMMO || (e.getKey() == GearSlot.SHIELD && !shield) || random.nextInt(5) == 0)
			{
				continue;
			}
			var pool = e.getValue();
			var matching = family.isEmpty()
				? List.<T>of()
				: pool
						.stream()
						.filter(i -> gear.apply(i).getNormalizedName().contains(family))
						.collect(Collectors.toList());
			if (!matching.isEmpty() && random.nextInt(8) != 0)
			{
				pool = matching;
			}
			kit.put(e.getKey(), pool.get(random.nextInt(pool.size())));
		}
	}

	@Test
	public void everyMeleeWeaponMatchesTheUnreducedCalculator()
	{
		var full = new com.bestdps.reference.calc.DpsCalculator();
		var slim = new DpsCalculator();
		var by = new EnumMap<GearSlot, List<GearItem>>(GearSlot.class);
		for (var e : GearCatalog.ITEMS.values())
		{
			var b = new StatBlock(random.nextInt(140) - 10, random.nextInt(140) - 10, random.nextInt(140) - 10, 0, 0, 0, 0, 0, 0);
			by.computeIfAbsent(GearSlot.valueOf(e.slot.name()), k -> new ArrayList<>()).add(
				new GearItem(
					e.id,
					e.name,
					"",
					GearSlot.valueOf(e.slot.name()),
					"",
					e.ticks,
					e.twoHanded,
					e.slot == GearCatalog.Slot.WEAPON
						? b
						: new StatBlock(random.nextInt(9) - 2, random.nextInt(9) - 2, random.nextInt(9) - 2, 0, 0, 0, 0, 0, 0),
					new StatBlock(random.nextInt(170), random.nextInt(170), random.nextInt(170), 0, random.nextInt(170), 0, 0, 0, 0),
					new StatBlock(0, 0, 0, 0, 0, random.nextInt(e.slot == GearCatalog.Slot.WEAPON ? 140 : 12), 0, 0, 2)
				)
			);
		}
		for (var w : by.get(GearSlot.WEAPON))
		{
			for (int n = 0; n < 40; n++)
			{
				Map<GearSlot, GearItem> kit = new EnumMap<>(GearSlot.class);
				kit.put(GearSlot.WEAPON, w);
				accessories(kit, by, i -> i, !w.isTwoHanded());
				// Complete the weapon's own set half the time; Blood Moon does not share its weapon's name.
				String own = w.getNormalizedName().equals("dual macuahuitl") ? "blood moon" : w.getNormalizedName().split(" ")[0];
				if ((own.endsWith("'s") || own.equals("blood moon")) && n % 2 == 0)
				{
					for (var e : by.entrySet())
					{
						if (e.getKey() != GearSlot.WEAPON)
						{
							for (var i : e.getValue())
							{
								if (i.getNormalizedName().startsWith(own))
								{
									kit.put(e.getKey(), i);
								}
							}
						}
					}
				}
				var state = new State();
				for (var style : GearCatalog.ITEMS.get(w.getId()).styles)
				{
					String type = style.damage.name().toLowerCase(Locale.ROOT);
					int a = style.stance == TrainingMath.Stance.ACCURATE ? 3 : style.stance == TrainingMath.Stance.CONTROLLED ? 1 : 0,
						s = style.stance == TrainingMath.Stance.AGGRESSIVE ? 3 : style.stance == TrainingMath.Stance.CONTROLLED ? 1 : 0;
					same(
						w.getName() + " " + type + " " + kit.values().stream().map(GearItem::getName).collect(Collectors.toList()),
						full.compareMeleeStance(state.full(CombatStyle.MELEE, null), full(kit), type, a, s),
						slim.melee(state.slim(null), new Loadout(kit), type, a, s),
						false
					);
				}
			}
		}
		assertTrue(compared + " " + positive, compared > 50_000 && positive > compared * .9);
	}

	@Test
	public void everyRangedAndMagicWeaponMatchesTheUnreducedCalculator()
	{
		var items = new ArrayList<OtherStyleOptimizer.Item>();
		for (var m : List.of(OtherStyleOptimizer.ITEMS, OtherStyleOptimizer.THROWN))
		{
			items.addAll(m.values());
		}
		for (boolean range : new boolean[] { true, false })
		{
			var by = new EnumMap<GearSlot, List<OtherStyleOptimizer.Item>>(GearSlot.class);
			for (var i : items)
			{
				if (i.matches(range) || i.gear.getSlot() == GearSlot.AMMO)
				{
					by.computeIfAbsent(i.gear.getSlot(), k -> new ArrayList<>()).add(i);
				}
			}
			for (var w : by.get(GearSlot.WEAPON))
			{
				var ammo = by
					.get(GearSlot.AMMO)
					.stream()
					.filter(a -> OtherStyleOptimizer.compatibleAmmo(a, w))
					.collect(Collectors.toList());
				for (int n = 0; n < Math.max(120, ammo.size() * 6); n++)
				{
					var kit = new EnumMap<GearSlot, OtherStyleOptimizer.Item>(GearSlot.class);
					kit.put(GearSlot.WEAPON, w);
					accessories(kit, by, i -> i.gear, !w.gear.isTwoHanded());
					if (!ammo.isEmpty() && n % 12 != 0)
					{
						kit.put(GearSlot.AMMO, ammo.get(n % ammo.size()));
					}
					else if (n % 3 == 0)
					{
						kit.put(GearSlot.AMMO, by.get(GearSlot.AMMO).get(random.nextInt(by.get(GearSlot.AMMO).size())));
					}
					String own = w.gear.getNormalizedName().split(" ")[0];
					if (own.endsWith("'s") && n % 2 == 0)
					{
						for (var e : by.entrySet())
						{
							if (e.getKey() != GearSlot.WEAPON)
							{
								for (var i : e.getValue())
								{
									if (i.gear.getNormalizedName().startsWith(own) || i.gear.getNormalizedName().startsWith("amulet of the damned"))
									{
										kit.put(e.getKey(), i);
									}
								}
							}
						}
					}
					var gear = new EnumMap<GearSlot, GearItem>(GearSlot.class);
					kit.forEach((k, v) -> gear.put(k, v.gear));
					var state = new State();
					var slimKit = new Loadout(gear);
					var fullKit = full(gear);
					boolean xp = n % 2 == 0;
					var full = new com.bestdps.reference.calc.DpsCalculator(xp);
					var slim = new DpsCalculator(xp);
					String what =
						w.gear.getName() +
						" " +
						gear
							.values()
							.stream()
							.map(i -> i.getName() + i.getVersion())
							.collect(Collectors.toList());
					assertEquals(what, com.bestdps.reference.calc.DpsCalculator.quiverApplies(fullKit), DpsCalculator.quiverApplies(slimKit));
					if (range)
					{
						var want = state.full(CombatStyle.RANGED, null);
						var got = state.slim(null);
						same(what, full.calculate(want, fullKit), slim.ranged(got, slimKit), true);
						same(what, full.compareRangedStance(want, fullKit, true), slim.rangedStance(got, slimKit, true), true);
						same(what, full.compareRangedStance(want, fullKit, false), slim.rangedStance(got, slimKit, false), true);
						same(what, full.compareRangedLongrange(want, fullKit), slim.rangedLongrange(got, slimKit), true);
						continue;
					}
					if (w.powered())
					{
						same(what, full.calculate(state.full(CombatStyle.MAGIC, null), fullKit), slim.magic(state.slim(null), slimKit), true);
						same(
							what,
							full.compareMagicDefensive(state.full(CombatStyle.MAGIC, null), fullKit),
							slim.magicDefensive(state.slim(null), slimKit),
							true
						);
					}
					var lv = new GearCatalog.Levels(
						99,
						99,
						99,
						99,
						Math.min(99, state.mag),
						99,
						Map.ofEntries(
							Map.entry("ctl_god_1", 1),
							Map.entry("ctl_god_2", 1),
							Map.entry("ctl_god_3", 1),
							Map.entry("ctl_god_charge", random.nextInt(2)),
							Map.entry("underground_pass", 1),
							Map.entry("slayer", 99),
							Map.entry("ancient", 1),
							Map.entry("kingdom", 1),
							Map.entry("fragment_fire", random.nextInt(2)),
							Map.entry("fragment_water", random.nextInt(2)),
							Map.entry("fragment_air", random.nextInt(2))
						)
					);
					for (int k = 0; k < 4; k++)
					{
						var spell = Spell.values()[random.nextInt(Spell.values().length)];
						if (!spell.allowed(w, lv, kit))
						{
							continue;
						}
						var s = StyleScoring.effectiveSpell(spell, lv, kit);
						same(what + " " + spell, full.calculate(state.full(CombatStyle.MAGIC, s), fullKit), slim.magic(state.slim(s), slimKit), true);
						same(
							what + " " + spell,
							full.compareMagicDefensive(state.full(CombatStyle.MAGIC, s), fullKit),
							slim.magicDefensive(state.slim(s), slimKit),
							true
						);
					}
				}
			}
		}
		assertTrue(compared + " " + positive, compared > 100_000 && positive > compared * .8);
	}
}
