package com.keida.ctl;

import static com.keida.ctl.UpgradePlannerTest.*;
import static org.junit.Assert.*;

import com.bestdps.data.GearSlot;
import com.keida.ctl.GearCatalog.Slot;
import java.util.*;
import java.util.function.*;
import javax.swing.*;
import org.junit.Test;

public class PinsTest
{

	private static GearCatalog.Levels pinned(GearCatalog.Levels lv, Object... slotsAndIds)
	{
		var pins = new Pins();
		for (int i = 0; i < slotsAndIds.length; i += 2)
		{
			pins.pin(slotsAndIds[i], (Integer) slotsAndIds[i + 1]);
		}
		return pins.apply(lv, "melee");
	}

	/** Every way to fill the slots, compared with the search on the same small shop. */
	@Test
	public void meleeSearchWithPinsMatchesEveryKit()
	{
		var random = new Random(91);
		int[] ids = { 4587, 28997, 28810, 29028, 24419, 29022, 24420, 29025, 24421, 29801, 19553, 22322, 6570, 21295 };
		int withPin = 0;
		for (int trial = 0; trial < 120; trial++)
		{
			var gear = new ArrayList<CrabOptimizer.Gear>();
			var price = new HashMap<Integer, Long>();
			for (int id : ids)
			{
				// Pinned gear can be worse than an empty slot, and must stay on all the same.
				gear.add(
					new CrabOptimizer.Gear(
						GearCatalog.ITEMS.get(id),
						random.nextInt(45) - 8,
						random.nextInt(45) - 8,
						random.nextInt(45) - 8,
						random.nextInt(35) - 8
					)
				);
				price.put(id, id == 4587 ? 0L : random.nextInt(7));
			}
			var pins = new TreeMap<Slot, Integer>();
			for (int n = 0; n < 1 + (trial % 2); n++)
			{
				var g = gear.get(random.nextInt(gear.size()));
				pins.put(g.entry.slot, g.entry.id);
			}
			if (pins.containsKey(Slot.SHIELD) && pins.containsKey(Slot.WEAPON))
			{
				pins.remove(Slot.WEAPON);
			}
			var args = new ArrayList<Object>();
			pins.forEach((s, id) ->
			{
				args.add(s);
				args.add(id);
				price.put(id, 0L);
			});
			var lv = pinned(MAX, args.toArray());
			var owned = new ArrayList<CrabOptimizer.Gear>();
			var have = new HashSet<Integer>();
			var quotes = new ArrayList<UpgradePlanner.Quote>();
			for (var g : gear)
			{
				if (price.get(g.entry.id) == 0)
				{
					owned.add(g);
					have.add(g.entry.id);
				}
				else
				{
					quotes.add(new UpgradePlanner.Quote(g, price.get(g.entry.id)));
				}
			}
			long budget = 1 + (trial % 18);
			var best = new TreeMap<Long, Double>();
			kits(gear, new ArrayList<>(List.of(Slot.values())), new ArrayList<>(), pins, kit ->
			{
				long cost = 0;
				for (var g : kit)
				{
					cost += price.get(g.entry.id);
				}
				if (cost > budget)
				{
					return;
				}
				for (var st : kit.get(0).entry.styles)
				{
					if (st.stance == TrainingMath.Stance.AGGRESSIVE)
					{
						best.merge(cost, CrabOptimizerCalls.score(kit, st, MAX, TrainingMath.Skill.STRENGTH, 1).xp, Math::max);
					}
				}
			});
			var frontier = new TreeMap<Long, Double>();
			double peak = -1;
			for (var e : best.entrySet())
			{
				if (e.getValue() > peak)
				{
					frontier.put(e.getKey(), e.getValue());
					peak = e.getValue();
				}
			}
			var plans = new MeleeQuery(owned, have, quotes, lv, TrainingMath.Skill.STRENGTH, false, 1, NONE, true).calculate(budget).frontier;
			var found = new TreeMap<Long, Double>();
			for (var p : plans)
			{
				found.put(p.cost, p.result.xp);
			}
			assertEquals("trial " + trial + " " + pins, frontier.keySet(), found.keySet());
			for (var p : plans)
			{
				assertEquals("trial " + trial, frontier.get(p.cost), p.result.xp, 1e-8);
				for (int id : pins.values())
				{
					assertTrue(p.result.gear.stream().anyMatch(g -> g.entry.id == id));
					withPin++;
				}
			}
		}
		assertTrue(withPin > 300);
	}

