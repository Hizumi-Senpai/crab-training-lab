package com.keida.ctl;

import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class OtherStyleOptimizerTest
{

	static final GearCatalog.Levels MAX = new GearCatalog.Levels(99, 99, 99, 99, 99, 99);

	@Test
	public void distinctExperienceFormulas()
	{
		assertEquals(126000, StyleScoring.rate(true, 10, 2, 0, 1), 1e-8);
		assertEquals(63000, StyleScoring.rate(false, 10, 4, 0, 1), 1e-8);
		assertEquals(63000 + 44.5 * 1200, StyleScoring.rate(false, 10, 5, 44.5, 1), 1e-8);
		assertEquals(0, TrainingMath.Stance.CONTROLLED.share(TrainingMath.Skill.RANGED), 0);
		assertEquals(0, TrainingMath.Stance.CONTROLLED.share(TrainingMath.Skill.MAGIC), 0);
	}

	@Test
	public void blowpipeWithMasoriUsesCompatibleDarts()
	{
		var owned = Set.of(12926, 27235, 27238, 27241, 22109, 19547, 31097);
		var plans = OtherStyleOptimizerCalls.search(true, MAX, owned, Map.of(11230, 1000L, 12934, 200L), 0, false, PrayerBonuses.NONE, .9);
		assertFalse(plans.isEmpty());
		var p = plans.get(0);
		assertEquals(12926, p.kit.get(GearSlot.WEAPON).gear.getId());
		assertEquals(11230, p.kit.get(GearSlot.AMMO).gear.getId());
		assertEquals(2, p.result.getAttackSpeed());
		assertTrue(p.xp > 0);
		assertEquals(0, p.cost);
		assertTrue(Double.isFinite(p.upkeep));
		var cheap = OtherStyleOptimizerCalls.search(true, MAX, owned, Map.of(25849, 200L, 12934, 200L), 0, false, PrayerBonuses.NONE, .9, 25849, null).get(0);
		assertEquals(25849, cheap.kit.get(GearSlot.AMMO).gear.getId());
		assertTrue(cheap.upkeep < p.upkeep);
	}

	@Test
	public void magicBaseExperienceAndLevelRestrictions()
	{
		var owned = Set.of(1381, 11905, 12002, 19544);
		var low = new GearCatalog.Levels(1, 1, 1, 1, 10, 10);
		var p = OtherStyleOptimizerCalls.search(false, low, owned, Map.of(558, 10L), 0, false, PrayerBonuses.NONE, 1).get(0);
		assertEquals(Spell.EARTH_STRIKE, p.spell);
		assertEquals(1381, p.kit.get(GearSlot.WEAPON).gear.getId());
		assertEquals(12000, StyleScoring.rate(false, 0, 5, 10, 1), .0001);
		var high = OtherStyleOptimizerCalls.search(false, MAX, owned, Map.of(21880, 100L), 0, false, PrayerBonuses.NONE, 1, 0, Spell.SURGE).get(0);
		assertEquals(Spell.SURGE, high.spell);
		assertEquals(1381, high.kit.get(GearSlot.WEAPON).gear.getId());
	}

	@Test
	public void budgetAndWeaponCompatibility()
	{
		var owned = Set.of(841);
		var prices = Map.of(861, 1000L, 19547, 1000000L, 892, 100L);
		var best = OtherStyleOptimizerCalls.search(true, MAX, owned, prices, 1000, false, PrayerBonuses.NONE, 1).get(0);
		assertTrue(best.cost <= 1000);
		assertEquals(861, best.kit.get(GearSlot.WEAPON).gear.getId());
		assertFalse(best.kit.containsKey(GearSlot.NECK));
		assertFalse(best.kit.containsKey(GearSlot.SHIELD));
		assertTrue(OtherStyleOptimizerCalls.search(true, MAX, owned, prices, 1000, false, PrayerBonuses.NONE, 1, 9144, null).isEmpty());
	}

	@Test
	public void unlimitedBudgetAddsZaryteVambracesWhenEligible()
	{
		var lv = new GearCatalog.Levels(82, 91, 80, 82, 81, 89);
		var owned = Set.of(12926, 27235, 27238, 27241, 22109, 19547, 31097, 2491, 11771);
		var prices = Map.of(26235, 120_000_000L, 11230, 1000L, 12934, 200L);
		var base = OtherStyleOptimizerCalls.search(true, lv, owned, prices, 0, false, PrayerBonuses.NONE, .9).get(0);
		var bis = OtherStyleOptimizerCalls.search(true, lv, owned, prices, Long.MAX_VALUE, false, PrayerBonuses.NONE, .9).get(0);
		assertEquals(2491, base.kit.get(GearSlot.HANDS).gear.getId());
		assertEquals(26235, bis.kit.get(GearSlot.HANDS).gear.getId());
		assertEquals(120_000_000L, bis.cost);
		assertTrue(bis.xp > base.xp);
		var restricted = OtherStyleOptimizerCalls.search(true, lv, owned, prices, 119_999_999L, false, PrayerBonuses.NONE, .9).get(0);
		assertEquals(2491, restricted.kit.get(GearSlot.HANDS).gear.getId());
		assertFalse(OtherStyleOptimizer.ITEMS.get(26235).eligible(new GearCatalog.Levels(82, 91, 44, 82, 81, 89), true));
	}

	@Test
	public void chargedWeaponsCanBePurchasedAndOwnedBaseIsRecognized()
	{
		assertEquals(12924, StyleAcquisition.purchaseId(12926));
		assertEquals(27277, StyleAcquisition.purchaseId(27275));
		assertFalse(StyleAcquisition.owns(Set.of(27277), 27275));
		var prices = Map.of(27275, 1_200_000_000L, 566, 100L, 562, 100L);
		var high = OtherStyleOptimizerCalls.search(false, MAX, Set.of(1381), prices, Long.MAX_VALUE, false, PrayerBonuses.NONE, 1);
		assertTrue(high.stream().anyMatch(p -> p.kit.get(GearSlot.WEAPON).gear.getId() == 27275 && p.cost == 1_200_000_000L));
		var no = OtherStyleOptimizerCalls.search(false, MAX, Set.of(1381), prices, 1_000_000_000L, false, PrayerBonuses.NONE, 1);
		assertFalse(no.stream().anyMatch(p -> p.kit.get(GearSlot.WEAPON).gear.getId() == 27275));
		var owned = OtherStyleOptimizerCalls.search(false, MAX, Set.of(27275), prices, 0, false, PrayerBonuses.NONE, 1);
		assertEquals(27275, owned.get(0).kit.get(GearSlot.WEAPON).gear.getId());
		assertEquals(0, owned.get(0).cost);
	}

	@Test
	public void newCatalogHasLevelAndUnlockGates()
	{
		assertTrue(OtherStyleOptimizer.ITEMS.size() > 400);
		assertFalse(OtherStyleOptimizer.ITEMS.get(28310).eligible(MAX, true));
		assertFalse(OtherStyleOptimizer.ITEMS.get(28313).eligible(MAX, false));
		var unlocks = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("leviathan", 1, "duke", 1, "prayer", 99));
		assertTrue(OtherStyleOptimizer.ITEMS.get(28310).eligible(unlocks, true));
		assertTrue(OtherStyleOptimizer.ITEMS.get(28313).eligible(unlocks, false));
		assertTrue(OtherStyleOptimizer.ITEMS.get(25985).eligible(unlocks, false));
		assertFalse(OtherStyleOptimizer.ITEMS.get(25985).eligible(MAX, false));
	}

	@Test
	public void fullCatalogBudgetSearchCompletes()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("leviathan", 1, "duke", 1, "prayer", 99));
		Map<Integer, Long> quotes = new HashMap<>();
		for (int id : OtherStyleOptimizer.ITEMS.keySet())
		{
			quotes.put(id, 1_000_000L + (id % 100) * 50_000L);
		}
		for (int id : OtherStyleOptimizer.SUPPLIES)
		{
			quotes.put(id, 100L);
		}
		for (boolean range : new boolean[] { true, false })
		{
			var plans = XpBenchmark.measure(0, range, lv, Set.of(), quotes, Long.MAX_VALUE);
			assertFalse(plans.isEmpty());
			assertTrue(plans.get(0).xp > 0);
		}
	}

	@Test
	public void futureRingsDoNotChangeUsableBaseline()
	{
		var lv = new GearCatalog.Levels(82, 91, 80, 90, 90, 89);
		var future = OtherStyleOptimizer.futureLevels(lv, true);
		var quotes = Map.of(28310, 90_000_000L, 28313, 70_000_000L, 11230, 1000L, 12934, 200L, 21880, 100L, 556, 5L);
		var owned = Set.of(12926, 1381, 27235, 27238, 27241);
		for (boolean range : new boolean[] { true, false })
		{
			int ring = range ? 28310 : 28313;
			var real = OtherStyleOptimizerCalls.search(range, lv, owned, quotes, Long.MAX_VALUE, false, PrayerBonuses.NONE, .9).get(0);
			assertFalse(real.kit.containsKey(GearSlot.RING));
			var possible = OtherStyleOptimizerCalls.search(range, future, owned, quotes, Long.MAX_VALUE, false, PrayerBonuses.NONE, .9);
			assertTrue(possible.stream().anyMatch(p -> p.kit.containsKey(GearSlot.RING) && p.kit.get(GearSlot.RING).gear.getId() == ring));
			assertFalse(OtherStyleOptimizer.ITEMS.get(ring).eligible(lv, range));
		}
		assertEquals(lv.ranged, future.ranged);
	}

	@Test
	public void twistedBowAtCrabAndSlotPreview()
	{
		var lv = new GearCatalog.Levels(82, 91, 80, 99, 90, 89);
		var owned = Set.of(12926, 27235, 27238, 27241, 2491, 22109);
		var quotes = Map.of(20997, 1_000_000_000L, 26235, 85_000_000L, 11230, 1000L, 11212, 1000L, 12934, 200L);
		var plans = OtherStyleOptimizerCalls.search(true, lv, owned, quotes, Long.MAX_VALUE, false, PrayerBonuses.NONE, .9);
		var bow = plans
			.stream()
			.filter(q -> q.kit.get(GearSlot.WEAPON).gear.getId() == 20997)
			.findFirst()
			.orElseThrow();
		var pipe = plans
			.stream()
			.filter(q -> q.kit.get(GearSlot.WEAPON).gear.getId() == 12926)
			.findFirst()
			.orElseThrow();
		assertTrue(pipe.xp > bow.xp);
		var base = OtherStyleOptimizerCalls.search(true, lv, owned, quotes, 0, false, PrayerBonuses.NONE, .9).get(0);
		var alternatives = OtherStyleOptimizerCalls.slotAlternatives(
			base,
			GearSlot.HANDS,
			true,
			lv,
			owned,
			quotes,
			Long.MAX_VALUE,
			false,
			PrayerBonuses.NONE,
			.9
		);
		assertTrue(alternatives.stream().anyMatch(q -> q.kit.get(GearSlot.HANDS).gear.getId() == 26235 && q.cost == 85_000_000L && q.xp > base.xp));
		assertFalse(OtherStyleOptimizer.ITEMS.get(20997).eligible(new GearCatalog.Levels(82, 91, 80, 84, 90, 89), true));
	}

	@Test
	public void ancientSpellRequiresQuestAndCompatibleStaff()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("ancient", 1));
		var locked = new GearCatalog.Levels(99, 99, 99, 99, 99, 99);
		var prices = Map.of(555, 5L, 560, 200L, 565, 300L, 21880, 100L, 556, 5L);
		var owned = Set.of(1381, 21006, 26241, 26243, 26245);
		var spell = Spell.ICE_BARRAGE;
		var plans = OtherStyleOptimizerCalls.search(false, lv, owned, prices, 0, false, PrayerBonuses.NONE, 1, 0, spell);
		assertFalse(plans.isEmpty());
		var plan = plans.get(0);
		assertEquals(21006, plan.kit.get(GearSlot.WEAPON).gear.getId());
		assertEquals(spell, plan.spell);
		assertTrue(plan.result.getMaxHit() >= 39);
		assertTrue(Double.isFinite(plan.upkeep));
		assertTrue(OtherStyleOptimizerCalls.search(false, locked, owned, prices, 0, false, PrayerBonuses.NONE, 1, 0, spell).isEmpty());
		assertTrue(OtherStyleOptimizerCalls.search(false, lv, Set.of(1381), prices, 0, false, PrayerBonuses.NONE, 1, 0, spell).isEmpty());
	}

	@Test
	public void rewardCapesStayOwnedOnlyButCanBeManuallyPreviewed()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99);
		var owned = Set.of(1381, 13121);
		var prices = Map.of(21791, 100L, 556, 5L, 21880, 100L);
		var base = OtherStyleOptimizerCalls.search(false, lv, owned, prices, Long.MAX_VALUE, false, PrayerBonuses.NONE, 1).get(0);
		assertEquals(13121, base.kit.get(GearSlot.CAPE).gear.getId());
		var rewards = OtherStyleOptimizerCalls.rewardCapeAlternatives(base, false, lv, owned, prices, 0, false, PrayerBonuses.NONE, 1);
		var preview = rewards
			.stream()
			.filter(q -> q.kit.get(GearSlot.CAPE).gear.getId() == 21791)
			.findFirst()
			.orElseThrow();
		assertTrue(OtherStyleOptimizer.manualCape(preview, owned));
		assertEquals(0, preview.cost);
		assertFalse(OtherStyleOptimizer.ITEMS.get(21791).eligible(new GearCatalog.Levels(99, 99, 99, 99, 74, 99), false));
		assertEquals(.28, OtherStyleOptimizer.recovery(OtherStyleOptimizer.ITEMS.get(9756)), 0);
		assertTrue(OtherStyleOptimizer.ITEMS.get(9756).rewardCape());
	}

	@Test
	public void ascensionUsesDedicatedBoltsAndRapidSpeed()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99);
		var prices = Map.of(34681, 200_000_000L, 34684, 300L, 34690, 500L, 34702, 500L, 34696, 600L, 34708, 600L, 21905, 100L);
		var plans = OtherStyleOptimizerCalls.search(true, lv, Set.of(), prices, Long.MAX_VALUE, false, PrayerBonuses.NONE, 1);
		var p = plans
			.stream()
			.filter(q -> q.kit.get(GearSlot.WEAPON).gear.getId() == 34681)
			.findFirst()
			.orElseThrow();
		assertEquals(2, p.result.getAttackSpeed());
		assertTrue(p.xp > 0);
		assertEquals(200_000_000L, p.cost);
		assertTrue(Set.of(34684, 34690, 34702, 34696, 34708).contains(p.kit.get(GearSlot.AMMO).gear.getId()));
		assertFalse(p.kit.containsKey(GearSlot.SHIELD));
		assertTrue(Double.isFinite(p.upkeep));
		assertTrue(OtherStyleOptimizerCalls.search(true, lv, Set.of(34681), prices, 0, false, PrayerBonuses.NONE, 1, 21905, null).isEmpty());
		assertTrue(OtherStyleOptimizerCalls.search(true, lv, Set.of(9185), prices, 0, false, PrayerBonuses.NONE, 1, 34684, null).isEmpty());
		assertFalse(OtherStyleOptimizer.ITEMS.get(34681).eligible(new GearCatalog.Levels(99, 99, 99, 79, 99, 99), true));
	}

	@Test
	public void ruptureGateAndSeekingArrow()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 90);
		var low = new GearCatalog.Levels(99, 99, 99, 99, 99, 89);
		var item = OtherStyleOptimizer.ITEMS.get(33639);
		assertTrue(item.eligible(lv, true));
		assertFalse(item.eligible(low, true));
		assertTrue(OtherStyleOptimizer.notableLocked(item));
		assertEquals(20, item.gear.getOffensive().getRanged());
		assertEquals(8, item.gear.getBonuses().getRangedStrength());
		var prices = Map.of(33639, 150_000_000L, 33595, 100L, 11212, 100L);
		var owned = Set.of(20997, 19547);
		var high = OtherStyleOptimizerCalls.search(true, lv, owned, prices, Long.MAX_VALUE, false, PrayerBonuses.NONE, 1).get(0);
		var before = OtherStyleOptimizerCalls.search(true, low, owned, prices, Long.MAX_VALUE, false, PrayerBonuses.NONE, 1).get(0);
		assertEquals(33639, high.kit.get(GearSlot.NECK).gear.getId());
		assertEquals(19547, before.kit.get(GearSlot.NECK).gear.getId());
		assertEquals(33595, high.kit.get(GearSlot.AMMO).gear.getId());
		assertTrue(high.xp > before.xp);
		assertFalse(OtherStyleOptimizer.ITEMS.get(28955).eligible(new GearCatalog.Levels(99, 99, 99, 74, 99, 99), true));
	}

	@Test
	public void exportActualCatalogManifestForCoverageAudit() throws Exception
	{
		var lines = new ArrayList<String>();
		lines.add("id\tstyle\tpolicy");
		for (int id : new TreeSet<>(GearCatalog.ITEMS.keySet()))
		{
			lines.add(id + "\tmelee\tmodeled");
		}
		for (var item : OtherStyleOptimizer.ITEMS.values())
		{
			lines.add(item.gear.getId() + "\t" + item.mode + "\t" + item.policy);
		}
		for (var item : OtherStyleOptimizer.THROWN.values())
		{
			lines.add(item.gear.getId() + "\tR\tthrown-supply");
		}
		for (int id : OtherStyleOptimizer.BLESSINGS.keySet())
		{
			lines.add(id + "\tB\tblessing");
		}
		var path = java.nio.file.Path.of("build/reports/ctl-catalog-ids.tsv");
		java.nio.file.Files.createDirectories(path.getParent());
		java.nio.file.Files.write(path, lines);
		assertTrue(lines.size() > 500);
	}

	@Test
	public void budgetCanPreviewLevelLocksWithoutChangingUsableGearOrStats()
	{
		var lv = new GearCatalog.Levels(82, 91, 80, 79, 81, 89);
		var owned = Set.of(861, 19547, 1381);
		var quotes = Map.of(
			20997,
			1_000_000_000L,
			34681,
			200_000_000L,
			33639,
			150_000_000L,
			27275,
			1_200_000_000L,
			28310,
			90_000_000L,
			34684,
			500L,
			33595,
			100L,
			21880,
			100L
		);
		var actual = OtherStyleOptimizerCalls.search(true, lv, owned, quotes, Long.MAX_VALUE, false, PrayerBonuses.NONE, 1);
		assertFalse(actual.stream().anyMatch(q -> q.kit.get(GearSlot.WEAPON).gear.getId() == 20997 || q.kit.get(GearSlot.WEAPON).gear.getId() == 34681));
		var possible = OtherStyleOptimizerCalls.search(true, lv, owned, quotes, Long.MAX_VALUE, false, PrayerBonuses.NONE, 1, 0, null, true);
		var bow = possible
			.stream()
			.filter(q -> q.kit.get(GearSlot.WEAPON).gear.getId() == 20997)
			.findFirst()
			.orElseThrow();
		assertEquals(33639, bow.kit.get(GearSlot.NECK).gear.getId());
		assertEquals("85 Ranged (you: 79)", bow.kit.get(GearSlot.WEAPON).missingRequirements(lv));
		assertEquals("90 Hitpoints (you: 89)", bow.kit.get(GearSlot.NECK).missingRequirements(lv));
		assertTrue(possible.stream().anyMatch(q -> q.kit.get(GearSlot.WEAPON).gear.getId() == 34681));
		assertFalse(possible.stream().anyMatch(q -> q.kit.containsKey(GearSlot.RING) && q.kit.get(GearSlot.RING).gear.getId() == 28310));
		var unlocked = OtherStyleOptimizer.futureLevels(lv, true);
		assertTrue(
			OtherStyleOptimizerCalls.search(true, unlocked, owned, quotes, Long.MAX_VALUE, false, PrayerBonuses.NONE, 1, 0, null, true)
				.stream()
				.anyMatch(q -> q.kit.containsKey(GearSlot.RING) && q.kit.get(GearSlot.RING).gear.getId() == 28310)
		);
		var capped = OtherStyleOptimizerCalls.search(true, lv, owned, quotes, 199_999_999L, false, PrayerBonuses.NONE, 1, 0, null, true);
		assertTrue(capped.stream().allMatch(q -> q.cost <= 199_999_999L));
		assertFalse(capped.stream().anyMatch(q -> q.kit.get(GearSlot.WEAPON).gear.getId() == 34681));
		var higher = new GearCatalog.Levels(82, 91, 80, 85, 85, 90);
		var scored = StyleScoring.score(bow.kit, true, higher, false, PrayerBonuses.NONE, 1, null, bow.cost, quotes);
		assertTrue(scored.xp > bow.xp);
		assertNull(StyleScoring.score(bow.kit, true, lv, false, PrayerBonuses.NONE, 1, null, bow.cost, quotes));
		var neck = OtherStyleOptimizer.slotAlternatives(
			actual.get(0),
			GearSlot.NECK,
			true,
			lv,
			owned,
			quotes,
			Long.MAX_VALUE,
			false,
			PrayerBonuses.NONE,
			1,
			true
		);
		assertTrue(neck.stream().anyMatch(q -> q.kit.get(GearSlot.NECK).gear.getId() == 33639));
		var magic = OtherStyleOptimizerCalls.search(false, lv, owned, quotes, Long.MAX_VALUE, false, PrayerBonuses.NONE, 1, 0, null, true);
		var shadow = magic
			.stream()
			.filter(q -> q.kit.get(GearSlot.WEAPON).gear.getId() == 27275)
			.findFirst()
			.orElseThrow();
		assertEquals("85 Magic (you: 81)", shadow.kit.get(GearSlot.WEAPON).missingRequirements(lv));
		assertTrue(
			OtherStyleOptimizerCalls.search(false, lv, owned, quotes, Long.MAX_VALUE, false, PrayerBonuses.NONE, 1, 0, Spell.ICE_BARRAGE, true).isEmpty()
		);
	}

	@Test
	public void blessingsDoNotReplaceInternalProjectileAndCapeSavingsCount()
	{
		var lv = MAX;
		var quotes = Map.of(11230, 1000L, 12934, 200L);
		var owned = Set.of(12926, 20235, 22947);
		var base = OtherStyleOptimizerCalls.search(true, lv, owned, quotes, 0, false, PrayerBonuses.NONE, 1, 11230, null).get(0);
		assertTrue(OtherStyleOptimizer.internalAmmo(base));
		assertTrue(OtherStyleOptimizer.freeAmmoSlot(base, true));
		assertEquals(11230, base.kit.get(GearSlot.AMMO).gear.getId());
		assertEquals(22947, OtherStyleOptimizer.bestBlessing(owned, 20235));
		assertEquals(20235, OtherStyleOptimizer.bestBlessing(Set.of(20235, 20220, 30384), 20235));
		assertEquals(0, OtherStyleOptimizer.bestBlessing(Set.of(30384), 0));
		var alternatives = OtherStyleOptimizerCalls.rewardCapeAlternatives(base, true, lv, owned, quotes, 0, false, PrayerBonuses.NONE, 1);
		var cape = alternatives
			.stream()
			.filter(q -> q.kit.get(GearSlot.CAPE).gear.getId() == 9756)
			.findFirst()
			.orElseThrow();
		assertEquals(base.xp, cape.xp, 1e-8);
		assertTrue(cape.upkeep < base.upkeep);
		assertTrue(OtherStyleOptimizer.capeImproves(base, cape, true));
		assertFalse(OtherStyleOptimizer.capeImproves(cape, base, true));
		var bow = OtherStyleOptimizerCalls.search(true, lv, Set.of(861, 20235), Map.of(892, 100L), 0, false, PrayerBonuses.NONE, 1).get(0);
		assertFalse(OtherStyleOptimizer.freeAmmoSlot(bow, true));
	}

	@Test
	public void newReviewedGearRequirementsAndAncientSceptre()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("ancient", 1, "secrets", 1, "strength", 99, "prayer", 99));
		assertTrue(OtherStyleOptimizer.ITEMS.get(27624).eligible(lv, false));
		assertFalse(OtherStyleOptimizer.ITEMS.get(27624).eligible(MAX, false));
		var prices = Map.of(555, 5L, 560, 200L, 565, 300L, 31106, 1000000L);
		var plan = OtherStyleOptimizerCalls.search(false, lv, Set.of(27624), prices, Long.MAX_VALUE, false, PrayerBonuses.NONE, 1, 0, Spell.ICE_BARRAGE).get(0);
		assertEquals(27624, plan.kit.get(GearSlot.WEAPON).gear.getId());
		assertEquals(31106, plan.kit.get(GearSlot.HANDS).gear.getId());
		assertTrue(OtherStyleOptimizer.ITEMS.get(27374).rewardCape());
		assertEquals(.20, OtherStyleOptimizer.recovery(OtherStyleOptimizer.ITEMS.get(27374)), 0);
		assertTrue(OtherStyleOptimizer.ITEMS.get(31096).eligible(lv, true));
		assertFalse(OtherStyleOptimizer.ITEMS.get(31096).eligible(new GearCatalog.Levels(99, 79, 99, 99, 99, 99, Map.of("strength", 79)), true));
	}

	@Test
	public void crystalSelfAmmoAndSetBonusAndComponentCosts()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("agility", 99, "elves", 1, "roving", 1, "smithing", 82, "crafting", 82));
		var prices = Map.of(25859, 100_000_000L, 23956, 5_000_000L, 23959, 3_000_000L);
		assertEquals(102_000_000L, StyleAcquisition.crystalAcquisition(25865, prices, lv));
		assertEquals(18_000_000L, StyleAcquisition.crystalAcquisition(23975, prices, lv));
		assertEquals(103_000_000L, StyleAcquisition.crystalAcquisition(25865, prices, MAX));
		assertEquals(0, StyleAcquisition.crystalAcquisition(25865, Map.of(25859, 100L), lv));
		var base = OtherStyleOptimizerCalls.search(true, lv, Set.of(25867), prices, 0, false, PrayerBonuses.NONE, 1).get(0);
		var owned = Set.of(25867, 23971, 23975, 23979, 27235, 27238, 27241);
		var plan = OtherStyleOptimizerCalls.search(true, lv, owned, prices, 0, false, PrayerBonuses.NONE, 1).get(0);
		assertEquals(4, base.result.getAttackSpeed());
		assertFalse(plan.kit.containsKey(GearSlot.AMMO));
		assertTrue(OtherStyleOptimizer.freeAmmoSlot(plan, true));
		assertEquals(0, base.upkeep, 0);
		assertEquals(
			Set.of(23971, 23975, 23979),
			Set.of(plan.kit.get(GearSlot.HEAD).gear.getId(), plan.kit.get(GearSlot.BODY).gear.getId(), plan.kit.get(GearSlot.LEGS).gear.getId())
		);
		assertEquals((base.result.getMaxHit() * 115) / 100, plan.result.getMaxHit());
		assertTrue(plan.xp > base.xp);
		assertTrue(Double.isNaN(plan.upkeep));
		assertTrue(OtherStyleOptimizerCalls.search(true, lv, owned, prices, 0, false, PrayerBonuses.NONE, 1, 11212, null).isEmpty());
		assertFalse(OtherStyleOptimizer.ITEMS.get(25867).eligible(MAX, true));
		var costs = new HashMap<Integer, Long>(prices);
		for (int id : new int[] { 25865, 23971, 23975, 23979 })
		{
			costs.put(id, StyleAcquisition.crystalAcquisition(id, prices, lv));
		}
		var paid = OtherStyleOptimizerCalls.search(true, lv, Set.of(), costs, Long.MAX_VALUE, false, PrayerBonuses.NONE, 1).get(0);
		assertEquals(138_000_000L, paid.cost);
	}

	@Test
	public void ascensionEnchantmentHalfProcMatchesIndependentMixture()
	{
		var prices = Map.of(34690, 500L, 34702, 500L, 34696, 600L, 34708, 600L);
		var owned = Set.of(34681);
		var plain = OtherStyleOptimizerCalls.search(true, MAX, owned, prices, 0, false, PrayerBonuses.NONE, 1, 34690, null).get(0);
		for (int id : new int[] { 34696, 34708 })
		{
			var proc = OtherStyleOptimizerCalls.search(true, MAX, owned, prices, 0, false, PrayerBonuses.NONE, 1, id, null).get(0);
			double chance = id == 34696 ? .05 : .055;
			int max = (plain.result.getMaxHit() * (id == 34696 ? 115 : 120)) / 100;
			double mean = max / 2.0 + 1.0 / (max + 1);
			double expected = plain.result.getExpectedHit() * (1 - chance) + mean * (id == 34696 ? 1 : plain.result.getAccuracy()) * chance;
			assertEquals(expected, proc.result.getExpectedHit(), 1e-8);
			assertEquals(2, proc.result.getAttackSpeed());
			assertTrue(proc.xp > plain.xp);
			assertTrue(OtherStyleOptimizerCalls.search(true, MAX, Set.of(9185), prices, 0, false, PrayerBonuses.NONE, 1, id, null).isEmpty());
		}
	}

	@Test
	public void zoryaNormalAttackScalingAndNightmareAcquisition()
	{
		var prices = Map.of(34725, 100_000_000L, 24422, 20_000_000L, 24511, 400_000_000L, 24514, 50_000_000L, 24517, 100_000_000L);
		var lo = new GearCatalog.Levels(99, 99, 99, 99, 85, 99);
		var start = OtherStyleOptimizerCalls.search(false, lo, Set.of(34725), prices, 0, false, PrayerBonuses.NONE, 1).get(0);
		var end = OtherStyleOptimizerCalls.search(false, MAX, Set.of(34725), prices, 0, false, PrayerBonuses.NONE, 1).get(0);
		assertEquals((18 * 115) / 100, start.result.getMaxHit());
		assertEquals((23 * 115) / 100, end.result.getMaxHit());
		assertEquals(3, end.result.getAttackSpeed());
		assertNull(end.spell);
		assertTrue(Double.isNaN(end.upkeep));
		assertEquals(34727, StyleAcquisition.purchaseId(34725));
		assertEquals(420_000_000L, StyleAcquisition.nightmareAcquisition(24423, prices));
		assertEquals(70_000_000L, StyleAcquisition.nightmareAcquisition(24424, prices));
		assertEquals(120_000_000L, StyleAcquisition.nightmareAcquisition(24425, prices));
		assertEquals(0, StyleAcquisition.nightmareAcquisition(24423, Map.of(24422, 10L)));
		assertFalse(OtherStyleOptimizer.ITEMS.get(24423).ownedOnly());
	}

	@Test
	public void voidSetsPreservedInRangedAndMagicSearch()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("prayer", 99));
		var price = Map.of(11230, 1000L, 12934, 200L, 556, 5L, 21880, 100L);
		var rangeBase = OtherStyleOptimizerCalls.search(true, lv, Set.of(12926), price, 0, false, PrayerBonuses.NONE, 1, 11230, null).get(0);
		var range = OtherStyleOptimizerCalls.search(
			true,
			lv,
			Set.of(12926, 11664, 13072, 13073, 8842, 2491),
			price,
			0,
			false,
			PrayerBonuses.NONE,
			1,
			11230,
			null
		).get(0);
		assertEquals(11664, range.kit.get(GearSlot.HEAD).gear.getId());
		assertEquals(8842, range.kit.get(GearSlot.HANDS).gear.getId());
		assertTrue(range.xp > rangeBase.xp);
		var magic = OtherStyleOptimizerCalls.search(
			false,
			lv,
			Set.of(1381, 11663, 13072, 13073, 8842),
			price,
			0,
			false,
			PrayerBonuses.NONE,
			1,
			0,
			Spell.SURGE
		).get(0);
		assertEquals(11663, magic.kit.get(GearSlot.HEAD).gear.getId());
		assertEquals(13072, magic.kit.get(GearSlot.BODY).gear.getId());
		assertEquals(13073, magic.kit.get(GearSlot.LEGS).gear.getId());
		assertFalse(OtherStyleOptimizer.ITEMS.get(11664).eligible(MAX, true));
	}

	@Test
	public void atlatlUsesStrengthGearAndRangedXpNotMeleeXp()
	{
		var owned = Set.of(29000, 7462, 1725, 11840);
		var prices = Map.of(28991, 100L, 23733, 4000L);
		var lv = new GearCatalog.Levels(80, 90, 80, 80, 80, 90);
		var best = OtherStyleOptimizerCalls.search(true, lv, owned, prices, 0, false, PrayerBonuses.NONE, 1).get(0);
		assertEquals(29000, best.kit.get(GearSlot.WEAPON).gear.getId());
		assertEquals(28991, best.kit.get(GearSlot.AMMO).gear.getId());
		assertEquals(1725, best.kit.get(GearSlot.NECK).gear.getId());
		assertEquals(7462, best.kit.get(GearSlot.HANDS).gear.getId());
		assertEquals(11840, best.kit.get(GearSlot.FEET).gear.getId());
		assertEquals(3, best.result.getAttackSpeed());
		assertEquals((int) (((90 + 8) * (40 + 12 + 10 + 4 + 64)) / 640.0 + .5), best.result.getMaxHit());
		assertEquals(best.result.getDps() * 4 * .875 * 3600, best.xp, 1e-8);
		var stronger = new GearCatalog.Levels(80, 99, 80, 80, 80, 90);
		assertTrue(
			OtherStyleOptimizerCalls.search(true, stronger, owned, prices, 0, false, PrayerBonuses.NONE, 1).get(0).result.getMaxHit() > best.result.getMaxHit()
		);
		var potion = OtherStyleOptimizerCalls.search(true, lv, owned, prices, 0, true, PrayerBonuses.NONE, 1).get(0);
		assertEquals(best.result.getMaxHit(), potion.result.getMaxHit());
		assertEquals(200000, best.upkeep, 0);
		assertFalse(OtherStyleOptimizer.ITEMS.get(29000).eligible(new GearCatalog.Levels(49, 90, 80, 80, 80, 90), true));
		var ordinary = OtherStyleOptimizerCalls.search(true, lv, Set.of(861, 11840, 1725), Map.of(892, 100L), 0, false, PrayerBonuses.NONE, 1).get(0);
		assertFalse(ordinary.kit.containsKey(GearSlot.NECK));
		assertFalse(ordinary.kit.containsKey(GearSlot.FEET));
		var eclipse = OtherStyleOptimizerCalls.search(true, lv, Set.of(29000, 29004, 29007, 29010), prices, 0, false, PrayerBonuses.NONE, 1).get(0);
		assertTrue(eclipse.kit.containsKey(GearSlot.HEAD));
		assertTrue(eclipse.kit.containsKey(GearSlot.BODY));
		assertTrue(eclipse.kit.containsKey(GearSlot.LEGS));
		assertEquals(eclipse.result.getDps() * 4 * .875 * 3600, eclipse.xp, 1e-8);
		assertEquals(300000, eclipse.upkeep, 1e-8);
	}

	@Test
	public void standaloneDartsAndKnivesHaveIndependentSlotsAndUpkeep()
	{
		var prices = Map.of(11230, 100L, 22804, 120L, 25849, 50L);
		var plan = OtherStyleOptimizerCalls.search(true, MAX, Set.of(11230, 22109), prices, 0, false, PrayerBonuses.NONE, 1).get(0);
		assertEquals(11230, plan.kit.get(GearSlot.WEAPON).gear.getId());
		assertFalse(plan.kit.containsKey(GearSlot.AMMO));
		assertTrue(OtherStyleOptimizer.freeAmmoSlot(plan, true));
		assertEquals(2, plan.result.getAttackSpeed());
		assertEquals(60000, plan.upkeep, 1e-8);
		assertEquals(GearSlot.AMMO, OtherStyleOptimizer.ITEMS.get(11230).gear.getSlot());
		assertEquals(GearSlot.WEAPON, OtherStyleOptimizer.THROWN.get(11230).gear.getSlot());
		assertTrue(OtherStyleOptimizerCalls.search(true, MAX, Set.of(), prices, 0, false, PrayerBonuses.NONE, 1).isEmpty());
		var budget = OtherStyleOptimizerCalls.search(true, MAX, Set.of(), prices, 1, false, PrayerBonuses.NONE, 1);
		assertTrue(budget.stream().anyMatch(q -> q.kit.get(GearSlot.WEAPON).gear.getId() == 22804 && q.cost == 0));
		assertTrue(OtherStyleOptimizerCalls.search(true, MAX, Set.of(11230), prices, 0, false, PrayerBonuses.NONE, 1, 11230, null).isEmpty());
	}

	@Test
	public void conventionalEnchantedBoltsAndBloodSpells()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("ancient", 1));
		var quotes = Map.of(21946, 100L, 21950, 200L, 565, 300L, 560, 100L, 566, 200L);
		var enchanted = OtherStyleOptimizerCalls.search(true, lv, Set.of(26374), quotes, 0, false, PrayerBonuses.NONE, 1, 21946, null).get(0);
		assertEquals(21946, enchanted.kit.get(GearSlot.AMMO).gear.getId());
		assertTrue(OtherStyleOptimizerCalls.search(true, lv, Set.of(34681), quotes, 0, false, PrayerBonuses.NONE, 1, 21946, null).isEmpty());
		var spell = Spell.BLOOD_BARRAGE;
		var blood = OtherStyleOptimizerCalls.search(false, lv, Set.of(4675), quotes, 0, false, PrayerBonuses.NONE, 1, 0, spell).get(0);
		assertEquals(29, blood.result.getMaxHit());
		assertEquals(5, blood.result.getAttackSpeed());
		assertEquals(blood.result.getDps() * 2 * .875 * 3600 + 51 * 1200, blood.xp, 1e-8);
		assertEquals(1200 * (4 * 300 + 4 * 100 + 200), blood.upkeep, 1e-8);
		assertTrue(OtherStyleOptimizerCalls.search(false, MAX, Set.of(4675), quotes, 0, false, PrayerBonuses.NONE, 1, 0, spell).isEmpty());
	}

	@Test
	public void karilExtraDamageDoesNotBecomeTrainingXp()
	{
		var owned = Set.of(4734, 4732, 4736, 4738, 12851);
		var quotes = Map.of(4740, 100L);
		var kit = new EnumMap<GearSlot, OtherStyleOptimizer.Item>(GearSlot.class);
		for (int id : owned)
		{
			var item = OtherStyleOptimizer.ITEMS.get(id);
			kit.put(item.gear.getSlot(), item);
		}
		kit.put(GearSlot.AMMO, OtherStyleOptimizer.ITEMS.get(4740));
		var extra = StyleScoring.score(kit, true, MAX, false, PrayerBonuses.NONE, 1, null, 0, quotes);
		assertNotNull(extra);
		assertTrue(extra.result.getDps() * 4 * .875 * 3600 > extra.xp);
		kit.remove(GearSlot.NECK);
		var base = StyleScoring.score(kit, true, MAX, false, PrayerBonuses.NONE, 1, null, 0, quotes);
		assertNotNull(base);
		assertEquals(base.result.getDps() * 4 * .875 * 3600, base.xp, 1e-8);
		assertEquals(22000, OtherStyleOptimizer.barrowsRepair(kit, 1), 0);
		assertEquals(222000, base.upkeep, 1e-8);
		assertFalse(OtherStyleOptimizer.ITEMS.containsKey(4938));
		assertTrue(OtherStyleOptimizer.ITEMS.containsKey(4937));
		assertTrue(OtherStyleOptimizerCalls.search(true, MAX, Set.of(9185), quotes, 0, false, PrayerBonuses.NONE, 1, 4740, null).isEmpty());
	}

	@Test
	public void allAncientsAndGraspSpellGatesAndXp()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("ancient", 1, "kingdom", 1));
		var quotes = Map.of(556, 5L, 554, 5L, 565, 300L, 560, 100L, 566, 200L);
		var smoke = OtherStyleOptimizerCalls.search(false, lv, Set.of(4675), quotes, 0, false, PrayerBonuses.NONE, 1, 0, Spell.SMOKE_BARRAGE).get(0);
		assertEquals(27, smoke.result.getMaxHit());
		assertEquals(smoke.result.getDps() * 2 * .875 * 3600 + 48 * 1200, smoke.xp, 1e-8);
		var grasp = OtherStyleOptimizerCalls.search(false, lv, Set.of(11791), quotes, 0, false, PrayerBonuses.NONE, 1, 0, Spell.UNDEAD_GRASP).get(0);
		assertEquals(grasp.result.getDps() * 2 * .875 * 3600 + 46.5 * 1200, grasp.xp, 1e-8);
		assertTrue(OtherStyleOptimizerCalls.search(false, MAX, Set.of(11791), quotes, 0, false, PrayerBonuses.NONE, 1, 0, Spell.UNDEAD_GRASP).isEmpty());
		assertTrue(OtherStyleOptimizerCalls.search(false, lv, Set.of(1381), quotes, 0, false, PrayerBonuses.NONE, 1, 0, Spell.UNDEAD_GRASP).isEmpty());
		assertTrue(OtherStyleOptimizerCalls.search(false, lv, Set.of(4710), quotes, 0, false, PrayerBonuses.NONE, 1, 0, Spell.ICE_BARRAGE).isEmpty());
		assertFalse(
			OtherStyleOptimizerCalls.search(
				false,
				lv,
				Set.of(4710, 4708, 4712, 4714, 12851),
				quotes,
				0,
				false,
				PrayerBonuses.NONE,
				1,
				0,
				Spell.ICE_BARRAGE
			).isEmpty()
		);
	}

	@Test
	public void componentBootsAndAtlatlSpecificStrengthBoost()
	{
		var lv = new GearCatalog.Levels(99, 90, 99, 99, 99, 99, Map.of("runecraft", 60));
		var prices = Map.of(31088, 100_000_000L, 13239, 10_000_000L, 13237, 20_000_000L, 13235, 5_000_000L, 31111, 200L, 28991, 100L, 23685, 20000L);
		assertEquals(137_400_000L, StyleAcquisition.treadsAcquisition(31097, prices, lv));
		assertEquals(110_800_000L, StyleAcquisition.treadsAcquisition(31091, prices, lv));
		assertEquals(0, StyleAcquisition.treadsAcquisition(31097, prices, MAX));
		var normal = OtherStyleOptimizerCalls.search(true, lv, Set.of(29000), prices, 0, false, PrayerBonuses.NONE, 1).get(0);
		var boost = OtherStyleOptimizerCalls.search(
			true,
			OtherStyleOptimizer.atlatlBoost(lv, true),
			Set.of(29000),
			prices,
			0,
			false,
			PrayerBonuses.NONE,
			1
		).get(0);
		assertTrue(boost.xp > normal.xp);
		assertEquals(normal.upkeep + 60000, boost.upkeep, 1e-8);
		assertEquals(lv.strength, 90);
		var bow = OtherStyleOptimizerCalls.search(true, lv, Set.of(861), prices, 0, false, PrayerBonuses.NONE, 1).get(0);
		assertEquals(
			bow.xp,
			OtherStyleOptimizerCalls.search(true, OtherStyleOptimizer.atlatlBoost(lv, true), Set.of(861), prices, 0, false, PrayerBonuses.NONE, 1).get(0).xp,
			1e-8
		);
	}

	@Test
	public void twinflameEchoIsDamageNotTrainingExperience()
	{
		var staff = OtherStyleOptimizer.ITEMS.get(30634);
		var kit = Map.of(GearSlot.WEAPON, staff);
		var p = StyleScoring.score(kit, false, MAX, false, PrayerBonuses.NONE, 1, Spell.FIRE_WAVE, 0, Map.of(565, 100L, 556, 5L));
		assertNotNull(p);
		assertEquals(6, p.result.getAttackSpeed());
		assertEquals(125000, p.upkeep, 1e-8);
		// 20 base hit + 10% = 22; successful main hits are clamped to at least one.
		double direct = (p.result.getAccuracy() * (11.0 + 1.0 / 23)) / 3.6;
		assertEquals(StyleScoring.rate(false, direct, 6, 42.5, 1), p.xp, 1e-6);
		assertTrue(p.result.getDps() > direct);
	}

	@Test
	public void newPoweredWeaponChargesAndUnchargedOwnership()
	{
		var price = Map.of(31111, 200L, 560, 100L, 562, 60L, 557, 5L, 9075, 30L, 561, 40L);
		assertEquals(200, OtherStyleOptimizerCalls.ayakCharge(price), 0);
		assertEquals(110, OtherStyleOptimizerCalls.ayakCharge(Map.of(560, 50L, 562, 10L)), 0);
		assertTrue(Double.isNaN(OtherStyleOptimizerCalls.ayakCharge(Map.of(560, 50L))));
		for (int[] pair : new int[][] {
			{ 31113, 31115, 3, 200 },
			{ 28585, 28583, 4, 145 },
			{ 34725, 34727, 3, 170 },
		})
		{
			assertFalse(StyleAcquisition.owns(Set.of(pair[1]), pair[0]));
			var p = StyleScoring.score(
				Map.of(GearSlot.WEAPON, OtherStyleOptimizer.ITEMS.get(pair[0])),
				false,
				MAX,
				false,
				PrayerBonuses.NONE,
				1,
				null,
				0,
				price
			);
			assertNotNull(p);
			assertEquals(pair[2], p.result.getAttackSpeed());
			assertEquals((6000.0 / pair[2]) * pair[3], p.upkeep, 1e-6);
		}
	}

	@Test
	public void elementalStaffRuneSavingsAndSpellGates()
	{
		var price = Map.of(556, 5L, 555, 6L, 554, 7L, 557, 8L, 560, 100L);
		assertEquals(100, OtherStyleOptimizerCalls.spellCost(Spell.WATER_BLAST, OtherStyleOptimizer.ITEMS.get(20730), price), 0);
		assertEquals(120, OtherStyleOptimizerCalls.spellCost(Spell.FIRE_BLAST, OtherStyleOptimizer.ITEMS.get(30634), price), 0);
		assertEquals(115, OtherStyleOptimizerCalls.spellCost(Spell.EARTH_BLAST, OtherStyleOptimizer.ITEMS.get(6562), price), 0); // mud supplies earth, not air
		assertFalse(Spell.FIRE_SURGE.unlocked(new GearCatalog.Levels(99, 99, 99, 99, 94, 99)));
	}

	@Test
	public void elementalEffectsSurviveDominancePruning()
	{
		var owned = Set.of(30634, 777, 34428, 12002, 19544);
		var p = OtherStyleOptimizerCalls.search(false, MAX, owned, Map.of(), 0, false, PrayerBonuses.NONE, 1, 0, Spell.FIRE_BOLT).get(0);
		assertEquals(777, p.kit.get(GearSlot.HANDS).gear.getId());
		assertEquals(34428, p.kit.get(GearSlot.NECK).gear.getId());
		assertFalse(OtherStyleOptimizer.ITEMS.get(34428).eligible(new GearCatalog.Levels(99, 99, 99, 99, 58, 99), false));
		assertTrue(OtherStyleOptimizer.ITEMS.get(777).ownedOnly());
	}

	@Test
	public void nightmareComponentQuotesCreditOwnedParts()
	{
		var prices = Map.of(24422, 20_000_000L, 24511, 400_000_000L);
		assertEquals(400_000_000L, StyleAcquisition.nightmareAcquisition(24423, prices, Set.of(24422)));
		assertEquals(20_000_000L, StyleAcquisition.nightmareAcquisition(24423, prices, Set.of(24511)));
		assertEquals(0, StyleAcquisition.nightmareAcquisition(24423, Map.of(), Set.of(24422, 24511)));
		assertEquals(-1, StyleAcquisition.nightmareAcquisition(24423, Map.of(), Set.of(24422)));
		var quotes = Map.of(24423, 0L);
		assertFalse(
			OtherStyleOptimizerCalls.search(false, MAX, Set.of(24422, 24511), quotes, 0, false, PrayerBonuses.NONE, 1)
				.stream()
				.anyMatch(p -> p.kit.get(GearSlot.WEAPON).gear.getId() == 24423)
		);
		assertTrue(
			OtherStyleOptimizerCalls.search(false, MAX, Set.of(24422, 24511), quotes, 1, false, PrayerBonuses.NONE, 1)
				.stream()
				.anyMatch(p -> p.kit.get(GearSlot.WEAPON).gear.getId() == 24423 && p.cost == 0)
		);
	}

	@Test
	public void chargedTomesConsumePagesOnlyForMatchingElement()
	{
		var staff = OtherStyleOptimizer.ITEMS.get(30634);
		var fire = OtherStyleOptimizer.ITEMS.get(20714);
		var water = OtherStyleOptimizer.ITEMS.get(25574);
		var earth = OtherStyleOptimizer.ITEMS.get(30064);
		var empty = OtherStyleOptimizer.ITEMS.get(20716);
		var price = Map.of(556, 5L, 554, 7L, 555, 6L, 557, 8L, 560, 100L, 20718, 400L, 25578, 600L, 30068, 800L, 562, 20L, 565, 100L);
		assertEquals(140, OtherStyleOptimizerCalls.spellCost(Spell.FIRE_BLAST, staff, fire, price), 0);
		assertEquals(120, OtherStyleOptimizerCalls.spellCost(Spell.FIRE_BLAST, staff, empty, price), 0);
		assertEquals(145, OtherStyleOptimizerCalls.spellCost(Spell.WATER_BLAST, staff, water, price), 0);
		assertEquals(155, OtherStyleOptimizerCalls.spellCost(Spell.EARTH_BLAST, staff, earth, price), 0);
		var air = OtherStyleOptimizer.ITEMS.get(1381);
		assertEquals(600, OtherStyleOptimizerCalls.spellCost(Spell.ICE_BARRAGE, air, water, price), 0); // no page consumed
	}

	@Test
	public void tomeStatesAndFragmentEffects()
	{
		var staff = OtherStyleOptimizer.ITEMS.get(1381);
		var charged = OtherStyleOptimizer.ITEMS.get(20714);
		var empty = OtherStyleOptimizer.ITEMS.get(20716);
		var spell = Spell.FIRE_WAVE;
		var unlocked = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("fragment_fire", 1));
		var a = StyleScoring.score(Map.of(GearSlot.WEAPON, staff, GearSlot.SHIELD, empty), false, MAX, false, PrayerBonuses.NONE, 1, spell, 0, Map.of());
		var b = StyleScoring.score(Map.of(GearSlot.WEAPON, staff, GearSlot.SHIELD, charged), false, MAX, false, PrayerBonuses.NONE, 1, spell, 0, Map.of());
		var c = StyleScoring.score(Map.of(GearSlot.WEAPON, staff, GearSlot.SHIELD, charged), false, unlocked, false, PrayerBonuses.NONE, 1, spell, 0, Map.of());
		assertEquals(20, a.result.getMaxHit());
		assertEquals(22, b.result.getMaxHit());
		assertEquals(24, c.result.getMaxHit());
		assertTrue(c.xp > b.xp && b.xp > a.xp);
		assertEquals(0, StyleScoring.effectiveSpell(Spell.WAVE, unlocked).getElementalUnlockBonus());
		assertFalse(StyleAcquisition.owns(Set.of(20716), 20714));
		assertEquals(400, StyleAcquisitionCalls.tomeAcquisition(20714, Map.of(20718, 400L), Set.of(20716)));
		assertEquals(1400, StyleAcquisitionCalls.tomeAcquisition(20714, Map.of(20718, 400L, 20716, 1000L), Set.of()));
		assertEquals(-1, StyleAcquisitionCalls.tomeAcquisition(20714, Map.of(20716, 1000L), Set.of()));
		var best = OtherStyleOptimizerCalls.search(false, MAX, Set.of(1381, 20714, 20716, 6889), Map.of(), 0, false, PrayerBonuses.NONE, 1, 0, spell).get(0);
		assertEquals(20714, best.kit.get(GearSlot.SHIELD).gear.getId());
	}

	@Test
	public void ownedRecipeComponentsAndConfliction()
	{
		var lv = new GearCatalog.Levels(99, 99, 99, 99, 99, 99, Map.of("runecraft", 99, "crafting", 99, "smithing", 99));
		var costs = Map.of(31088, 1000L, 31111, 2L, 13239, 300L, 13237, 400L, 13235, 500L, 31106, 30000L, 19544, 1000L, 25859, 20000L, 23959, 1500L);
		assertEquals(8000, StyleAcquisition.treadsAcquisition(31091, costs, lv, Set.of(31088, 13239)));
		assertEquals(16500, StyleAcquisition.treadsAcquisition(31097, costs, lv, Set.of(31091, 13237)));
		assertEquals(1000, StyleAcquisition.crystalAcquisition(25865, costs, lv, Set.of(25859)));
		assertEquals(30000, StyleAcquisitionCalls.conflictionAcquisition(costs, lv, Set.of(19544)));
		assertEquals(20000, StyleAcquisitionCalls.conflictionAcquisition(costs, lv, Set.of(19544, 31109)));
		assertEquals(21000, StyleAcquisitionCalls.conflictionAcquisition(costs, lv, Set.of(31109)));
		var glove = OtherStyleOptimizer.ITEMS.get(31106);
		assertFalse(glove.eligible(new GearCatalog.Levels(99, 99, 99, 99, 99, 89), false));
		var staff = OtherStyleOptimizer.ITEMS.get(1381);
		var base = StyleScoring.score(Map.of(GearSlot.WEAPON, staff), false, lv, false, PrayerBonuses.NONE, 1, Spell.WAVE, 0, Map.of());
		var with = StyleScoring.score(Map.of(GearSlot.WEAPON, staff, GearSlot.HANDS, glove), false, lv, false, PrayerBonuses.NONE, 1, Spell.WAVE, 0, Map.of());
		assertTrue(with.xp > base.xp);
	}
}
