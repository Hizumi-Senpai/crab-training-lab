package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;
import static com.keida.ctl.TrainingMath.Skill.*;
import static net.runelite.api.gameval.ItemID.*;
import static org.junit.Assert.*;

import com.bestdps.reference.calc.*;
import com.bestdps.reference.data.*;
import java.util.*;
import org.junit.Test;

public class BestDpsParityTest
{

	private static final MonsterStats CRAB = new MonsterStats(
		net.runelite.api.gameval.NpcID.GEMSTONE_CRAB,
		"Gemstone Crab",
		"",
		160,
		50000,
		5,
		1,
		1,
		0,
		MonsterDefences.ZERO,
		List.of(),
		false,
		"",
		0
	);

	private static CrabOptimizer.Gear gear(int id, int stab, int slash, int crush, int str)
	{
		return new CrabOptimizer.Gear(ITEMS.get(id), stab, slash, crush, str);
	}

	private static Loadout loadout(List<CrabOptimizer.Gear> gear)
	{
		Map<GearSlot, GearItem> map = new EnumMap<>(GearSlot.class);
		for (var g : gear)
		{
			var e = g.entry;
			GearSlot slot = GearSlot.valueOf(e.slot.name());
			map.put(
				slot,
				new GearItem(
					e.id,
					e.name,
					"",
					slot,
					"",
					e.ticks,
					e.twoHanded,
					true,
					true,
					0,
					new StatBlock(g.stab, g.slash, g.crush, 0, 0, 0, 0, 0, 0),
					StatBlock.ZERO,
					new StatBlock(0, 0, 0, 0, 0, g.str, 0, 0, 0),
					GearRequirements.NONE
				)
			);
		}
		return new Loadout(map);
	}

	private static DpsResult reference(List<CrabOptimizer.Gear> gear, Style s, Levels l)
	{
		return reference(gear, s, l, CrabOptimizer.Boost.NONE);
	}

	private static DpsResult reference(List<CrabOptimizer.Gear> gear, Style s, Levels l, CrabOptimizer.Boost boost)
	{
		var request = new OptimizationRequest(
			CRAB,
			CombatStyle.MELEE,
			new PlayerLevels(boost.level(l.attack), boost.level(l.strength), l.defence, l.ranged, l.magic, 1, l.hp),
			new PrayerBonuses(boost.accuracy, boost.strength, 1, 1, 1),
			null,
			0,
			CandidateMode.OWNED_ONLY,
			true,
			false,
			OwnedItems.EMPTY,
			1
		);
		int a = s.stance == TrainingMath.Stance.ACCURATE ? 3 : s.stance == TrainingMath.Stance.CONTROLLED ? 1 : 0;
		int str = s.stance == TrainingMath.Stance.AGGRESSIVE ? 3 : s.stance == TrainingMath.Stance.CONTROLLED ? 1 : 0;
		return new DpsCalculator().compareMeleeStance(request, loadout(gear), s.damage.name().toLowerCase(Locale.ROOT), a, str);
	}

	@Test
	public void allSupportedStancesAcrossLevelAndGearMatrix()
	{
		List<CrabOptimizer.Gear> weapons = List.of(
			gear(ABYSSAL_WHIP, 0, 82, 0, 82),
			gear(DRAGON_SCIMITAR, 8, 67, -2, 66),
			gear(OSMUMTENS_FANG, 105, 75, 0, 103),
			gear(DUAL_MACUAHUITL, 115, -4, 121, 81)
		);
		int cases = 0;
		for (var w : weapons)
		{
			for (var s : w.entry.styles)
			{
				for (int a : new int[] { 82, 90, 99 })
				{
					for (int str : new int[] { 75, 85, 99 })
					{
						for (boolean extra : new boolean[] { false, true })
						{
							List<CrabOptimizer.Gear> kit = new ArrayList<>(List.of(w));
							if (extra)
							{
								kit.add(gear(TZHAAR_CAPE_FIRE, 1, 1, 1, 4));
								kit.add(gear(NZONE_BERZERKER_RING, 0, 0, 0, 8));
							}
							Levels lv = new Levels(a, str, 80, 80, 80, 80);
							var ctl = CrabOptimizerCalls.score(kit, s, lv, STRENGTH, 1);
							var ref = reference(kit, s, lv);
							String description = w.entry.name + " " + s + " " + a + "/" + str + " extra=" + extra;
							assertEquals(description + " accuracy", ref.getAccuracy(), ctl.accuracy, 1e-10);
							assertEquals(description + " DPS", ref.getDps(), ctl.dps, 1e-10);
							cases++;
						}
					}
				}
			}
		}
		assertEquals(270, cases);
	}

	@Test
	public void fullMoonDifferenceIsExplicitAndExplained()
	{
		var kit = List.of(
			gear(DUAL_MACUAHUITL, 115, -4, 121, 81),
			gear(BLOOD_MOON_HELM, 0, 0, 0, 4),
			gear(BLOOD_MOON_CHESTPLATE, 0, 0, 0, 4),
			gear(BLOOD_MOON_TASSETS, 0, 0, 0, 2)
		);
		var l = new Levels(80, 80, 80, 80, 80, 80);
		var s = GearCatalog.categoryStyles("Spiked").get(1);
		var ctl = CrabOptimizerCalls.score(kit, s, l, STRENGTH, 1);
		var ref = reference(kit, s, l);
		double p = ctl.accuracy;
		// Shared engine carries CTL's exact 33/100 correction.
		double refTicks = 4 - p * .33 - p * p * .33 * .67;
		assertEquals(ref.getExpectedHit(), ctl.dps * ctl.ticks * .6, 1e-10);
		assertEquals(ref.getDps(), ref.getExpectedHit() / (refTicks * .6), 1e-10);
		assertEquals(ref.getDps(), ctl.dps, 1e-10);
		assertEquals(4 - p * .33 - p * p * .33 * .67, ctl.ticks, 1e-12);
	}

	@Test
	public void allBoostScenariosMatchReferenceAndPreserveRequirements()
	{
		var kit = List.of(gear(DRAGON_SCIMITAR, 8, 67, -2, 66));
		var s = GearCatalog.categoryStyles("Slash Sword").get(1);
		var lv = new Levels(80, 80, 80, 80, 80, 80);
		assertEquals(97, CrabOptimizer.Boost.SUPER.level(80));
		assertEquals(118, CrabOptimizer.Boost.SUPER.level(99));
		double none = CrabOptimizerCalls.score(kit, s, lv, STRENGTH, 1).dps;
		for (var boost : CrabOptimizer.Boost.values())
		{
			var ctl = CrabOptimizer.score(kit, s, lv, STRENGTH, 1, boost);
			assertEquals(reference(kit, s, lv, boost).getDps(), ctl.dps, 1e-10);
			assertTrue(ctl.dps >= none);
		}
		var fang = gear(OSMUMTENS_FANG, 105, 75, 0, 103);
		assertTrue(CrabOptimizer.rank(List.of(fang), lv, STRENGTH, false, 1, CrabOptimizer.Boost.SUPER_PIETY).isEmpty());
	}
}