	private static void kits(
		List<CrabOptimizer.Gear> gear,
		List<Slot> slots,
		List<CrabOptimizer.Gear> kit,
		Map<Slot, Integer> pins,
		Consumer<List<CrabOptimizer.Gear>> use
	)
	{
		if (kit.isEmpty())
		{
			for (var g : gear)
			{
				if (
					g.entry.slot == Slot.WEAPON &&
					pins.getOrDefault(Slot.WEAPON, g.entry.id) == g.entry.id &&
					!(g.entry.twoHanded && pins.containsKey(Slot.SHIELD))
				)
				{
					var rest = new ArrayList<>(slots);
					rest.remove(Slot.WEAPON);
					if (g.entry.twoHanded)
					{
						rest.remove(Slot.SHIELD);
					}
					kits(gear, rest, new ArrayList<>(List.of(g)), pins, use);
				}
			}
			return;
		}
		if (slots.isEmpty())
		{
			use.accept(kit);
			return;
		}
		var slot = slots.get(0);
		var rest = slots.subList(1, slots.size());
		if (!pins.containsKey(slot))
		{
			kits(gear, rest, kit, pins, use);
		}
		for (var g : gear)
		{
			if (g.entry.slot == slot && pins.getOrDefault(slot, g.entry.id) == g.entry.id)
			{
				kit.add(g);
				kits(gear, rest, kit, pins, use);
				kit.remove(kit.size() - 1);
			}
		}
	}

	@Test
	public void styleSearchWithPinsMatchesEveryKit()
	{
		var random = new Random(17);
		int checked = 0;
		int[][] pools = {
			{ 861, 9185, 12926, 21000, 2503, 2497, 10499, 22109, 6585, 19547, 3749, 11664, 7462, 2491, 21012, 28951, 892, 9244, 11230 },
			{ 4675, 1387, 11905, 20714, 2415, 2412, 21791, 4091, 4093, 3387, 6585, 12002, 6908, 2579, 13235, 11770, 26241 },
		};
		for (int trial = 0; trial < 60; trial++)
		{
			boolean range = trial % 2 == 0;
			var pool = new ArrayList<OtherStyleOptimizer.Item>();
			var prices = new HashMap<Integer, Long>();
			var owned = new HashSet<Integer>();
			for (int id : pools[range ? 0 : 1])
			{
				var i = OtherStyleOptimizer.ITEMS.get(id);
				if (i == null)
				{
					continue;
				}
				pool.add(i);
				if (random.nextInt(3) == 0 || i.slot == GearSlot.WEAPON)
				{
					owned.add(id);
				}
				prices.put(id, 1L + random.nextInt(6));
			}
			for (int id : OtherStyleOptimizer.SUPPLIES)
			{
				if (!OtherStyleOptimizer.ITEMS.containsKey(id) || OtherStyleOptimizer.ITEMS.get(id).slot == GearSlot.AMMO)
				{
					prices.putIfAbsent(id, 5L);
				}
			}
			var options = new ArrayList<>(pool);
			options.removeIf(i -> i.slot == GearSlot.AMMO || !i.eligible(XpBenchmark.MAX, range));
			var pin = options.get(random.nextInt(options.size()));
			owned.add(pin.id);
			var lv = pinned(XpBenchmark.MAX, pin.slot, pin.id);
			long budget = 1 + random.nextInt(15);
			var prayer = OtherStyleOptimizer.prayers(range, 99, 99, true, true, false, false, true);
			if (range)
			{
				for (var w : options)
				{
					if (w.slot == GearSlot.WEAPON)
					{
						for (var a : StyleIndex.RANGED.projectiles(w))
						{
							if (
								!pool.contains(a) &&
								StyleAcquisition.acquisition(a, owned, prices, lv) == 0 &&
								!OtherStyleOptimizer.OWNED_QUEST_PROJECTILES.contains(a.id)
							)
							{
								pool.add(a);
							}
						}
					}
				}
			}
			if (range)
			{
				for (var w : StyleIndex.RANGED.slot(GearSlot.WEAPON))
				{
					if (w.thrown() && !pool.contains(w) && w.eligible(XpBenchmark.MAX, true) && prices.getOrDefault(w.id, 0L) > 0)
					{
						pool.add(w);
					}
				}
			}
			var plan = new StyleQuery(range, lv, owned, prices, true, true, prayer, .9, 0, null, true).calculate(budget);
			double[] best = { 0 };
			styleKits(
				pool,
				new ArrayList<>(List.of(GearSlot.values())),
				new EnumMap<>(GearSlot.class),
				pin,
				kit ->
				{
					long cost = StyleAcquisition.kitCost(kit, owned, prices, lv);
					if (cost > budget)
					{
						return;
					}
					var spells = new ArrayList<Spell>();
					spells.add(null);
					if (!range)
					{
						spells.addAll(List.of(Spell.FIRE_SURGE, Spell.FIRE_WAVE, Spell.ICE_BARRAGE));
					}
					for (var spell : spells)
					{
						var p = StyleScoring.score(kit, range, lv, true, prayer, .9, spell, cost, prices, true);
						if (p != null)
						{
							best[0] = Math.max(best[0], p.xp);
						}
					}
				},
				range
			);
			var found = plan.best(budget);
			if (best[0] == 0)
			{
				assertNull("trial " + trial, found);
				continue;
			}
			assertEquals("trial " + trial + " " + pin.plainName, pin.id, found.kit.get(pin.slot).id);
			assertTrue("trial " + trial + " " + pin.plainName + " " + found.xp + " < " + best[0], found.xp >= best[0] - 1e-6);
			if (range)
			{
				assertEquals(
					"trial " +
						trial +
						" " +
						found.kit
							.values()
							.stream()
							.map(i -> i.id + " " + i.plainName)
							.collect(java.util.stream.Collectors.toList()) +
						" " +
						found.cost +
						"/" +
						budget,
					best[0],
					found.xp,
					1e-6
				);
			}
			checked++;
		}
		assertTrue("checked " + checked, checked > 40);
	}

