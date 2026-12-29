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

public class ReferenceReconciliationTest
{

	@Test
	public void conditionalBarbedProxyMatchesRealItemArithmetic() throws Exception
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99);
		try (
			var reader = new BufferedReader(
				new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("wiki-barbed-proxy-vectors.tsv")), StandardCharsets.UTF_8)
			)
		)
		{
			int count = 0;
			for (String line; (line = reader.readLine()) != null; )
			{
				if (line.startsWith("#"))
				{
					continue;
				}
				var v = line.split("\\t");
				int id = Integer.parseInt(v[0]);
				assertTrue(compatibleAmmo(ITEMS.get(881), ITEMS.get(id)));
				var p = score(
					Map.of(GearSlot.WEAPON, ITEMS.get(id), GearSlot.AMMO, ITEMS.get(881)),
					true,
					lv,
					false,
					PrayerBonuses.NONE,
					1,
					null,
					0,
					Map.of(881, 100L),
					false,
					RangedStance.RAPID
				);
				assertNotNull(p);
				double[] actual = { p.result.getAccuracy(), p.result.getMaxHit(), p.result.getExpectedHit(), p.result.getAttackSpeed(), p.result.getDps() };
				for (int i = 0; i < actual.length; i++)
				{
					assertEquals(Double.parseDouble(v[i + 1]), actual[i], 1e-9);
				}
				assertEquals((Double.parseDouble(v[3]) * 3.5 * 6000) / Double.parseDouble(v[4]), p.xp, 1e-7);
				count++;
			}
			assertEquals(3, count);
		}
		assertFalse(compatibleAmmo(ITEMS.get(881), ITEMS.get(861)));
		assertFalse(compatibleAmmo(ITEMS.get(881), ITEMS.get(28869)));
	}

	@Test
	public void sickleAndUtilityWeaponsKeepTheirIndividualStances()
	{
		var lv = new GearCatalog.Levels(1, 1, 1, 1, 1, 10);
		for (int id : new int[] { 22433, 22435, 24693, 24695, 33709, 33711, 19941, 25644 })
		{
			var e = GearCatalog.ITEMS.get(id);
			assertNotNull(e);
			assertTrue(lv.permits(e));
			assertFalse(e.styles.isEmpty());
			assertEquals(id == 19941 || id == 25644 ? 6 : 5, e.ticks);
			assertEquals(id == 19941, e.twoHanded);
		}
		assertNotEquals(GearCatalog.equivalentId(22433), GearCatalog.equivalentId(22435));
	}

	@Test
	public void pendantStatesAreNotInterchangeableAndDoNotSpendTeleportCharges()
	{
		var inert = ITEMS.get(29892);
		var active = ITEMS.get(29893);
		assertTrue(inert.matches(false));
		assertFalse(inert.matches(true));
		assertTrue(active.matches(false));
		assertTrue(active.matches(true));
		assertTrue(inert.ownedOnly());
		assertTrue(active.ownedOnly());
		assertEquals(2, active.gear.getBonuses().getPrayer());
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99);
		var kit = Map.of(GearSlot.WEAPON, ITEMS.get(861), GearSlot.AMMO, ITEMS.get(882), GearSlot.NECK, active);
		var p = score(kit, true, lv, false, PrayerBonuses.NONE, 1, null, 0, Map.of(882, 1L));
		assertNotNull(p);
		var ledger = TrainingResources.style(p, true, lv, false, 1, Map.of(882, 1L));
		assertTrue(
			ledger
				.lines()
				.stream()
				.filter(l -> l.physical)
				.allMatch(l -> l.itemId == 882)
		);
	}
}
