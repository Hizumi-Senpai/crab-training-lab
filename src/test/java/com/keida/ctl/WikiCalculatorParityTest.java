package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;
import static com.keida.ctl.TrainingMath.*;
import static org.junit.Assert.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;

public class WikiCalculatorParityTest
{

	@Test
	public void pinnedIndependentWikiVectors() throws Exception
	{
		compare("wiki-crab-vectors.tsv", 478, 24);
	}

	@Test
	public void generatedCatalogWeaponSweep() throws Exception
	{
		compare("wiki-generated-vectors.tsv", 814, 0);
	}

	@Test
	public void soulreaperSustainedStacks() throws Exception
	{
		compare("wiki-soulreaper-vectors.tsv", 8, 0);
	}

	private void compare(String file, int expectedCount, int expectedMoon) throws Exception
	{
		int count = 0,
			moonCount = 0;
		var failures = new ArrayList<String>();
		try (
			var in = getClass().getResourceAsStream(file);
			var reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(in), StandardCharsets.UTF_8))
		)
		{
			String line;
			while ((line = reader.readLine()) != null)
			{
				if (line.startsWith("#") || line.isEmpty())
				{
					continue;
				}
				String[] x = line.split("\\t");
				int level = Integer.parseInt(x[0]);
				var kit = new ArrayList<CrabOptimizer.Gear>();
				for (var item : x[9].split(";"))
				{
					String[] v = item.split(",");
					var entry = ITEMS.get(Integer.parseInt(v[0]));
					assertNotNull("Missing item " + v[0], entry);
					kit.add(new CrabOptimizer.Gear(entry, Integer.parseInt(v[1]), Integer.parseInt(v[2]), Integer.parseInt(v[3]), Integer.parseInt(v[4])));
				}
				var weapon = kit.get(0);
				var stance = Stance.valueOf(x[3]);
				var damage = Damage.valueOf(x[2]);
				var style = weapon.entry.styles
					.stream()
					.filter(s -> s.name.equals(x[1]) && s.damage == damage && s.stance == stance)
					.findFirst()
					.orElseThrow(() -> new AssertionError(weapon.entry.name + " " + x[1] + " missing"));
				var lv = new Levels(level, level, 99, 99, 99, 99);
				var r = CrabOptimizerCalls.score(kit, style, lv, Skill.STRENGTH, 1);
				double accuracy = Double.parseDouble(x[4]),
					expected = Double.parseDouble(x[5]),
					ticks = Double.parseDouble(x[6]),
					dps = Double.parseDouble(x[7]);
				int max = Integer.parseInt(x[8]);
				boolean moon =
					kit
						.stream()
						.filter(g -> g.entry.moon)
						.count() == 3 &&
					weapon.entry.mechanic == Mechanic.MACUAHUITL;
				if (moon)
				{
					moonCount++;
					ticks = 4 - accuracy * .33 - accuracy * accuracy * .33 * .67;
					dps = expected / (ticks * .6);
				}
				int actualMax = r.maxHit;
				String desc = weapon.entry.name + " " + style + " level " + level + " items " + kit.size();
				if (
					Math.abs(r.accuracy - accuracy) > 1e-9 ||
					Math.abs(r.dps - dps) > 1e-9 ||
					Math.abs(r.ticks - ticks) > 1e-9 ||
					Math.abs(r.dps * r.ticks * .6 - expected) > 1e-9 ||
					actualMax != max
				)
				{
					failures.add(desc + " CTL " + r.accuracy + "/" + r.dps + "/" + actualMax + " Wiki " + accuracy + "/" + dps + "/" + max);
				}
				if (Math.abs(dps * 3600 * 3.5 * stance.share(Skill.STRENGTH) - r.xp) > 1e-5)
				{
					failures.add(desc + " XP mismatch");
				}
				count++;
			}
		}
		assertEquals(expectedCount, count);
		assertEquals(expectedMoon, moonCount);
		assertTrue(failures.toString(), failures.isEmpty());
	}
}