	private static void styleKits(
		List<OtherStyleOptimizer.Item> pool,
		List<GearSlot> slots,
		Map<GearSlot, OtherStyleOptimizer.Item> kit,
		OtherStyleOptimizer.Item pin,
		Consumer<Map<GearSlot, OtherStyleOptimizer.Item>> use,
		boolean range
	)
	{
		if (slots.isEmpty())
		{
			if (kit.containsKey(GearSlot.WEAPON))
			{
				use.accept(kit);
			}
			return;
		}
		var slot = slots.get(0);
		var rest = slots.subList(1, slots.size());
		if (slot != pin.slot && slot != GearSlot.WEAPON)
		{
			styleKits(pool, rest, kit, pin, use, range);
		}
		for (var i : pool)
		{
			if (i.slot == slot && (slot != pin.slot || i == pin) && i.matches(range))
			{
				kit.put(slot, i);
				styleKits(pool, rest, kit, pin, use, range);
				kit.remove(slot);
			}
		}
	}

	@Test
	public void wholeKitComparisonKeepsPins()
	{
		var fixture = new MeleeFixture(5, .04, .1, Set.of(4587, 6570));
		// Worse than wearing nothing, so only a forced slot keeps it.
		var cape = new CrabOptimizer.Gear(GearCatalog.ITEMS.get(21295), -30, -30, -30, -20);
		var owned = new ArrayList<>(fixture.owned);
		owned.add(cape);
		var ids = new HashSet<>(fixture.ids);
		ids.add(21295);
		var lv = pinned(MeleeFixture.levels(90, 85, Map.of()), Slot.CAPE, 21295);
		var found = WholeKitWinners.melee(
			owned,
			ids,
			fixture.quotes,
			lv,
			TrainingMath.Skill.STRENGTH,
			false,
			.9,
			NONE,
			2_000_000,
			true,
			MeleeFixture.prices(300),
			0,
			false,
			false
		);
		assertTrue(found.complete);
		int kits = 0;
		for (var order : TrainingEconomics.Order.values())
		{
			var kit = found.best(order);
			if (kit.isPresent())
			{
				kits++;
				assertTrue(
					kit
						.get()
						.plan.result.gear.stream()
						.anyMatch(g -> g.entry.id == 21295)
				);
			}
		}
		assertTrue(kits > 1);
		for (boolean range : new boolean[] { true, false })
		{
			// Heavy armour and a melee shield only hurt these styles.
			var have = Set.of(861, 1381, 882, 1127, 1079, 10499, 1187, 9185, 9144);
			var prices = new HashMap<Integer, Long>();
			for (int id : OtherStyleOptimizer.SUPPLIES)
			{
				prices.put(id, 50L);
			}
			var worst = OtherStyleOptimizer.ITEMS.values()
				.stream()
				.filter(
					i ->
						i.slot == GearSlot.HEAD &&
						i.eligible(XpBenchmark.MAX, range) &&
						OtherStyleOptimizer.supportsWeapon(i, OtherStyleOptimizer.ITEMS.get(861), range)
				)
				.min(
					Comparator.comparingInt(i ->
						range
							? i.gear.getOffensive().getRanged() + i.gear.getBonuses().getRangedStrength()
							: i.gear.getOffensive().getMagic() + i.gear.getBonuses().getMagicDamage()
					)
				)
				.orElseThrow();
			int pin = worst.id;
			var slot = worst.slot;
			var with = new HashSet<>(have);
			with.add(pin);
			var best = WholeKitWinners.style(
				range,
				pinned(XpBenchmark.MAX, slot, pin),
				with,
				prices,
				0,
				false,
				com.bestdps.calc.PrayerBonuses.NONE,
				.9,
				0,
				range ? null : Spell.FIRE_STRIKE,
				false,
				99,
				12,
				true,
				false,
				0
			);
			int found2 = 0;
			for (var order : TrainingEconomics.Order.values())
			{
				var kit = best.best(order);
				if (kit.isPresent())
				{
					found2++;
					assertEquals(pin, kit.get().plan.kit.get(slot).id);
				}
			}
			assertTrue("range " + range + " " + worst.gear.getName() + " " + best.complete + " " + best.limitReason, found2 > 0);
		}
	}

