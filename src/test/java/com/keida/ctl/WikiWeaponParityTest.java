package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static org.junit.Assert.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;

/** Compare a fixed attack to independently generated data, not an optimizer self-test. */
public class WikiWeaponParityTest
{

	private static final double EPS = 1e-8;

	private static double[] actual(String[] row)
	{
		int wid = Integer.parseInt(row[2]),
			aid = Integer.parseInt(row[3]);
		if (row[0].equals("melee"))
		{
			var w = GearCatalog.ITEMS.get(wid);
			var stance = TrainingMath.Stance.valueOf(row[5].toUpperCase(Locale.ROOT));
			var damage = GearCatalog.Damage.valueOf(row[4].toUpperCase(Locale.ROOT));
			String named = row.length > 13 ? (row[13].equals("Thrust-Acc") ? "Thrust (accurate)" : row[13].equals("Thrust-Agg") ? "Thrust" : row[13]) : null;
			var style = w.styles
				.stream()
				.filter(s -> s.damage == damage && s.stance == stance && (named == null || s.name.equals(named)))
				.findFirst()
				.orElse(null);
			if (style == null)
			{
				return null;
			}
			int[] stats = Arrays.stream(row[12].split(",")).mapToInt(Integer::parseInt).toArray();
			var skill =
				stance == TrainingMath.Stance.ACCURATE
					? TrainingMath.Skill.ATTACK
					: stance == TrainingMath.Stance.DEFENSIVE
						? TrainingMath.Skill.DEFENCE
						: TrainingMath.Skill.STRENGTH;
			var r = CrabOptimizerCalls.score(List.of(new CrabOptimizer.Gear(w, stats[0], stats[1], stats[2], stats[3])), style, XpBenchmark.MAX, skill, 1);
			return new double[] { r.accuracy, r.maxHit, r.dps * r.ticks * .6, r.ticks, r.dps, r.xp };
		}
		boolean range = row[0].equals("ranged");
		var w = WeaponFixtureInputsTest.weapon(wid, range);
		var a = aid == 0 ? null : ITEMS.get(aid);
		var p = WeaponFixtureInputsTest.scoreKit(w, a, range, row[6].equals("-") ? null : Spell.valueOf(row[6]));
		if (p == null)
		{
			return null;
		}
		var r = p.result;
		return new double[] { r.getAccuracy(), r.getMaxHit(), r.getExpectedHit(), r.getAttackSpeed(), r.getDps(), p.xp };
	}

	private static String reason(String[] r, double[] a)
	{
		if (a == null)
		{
			return "unmodeled-stance-or-kit";
		}
		var different = new ArrayList<String>();
		String[] labels = { "accuracy", "max", "expected", "ticks", "dps", "xp" };
		for (int i = 0; i < 5; i++)
		{
			if (Math.abs(a[i] - Double.parseDouble(r[i + 7])) > EPS || !Double.isFinite(a[i]))
			{
				different.add(labels[i]);
			}
		}
		double damage = Double.parseDouble(r[9]),
			ticks = Double.parseDouble(r[10]);
		double xp = damage * (r[0].equals("magic") ? 1.75 : 3.5);
		if (r[0].equals("melee") && r[5].equals("Controlled"))
		{
			xp /= 3;
		}
		if (!r[6].equals("-"))
		{
			xp += r[6].equals("FIRE_SURGE") ? 50.5 : r[6].equals("GHOSTLY_GRASP") ? 22.5 : Double.NaN;
		}
		xp *= 6000 / ticks;
		if (!Double.isFinite(a[5]) || Math.abs(a[5] - xp) > 1e-6)
		{
			different.add(labels[5]);
		}
		return String.join(",", different);
	}

	@Test
	public void pinnedWeaponAndProjectileSweep() throws Exception
	{
		var report = new ArrayList<String>();
		var disputed = new ArrayList<String>();
		report.add("style\ttarget\tweapon\tammo\tattack_type\tstance\tspell\tstatus\tactual");
		int count = 0;
		try (
			var stream = getClass().getResourceAsStream("wiki-weapon-vectors.tsv");
			var in = new BufferedReader(new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8))
		)
		{
			for (String line; (line = in.readLine()) != null; )
			{
				if (line.startsWith("#"))
				{
					continue;
				}
				var row = line.split("\t");
				var actual = actual(row);
				String reason = reason(row, actual);
				var fields = Arrays.copyOf(row, 7);
				if (row.length > 13)
				{
					fields[5] += ":" + row[13];
				}
				var key = String.join("\t", fields);
				var result = key + "\t" + (reason.isEmpty() ? "match" : reason) + "\t" + Arrays.toString(actual);
				report.add(result);
				if (!reason.isEmpty())
				{
					disputed.add(key + "\t" + reason);
				}
				count++;
			}
		}
		Files.createDirectories(Path.of("build/reports"));
		Files.write(Path.of("build/reports/ctl-weapon-parity.tsv"), report);
		Files.write(Path.of("build/reports/ctl-weapon-disputed.tsv"), disputed);
		assertEquals(2867, count);
		try (var stream = getClass().getResourceAsStream("wiki-weapon-disputed.tsv"))
		{
			assertNotNull("Review generated disputed cases before locking baseline", stream);
			var expected = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).lines().collect(java.util.stream.Collectors.toList());
			assertEquals("Explicit unresolved cases must be reviewed, not silently changed", expected, disputed);
		}
	}
}
