package com.keida.ctl;

import static com.keida.ctl.Spell.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class AdditionalMagicTest
{

	static final GearCatalog.Levels MAX = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("ancient", 1, "underground_pass", 1, "slayer", 99));

	static OtherStyleOptimizer.Item item(int id)
	{
		return OtherStyleOptimizer.ITEMS.get(id);
	}

	static StyleScoring.Plan score(int staff, int shield, Spell spell, Map<Integer, Long> prices)
	{
		var kit = new EnumMap<GearSlot, OtherStyleOptimizer.Item>(GearSlot.class);
		kit.put(GearSlot.WEAPON, item(staff));
		if (shield > 0)
		{
			kit.put(GearSlot.SHIELD, item(shield));
		}
		return StyleScoring.score(kit, false, MAX, false, PrayerBonuses.NONE, 1, spell, 0, prices);
	}

	@Test
	public void fireSupplyModesAndCosts()
	{
		var price = Map.of(565, 100L, 556, 5L, 554, 7L, 20718, 400L, 28931, 2000L, 28929, 10L, 20716, 1000L);
		var regular = score(1381, 20714, FIRE_WAVE, price);
		var searing = score(1381, 20714, SEARING_WAVE, price);
		assertNotNull(searing);
		assertEquals(regular.result.getMaxHit(), searing.result.getMaxHit());
		assertTrue(searing.xp > regular.xp);
		assertEquals(regular.result.getAccuracy() * 12, searing.result.getExpectedHit(), 1e-8); // uniform successful 2..22
		assertEquals(200, OtherStyleOptimizerCalls.spellCost(SEARING_WAVE, item(1381), item(20714), price), 1e-8);
		assertEquals(215, OtherStyleOptimizerCalls.spellCost(SUNFIRE_WAVE, item(30634), item(20714), price), 1e-8); // 100 blood + 25 air + 70 sunfire + 20 page
		assertNull(score(1381, 0, SEARING_WAVE, price));
		assertNotNull(score(30634, 0, SUNFIRE_WAVE, price));
		assertEquals(3000L, (long) StyleAcquisitionCalls.scenarioPrices(price, Set.of(), SEARING_WAVE).get(20714));
		assertEquals(2000L, (long) StyleAcquisitionCalls.scenarioPrices(price, Set.of(20716), SEARING_WAVE).get(20714));
		assertTrue(
			OtherStyleOptimizerCalls.search(false, MAX, Set.of(1381, 20714), price, 0, false, PrayerBonuses.NONE, 1)
				.stream()
				.noneMatch(p -> p.spell != null && p.spell.manualSupply())
		);
	}

	@Test
	public void ibanAndDartAreNotUniversalSpells()
	{
		var iban = score(12658, 20714, IBAN_BLAST, Map.of(560, 100L));
		assertNotNull(iban);
		assertEquals(25, iban.result.getMaxHit());
		assertEquals(120000, iban.upkeep, 0);
		assertNull(score(1381, 0, IBAN_BLAST, Map.of()));
		var dart = score(4170, 0, MAGIC_DART, Map.of(558, 5L, 560, 100L));
		assertNotNull(dart);
		assertEquals(19, dart.result.getMaxHit());
		assertEquals(144000, dart.upkeep, 0);
		assertNull(score(1381, 0, MAGIC_DART, Map.of()));
		var locked = new GearCatalog.Levels(99, 99, 99, 99, 99, 99);
		assertFalse(IBAN_BLAST.unlocked(locked));
		assertFalse(MAGIC_DART.unlocked(locked));
	}

	@Test
	public void staffVariantsAndPassiveUpkeep()
	{
		var price = Map.of(565, 100L, 556, 5L, 21820, 200L, 560, 100L, 562, 50L, 554, 10L, 12934, 50L);
		var a = score(27679, 0, WAVE, price);
		assertNotNull(a);
		assertEquals(5, a.result.getAttackSpeed());
		assertEquals(390000, a.upkeep, 1e-8);
		assertTrue(StyleAcquisition.owns(Set.of(27665), 27679));
		assertNotNull(score(27788, 0, ICE_BARRAGE, Map.of()));
		assertNull(score(27679, 0, UNDEAD_GRASP, Map.of()));
		assertEquals(2 * 100 * 1500, score(25731, 0, null, price).upkeep, 0);
		assertEquals(score(11905, 0, null, price).upkeep, score(22288, 0, null, price).upkeep, 0);
		assertEquals(125 * .875, OtherStyleOptimizerCalls.spellCost(WAVE, item(11791), price), 1e-8);
		assertNotNull(score(12904, 0, WAVE, price));
		assertFalse(OtherStyleOptimizer.ITEMS.containsKey(28796)); // rat-only staff
	}
}
