package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleScoring.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;

public class LevelDefenceParityTest
{

	@Test
	public void lowerLevelsAndExplicitDefensiveAttacksMatchReference() throws Exception
	{
		int cases = 0;
		var errors = new ArrayList<String>();
		try (
			var in = new BufferedReader(
				new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("wiki-level-defence-vectors.tsv")), StandardCharsets.UTF_8)
			)
		)
		{
			for (String line; (line = in.readLine()) != null; )
			{
				if (line.startsWith("#"))
				{
					continue;
				}
				var r = line.split("\\t");
				int level = Integer.parseInt(r[1]),
					w = Integer.parseInt(r[2]),
					a = Integer.parseInt(r[3]),
					distance = Integer.parseInt(r[6]);
				boolean range = r[0].equals("ranged"),
					defensive = r[4].startsWith("Defensive") || r[4].equals("Longrange");
				var lv = defenceTraining(new GearCatalog.Levels(level, level, level, level, level, level, Map.of("ctl_chin_distance", distance)), defensive);
				double[] actual;
				if (r[0].equals("melee"))
				{
					var stats = Arrays.stream(r[12].split(",")).mapToInt(Integer::parseInt).toArray();
					var e = GearCatalog.ITEMS.get(w);
					var st = e.styles
						.stream()
						.filter(s -> s.damage == GearCatalog.Damage.STAB && s.stance == TrainingMath.Stance.AGGRESSIVE)
						.findFirst()
						.orElseThrow();
					var p = CrabOptimizerCalls.score(
						List.of(new CrabOptimizer.Gear(e, stats[0], stats[1], stats[2], stats[3])),
						st,
						lv,
						TrainingMath.Skill.STRENGTH,
						1
					);
					actual = new double[] { p.accuracy, p.maxHit, p.dps * p.ticks * .6, p.ticks, p.dps, p.xp };
				}
				else
				{
					var kit = new EnumMap<GearSlot, Item>(GearSlot.class);
					kit.put(GearSlot.WEAPON, WeaponFixtureInputsTest.weapon(w, range));
					if (a != 0)
					{
						kit.put(GearSlot.AMMO, ITEMS.get(a));
					}
					var p = score(
						kit,
						range,
						lv,
						false,
						PrayerBonuses.NONE,
						1,
						r[5].equals("-") ? null : Spell.valueOf(r[5]),
						0,
						Map.of(),
						false,
						range && !defensive ? RangedStance.RAPID : RangedStance.AUTO
					);
					assertNotNull(line, p);
					var d = p.result;
					actual = new double[] { d.getAccuracy(), d.getMaxHit(), d.getExpectedHit(), d.getAttackSpeed(), d.getDps(), p.xp };
				}
				for (int i = 0; i < 5; i++)
				{
					if (Math.abs(actual[i] - Double.parseDouble(r[7 + i])) > 1e-8)
					{
						errors.add(line + " actual " + Arrays.toString(actual));
						break;
					}
				}
				double expectedXp = Double.parseDouble(r[11]) * 3600 * .875 * (defensive ? (range ? 2 : 1) : r[0].equals("magic") ? 2 : 4);
				if (!defensive && !r[5].equals("-"))
				{
					expectedXp += (Spell.valueOf(r[5]).baseXp * 6000) / Double.parseDouble(r[10]);
				}
				if (Math.abs(expectedXp - actual[5]) > 1e-6)
				{
					errors.add("XP " + line + " actual " + actual[5]);
				}
				cases++;
			}
		}
		assertEquals(59, cases);
		assertTrue(errors.size() + " mismatches " + errors.subList(0, Math.min(12, errors.size())), errors.isEmpty());
	}

	@Test
	public void defensiveSearchHasSeparateCacheKeyAndExactKit()
	{
		var lv = new GearCatalog.Levels(75, 75, 75, 75, 75, 75);
		var def = defenceTraining(lv, true);
		var owned = Set.of(841, 882, 1381, 11905);
		var normal = new StyleQuery(true, lv, owned, Map.of(), false, false, PrayerBonuses.NONE, 1, 882, null, false);
		var defensive = new StyleQuery(true, def, owned, Map.of(), false, false, PrayerBonuses.NONE, 1, 882, null, false);
		assertNotEquals(normal, defensive);
		var r = search(true, def, owned, Map.of(), 0, false, PrayerBonuses.NONE, 1, 882, null);
		assertFalse(r.isEmpty());
		assertEquals("ranged longrange", r.get(0).result.getAttackType());
		assertEquals(r.get(0).result.getDps() * 1.75 * 3600, r.get(0).xp, 1e-8);
		var m = search(false, def, owned, Map.of(), 0, false, PrayerBonuses.NONE, 1, 0, Spell.FIRE_STRIKE);
		assertFalse(m.isEmpty());
		assertTrue(m.get(0).attack().startsWith("defensive autocast"));
		assertEquals(m.get(0).result.getDps() * .875 * 3600, m.get(0).xp, 1e-8);
	}
}
