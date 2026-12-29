package com.keida.ctl;

import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

/** Shared Item caches must never leak an answer between scenarios. */
public class ItemCacheTest
{

	@Test
	public void eligibilityFollowsEachLevelsInstance()
	{
		var levels = new ArrayList<GearCatalog.Levels>();
		for (int n : new int[] { 1, 40, 70, 75, 99 })
		{
			for (var extra : List.of(Map.<String, Integer>of(), Map.of("prayer", 99, "ancient", 1, "duke", 1, "leviathan", 1)))
			{
				levels.add(new GearCatalog.Levels(n, n, n, n, n, n, extra));
			}
		}
		int allowed = 0,
			denied = 0;
		for (int pass = 0; pass < 2; pass++)
		{
			for (var lv : levels)
			{
				for (var i : OtherStyleOptimizer.ITEMS.values())
				{
					for (boolean range : new boolean[] { true, false })
					{
						boolean expected = i.matches(range) && EquipmentRequirements.permits(lv, i.a, 0, i.d, i.r, i.m, i.h, i.extra, false);
						assertEquals(i.gear.getName(), expected, i.eligible(lv, range));
						if (expected)
						{
							allowed++;
						}
						else
						{
							denied++;
						}
					}
				}
			}
		}
		assertTrue(allowed > 0 && denied > 0);
	}

	@Test
	public void staffSuppliesOnlyItsOwnElements()
	{
		// ID -> supplied runes among air 556, water 555, earth 557, fire 554.
		var expected = Map.of(
			1381,
			Set.of(556),
			1383,
			Set.of(555),
			1385,
			Set.of(557),
			1387,
			Set.of(554),
			21006,
			Set.of(555),
			30634,
			Set.of(554, 555),
			4675,
			Set.<Integer>of()
		);
		for (int pass = 0; pass < 2; pass++)
		{
			for (var e : expected.entrySet())
			{
				for (int rune : new int[] { 556, 555, 557, 554, 558, 560, 565, 0 })
				{
					assertEquals(
						e.getKey() + "/" + rune,
						e.getValue().contains(rune),
						OtherStyleOptimizer.suppliesRune(OtherStyleOptimizer.ITEMS.get(e.getKey()), rune)
					);
				}
			}
		}
	}
}