	@Test
	public void shieldAndTwoHandedPinsReplaceEachOther()
	{
		int axe = GearCatalog.ITEMS.values()
			.stream()
			.filter(e -> e.slot == Slot.WEAPON && e.twoHanded)
			.findFirst()
			.orElseThrow()
			.id;
		var pins = new Pins();
		pins.pin(Slot.WEAPON, axe);
		pins.pin(Slot.SHIELD, 22322);
		assertEquals(Set.of(22322), pins.with(Set.of(), "melee"));
		pins.pin(Slot.WEAPON, 4587);
		assertEquals(Set.of(22322, 4587), pins.with(Set.of(), "melee"));
		pins.pin(Slot.WEAPON, axe);
		assertEquals(Set.of(axe), pins.with(Set.of(), "melee"));
		pins.style("magic");
		assertEquals(Set.of(), pins.with(Set.of(), "magic"));
		assertEquals("one key per pin, however often it is applied", pins.apply(MAX, "melee").key(), pins.apply(pins.apply(MAX, "melee"), "melee").key());
		assertEquals(MAX.key(), pins.apply(pins.apply(MAX, "melee"), "ranged").key());
	}

	@Test(timeout = 30000)
	public void pinsOutliveAWorldHop() throws Exception
	{
		var ref = new TrainingPanel[1];
		var snap = EquipmentSnapshot.empty().containers(Set.of(4587), Set.of(4587)).bank(Set.of(4587));
		SwingUtilities.invokeAndWait(() ->
		{
			var p = (ref[0] = new TrainingPanel());
			((Pins) TrainingPanelTest.find(p, "Pinned gear")).pin(Slot.CAPE, 21295);
			p.updateEquipment(List.of(SCIM), MAX, "Ready", snap, List.of());
			p.resetSession();
			assertFalse(XpBenchmark.field(p, "Gear slot CAPE", JButton.class).isEnabled());
			p.updateEquipment(List.of(SCIM), MAX, "Ready", snap, List.of());
		});
		var cape = XpBenchmark.field(ref[0], "Gear slot CAPE", JButton.class);
		until(() -> cape.isEnabled() && cape.getToolTipText().contains("Infernal cape"));
		SwingUtilities.invokeAndWait(() ->
		{
			assertTrue(XpBenchmark.field(ref[0], "Unpin CAPE", JButton.class).getText().contains("Not owned · Complete the Inferno"));
			// Another account that has the cape.
			var ids = Set.of(4587, 21295);
			ref[0].updateEquipment(
				List.of(SCIM, SlotAlternatives.reward(21295)),
				MAX,
				"Ready",
				EquipmentSnapshot.empty().containers(Set.of(4587), ids).bank(ids),
				List.of()
			);
			assertFalse(XpBenchmark.field(ref[0], "Unpin CAPE", JButton.class).getText().contains("Not owned"));
			ref[0].dispose();
		});
	}

	/** A whip has no Strength-only style. It is still answered, with a note. */
	@Test(timeout = 30000)
	public void splitXpStylesAreUsedOnlyWhenNeededAndExplained() throws Exception
	{
		var whip = new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4151), 0, 82, 0, 82);
		var ref = new TrainingPanel[1];
		SwingUtilities.invokeAndWait(() ->
		{
			var p = (ref[0] = new TrainingPanel());
			assertEquals(TrainingMath.Skill.STRENGTH, XpBenchmark.field(p, "Skill", JComboBox.class).getSelectedItem());
			p.updateEquipment(List.of(whip), MAX, "Ready", EquipmentSnapshot.empty().containers(Set.of(4151), Set.of(4151)).bank(Set.of(4151)), List.of());
		});
		var status = XpBenchmark.field(ref[0], "Gear status", JLabel.class);
		var weapon = XpBenchmark.field(ref[0], "Gear slot WEAPON", JButton.class);
		until(() -> status.getText().contains("splits its XP") && weapon.getToolTipText().contains("whip"));
		SwingUtilities.invokeAndWait(() ->
			ref[0].updateEquipment(
				List.of(whip, SCIM),
				MAX,
				"Ready",
				EquipmentSnapshot.empty().containers(Set.of(4151), Set.of(4151, 4587)).bank(Set.of(4151, 4587)),
				List.of()
			)
		);
		until(() -> !status.getText().contains("splits its XP") && weapon.getToolTipText().contains("scimitar"));
		SwingUtilities.invokeAndWait(ref[0]::dispose);
	}

	@Test
	public void eachStyleStartsFreeButASavedBudgetIsKept() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			var p = new TrainingPanel();
			var skill = XpBenchmark.field(p, "Skill", JComboBox.class);
			var budget = XpBenchmark.field(p, "Purchase budget GP", JSpinner.class);
			var target = XpBenchmark.field(p, "Target level", JSpinner.class);
			assertTrue("not hidden in Settings", SwingUtilities.getAncestorOfClass(Dashboard.class, target) != null);
			target.setValue(70);
			for (var next : new TrainingMath.Skill[] {
				TrainingMath.Skill.RANGED,
				TrainingMath.Skill.MAGIC,
				TrainingMath.Skill.DEFENCE,
				TrainingMath.Skill.ATTACK,
			})
			{
				budget.setValue(50_000_000L);
				skill.setSelectedItem(next);
				assertEquals(next.toString(), 0L, budget.getValue());
				assertEquals(70, target.getValue());
			}
			skill.setSelectedItem(TrainingMath.Skill.DEFENCE);
			budget.setValue(50_000_000L);
			skill.setSelectedItem(TrainingMath.Skill.DEFENCE);
			assertEquals("choosing the same style changes nothing", 50_000_000L, budget.getValue());
			XpBenchmark.field(p, "Defence method", JComboBox.class).setSelectedIndex(1);
			assertEquals(0L, budget.getValue());
			budget.setValue(50_000_000L);
			var fresh = new TrainingPanel();
			fresh.restorePreferences(SavedState.Preferences.decode(p.preferences().encode()));
			assertEquals(50_000_000L, XpBenchmark.field(fresh, "Purchase budget GP", JSpinner.class).getValue());
			assertEquals(70, XpBenchmark.field(fresh, "Target level", JSpinner.class).getValue());
			p.dispose();
			fresh.dispose();
		});
	}

	@Test
	public void savedPinsReturnAndDamagedOnesAreIgnored() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			var saved = new String[] { null };
			var pins = new Pins();
			pins.save = text -> saved[0] = text;
			pins.pin(Slot.CAPE, 21295);
			pins.style("ranged");
			pins.pin(GearSlot.CAPE, 28951);
			assertEquals("melee,CAPE,21295;ranged,CAPE,28951", saved[0]);
			var again = new Pins();
			again.restore(saved[0]);
			assertEquals(Set.of(21295), again.with(Set.of(), "melee"));
			assertEquals(Set.of(28951), again.with(Set.of(), "ranged"));
			for (String bad : new String[] { null, "", "melee", "melee,CAPE,x", "melee,HEAD,21295", "melee,CAPE,999999", "other,CAPE,21295", ";;,," })
			{
				again.restore(bad);
				assertEquals(Set.of(), again.with(Set.of(), "melee"));
			}
			again.restore("junk;melee,CAPE,21295");
			assertEquals(Set.of(21295), again.with(Set.of(), "melee"));
			((JButton) again.getComponent(0)).doClick();
			assertTrue(again.isEmpty());
		});
	}

	@Test(timeout = 30000)
	public void impossiblePinsAreExplained() throws Exception
	{
		var ref = new TrainingPanel[1];
		SwingUtilities.invokeAndWait(() ->
		{
			var p = (ref[0] = new TrainingPanel());
			// Only a two-handed weapon is owned, so a pinned shield cannot be worn.
			var two = GearCatalog.ITEMS.values()
				.stream()
				.filter(e -> e.slot == Slot.WEAPON && e.twoHanded && MAX.permits(e))
				.findFirst()
				.orElseThrow();
			var gear = new CrabOptimizer.Gear(two, 50, 50, 50, 50);
			var shield = new CrabOptimizer.Gear(GearCatalog.ITEMS.get(22322), 20, 20, 20, 5);
			var ids = Set.of(two.id, 22322);
			p.updateEquipment(List.of(gear, shield), MAX, "Ready", EquipmentSnapshot.empty().containers(Set.of(two.id), ids).bank(ids), List.of());
		});
		var status = XpBenchmark.field(ref[0], "Gear status", JLabel.class);
		until(() -> XpBenchmark.field(ref[0], "Gear summary", JLabel.class).getText().matches("[0-9,]+"));
		SwingUtilities.invokeAndWait(() -> ((Pins) TrainingPanelTest.find(ref[0], "Pinned gear")).pin(Slot.SHIELD, 22322));
		until(() -> status.getText().contains("No kit fits"));
		SwingUtilities.invokeAndWait(() -> XpBenchmark.field(ref[0], "Unpin SHIELD", JButton.class).doClick());
		until(() -> XpBenchmark.field(ref[0], "Gear summary", JLabel.class).getText().matches("[0-9,]+") && !status.getText().contains("No kit fits"));
		SwingUtilities.invokeAndWait(ref[0]::dispose);
	}

	private static void until(BooleanSupplier done) throws Exception
	{
		boolean[] ok = { false };
		for (int i = 0; i < 1500 && !ok[0]; i++)
		{
			SwingUtilities.invokeAndWait(() -> ok[0] = done.getAsBoolean());
			if (!ok[0])
			{
				Thread.sleep(10);
			}
		}
		assertTrue(ok[0]);
	}

	/** The whole path a user takes, for melee and Ranged. */
	@Test(timeout = 60000)
	public void aPinnedCapeStaysOnWhileTheBudgetMoves() throws Exception
	{
		var fx = new MeleeFixture(5, .04, .1, Set.of(4587, 6570));
		var lv = MeleeFixture.levels(90, 85, Map.of());
		var ids = new HashSet<>(fx.ids);
		ids.removeIf(id -> OtherStyleOptimizer.ITEMS.containsKey(id) && OtherStyleOptimizer.ITEMS.get(id).slot == GearSlot.CAPE);
		ids.addAll(Set.of(861, 882, 10499));
		var snap = EquipmentSnapshot.empty().containers(Set.of(4587), ids).bank(ids);
		var prices = Map.of(882, 10L, 892, 100L, 861, 1500L, 2503, 6_000_000L, 2497, 9_000_000L, 6585, 3_000_000L);
		var ref = new TrainingPanel[1];
		SwingUtilities.invokeAndWait(() ->
		{
			var p = (ref[0] = new TrainingPanel()
			{
				@Override
				public boolean isShowing()
				{
					return true;
				}
			});
			var quotes = new ArrayList<>(fx.quotes);
			quotes.removeIf(q -> GearCatalog.equivalentId(q.gear.entry.id) == 21295 || q.gear.entry.slot == Slot.CAPE);
			p.updateEquipment(fx.owned, lv, "Ready", snap, quotes);
			p.updateOtherStyles(lv, snap, prices, 70, true, false, false, false);
			XpBenchmark.field(p, "Gear view AFFORDABLE", JToggleButton.class).doClick();
		});
		var p = ref[0];
		for (boolean melee : new boolean[] { true, false })
		{
			String slot = (melee ? "Gear slot" : "Style gear") + " CAPE",
				item = melee ? "Infernal cape" : "Dizana",
				use = melee ? "Use 21295" : "Use 28951";
			SwingUtilities.invokeAndWait(() ->
				XpBenchmark.field(p, "Skill", JComboBox.class).setSelectedItem(melee ? TrainingMath.Skill.STRENGTH : TrainingMath.Skill.RANGED)
			);
			until(() -> XpBenchmark.field(p, "Gear summary", JLabel.class).getText().matches("[0-9,]+") && !p.preloading());
			var slider = XpBenchmark.field(p, "Budget slider", JSlider.class);
			var cape = XpBenchmark.field(p, slot, JButton.class);
			SwingUtilities.invokeAndWait(() ->
			{
				assertFalse(String.valueOf(cape.getToolTipText()), String.valueOf(cape.getToolTipText()).contains(item));
				if (cape.isEnabled())
				{
					cape.doClick();
				}
			});
			until(() -> TrainingPanelTest.find(p, use) != null);
			SwingUtilities.invokeAndWait(() ->
			{
				XpBenchmark.field(p, use, JButton.class).doClick();
				assertTrue("shown at once: " + cape.getToolTipText(), cape.getToolTipText().contains(item));
				assertTrue(XpBenchmark.field(p, "Unpin CAPE", JButton.class).getText().contains("Not owned"));
			});
			until(() -> !p.preloading() && XpBenchmark.field(p, "Gear summary", JLabel.class).getText().matches("[0-9,]+"));
			for (int stop = 0; stop <= BudgetScale.last(); stop++)
			{
				int at = stop;
				SwingUtilities.invokeAndWait(() ->
				{
					slider.setValue(at);
					assertTrue("stop " + at + ": " + cape.getToolTipText(), cape.getToolTipText().contains(item));
					assertEquals(Boolean.TRUE, cape.getClientProperty("pinned"));
					assertNotEquals(Boolean.TRUE, cape.getClientProperty("upgradeHint"));
				});
			}
			SwingUtilities.invokeAndWait(() -> XpBenchmark.field(p, "Gear view WORN", JToggleButton.class).doClick());
			until(() -> !String.valueOf(cape.getToolTipText()).contains(item));
			SwingUtilities.invokeAndWait(() ->
			{
				XpBenchmark.field(p, "Gear view AFFORDABLE", JToggleButton.class).doClick();
				XpBenchmark.field(p, "Unpin CAPE", JButton.class).doClick();
				assertNull(TrainingPanelTest.find(p, "Unpin CAPE"));
			});
			until(() -> cape.getToolTipText() == null || !cape.getToolTipText().contains(item));
		}
		SwingUtilities.invokeAndWait(p::dispose);
	}
}
