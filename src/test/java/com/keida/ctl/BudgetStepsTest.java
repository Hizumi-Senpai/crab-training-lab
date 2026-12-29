package com.keida.ctl;

import static org.junit.Assert.*;

import com.keida.ctl.CrabOptimizer.Boost;
import com.keida.ctl.TrainingMath.Skill;
import java.util.*;
import org.junit.Test;

/** One unlimited melee search must answer every budget exactly like a search for that budget. */
public class BudgetStepsTest
{

	private static List<String> text(double[] xp, long[] cost, List<CrabOptimizer.Result> results, List<List<UpgradePlanner.Quote>> buys)
	{
		var out = new ArrayList<String>();
		for (int i = 0; i < xp.length; i++)
		{
			var b = new StringBuilder(xp[i] + " " + cost[i] + " " + results.get(i).style.name);
			// Two kits can be equal in XP, price and stats, so only the weapon is compared by name.
			var gear = results.get(i).gear;
			var damage = results.get(i).style.damage;
			b.append(' ')
				.append(gear.get(0).entry.id)
				.append(' ')
				.append(gear.size())
				.append(' ')
				.append(
					gear
						.stream()
						.mapToInt(g -> g.attack(damage))
						.sum()
				)
				.append(' ')
				.append(
					gear
						.stream()
						.mapToInt(g -> g.str)
						.sum()
				);
			b.append(" bought ")
				.append(buys.get(i).size())
				.append(" for ")
				.append(
					buys
						.get(i)
						.stream()
						.mapToLong(q -> q.price)
						.sum()
				);
			out.add(b.toString());
		}
		return out;
	}

	private static List<String> now(List<BudgetOptimizer.Plan> plans)
	{
		var results = new ArrayList<CrabOptimizer.Result>();
		var buys = new ArrayList<List<UpgradePlanner.Quote>>();
		for (var p : plans)
		{
			results.add(p.result);
			buys.add(p.purchases);
		}
		return text(
			plans
				.stream()
				.mapToDouble(p -> p.result.xp)
				.toArray(),
			plans
				.stream()
				.mapToLong(p -> p.cost)
				.toArray(),
			results,
			buys
		);
	}

	private static List<String> before(List<BudgetReference.Plan> plans)
	{
		var results = new ArrayList<CrabOptimizer.Result>();
		var buys = new ArrayList<List<UpgradePlanner.Quote>>();
		for (var p : plans)
		{
			results.add(p.result);
			buys.add(p.purchases);
		}
		return text(
			plans
				.stream()
				.mapToDouble(p -> p.result.xp)
				.toArray(),
			plans
				.stream()
				.mapToLong(p -> p.cost)
				.toArray(),
			results,
			buys
		);
	}

	@Test
	public void everyBudgetMatchesASeparateSearch()
	{
		var g = new Random(20261225);
		for (int n = 0; n < 10; n++)
		{
			// Sets whose pieces only pay off together, with one other set each time.
			var must =
				n % 2 == 0
					? Set.of(4587, 24419, 24420, 24421, 29028, 29022, 29025)
					: Set.of(4587, 11665, 8839, 8840, 8842, 4716, 4718, 4720, 4722, 6523, 11128, 21298, 21301, 21304, 21015);
			var f = new MeleeFixture(g.nextLong(), .03, new double[] { .05, .15, .3 }[n % 3], must);
			var quotes = new ArrayList<UpgradePlanner.Quote>();
			for (var q : f.quotes)
			{
				quotes.add(new UpgradePlanner.Quote(q.gear, g.nextInt(12) == 0 ? 0 : q.price * 40, g.nextInt(12) == 0));
			}
			var lv = MeleeFixture.levels(60 + g.nextInt(40), 60 + g.nextInt(40), n % 4 == 1 ? Map.of("dharok_hp", 20) : Map.of());
			var skill = new Skill[] { Skill.STRENGTH, Skill.ATTACK, Skill.DEFENCE }[n % 3];
			var boost = Boost.values()[g.nextInt(Boost.values().length)];
			boolean shared = g.nextBoolean();
			var query = new MeleeQuery(f.owned, f.ids, quotes, lv, skill, shared, .9, boost, true);
			var all = query.calculate(Long.MAX_VALUE);
			for (long budget : new long[] { 1, 1 + g.nextInt(3_000_000), 50_000_000, 400_000_000, Long.MAX_VALUE })
			{
				var want = BudgetReference.detailed(f.owned, f.ids, quotes, lv, skill, shared, .9, boost, budget, true);
				var got = all.at(budget);
				assertEquals("best " + n + " " + budget, before(want.frontier), now(got.frontier));
				assertEquals("weapons " + n + " " + budget, before(want.weapons), now(got.weapons));
			}
			var want = BudgetReference.detailed(f.owned, Set.of(), List.of(), lv, skill, shared, 1, boost, 0, false);
			assertEquals("owned " + n, before(want.weapons), now(CrabOptimizer.ownedQuery(f.owned, lv, skill, shared, boost).calculate(0).weapons));
			assertThrows(IllegalArgumentException.class, () -> all.at(0));
		}
	}

	@Test
	public void queryNoticesEveryInput()
	{
		var scim = UpgradePlannerTest.SCIM;
		var axe = new UpgradePlanner.Quote(UpgradePlannerTest.AXE, 5);
		var lv = UpgradePlannerTest.MAX;
		var base = new MeleeQuery(List.of(scim), Set.of(4587), List.of(axe), lv, Skill.STRENGTH, false, .9, Boost.NONE, true);
		assertEquals(base, new MeleeQuery(List.of(scim), Set.of(4587), List.of(axe), lv, Skill.STRENGTH, false, .9, Boost.NONE, true));
		for (var other : List.of(
			new MeleeQuery(List.of(), Set.of(4587), List.of(axe), lv, Skill.STRENGTH, false, .9, Boost.NONE, true),
			new MeleeQuery(List.of(scim), Set.of(), List.of(axe), lv, Skill.STRENGTH, false, .9, Boost.NONE, true),
			new MeleeQuery(
				List.of(scim),
				Set.of(4587),
				List.of(new UpgradePlanner.Quote(UpgradePlannerTest.AXE, 6)),
				lv,
				Skill.STRENGTH,
				false,
				.9,
				Boost.NONE,
				true
			),
			new MeleeQuery(
				List.of(scim),
				Set.of(4587),
				List.of(axe),
				new GearCatalog.Levels(98, 99, 99, 99, 99, 99, lv.extra),
				Skill.STRENGTH,
				false,
				.9,
				Boost.NONE,
				true
			),
			new MeleeQuery(List.of(scim), Set.of(4587), List.of(axe), lv, Skill.ATTACK, false, .9, Boost.NONE, true),
			new MeleeQuery(List.of(scim), Set.of(4587), List.of(axe), lv, Skill.STRENGTH, true, .9, Boost.NONE, true),
			new MeleeQuery(List.of(scim), Set.of(4587), List.of(axe), lv, Skill.STRENGTH, false, 1, Boost.NONE, true),
			new MeleeQuery(List.of(scim), Set.of(4587), List.of(axe), lv, Skill.STRENGTH, false, .9, Boost.SUPER, true),
			new MeleeQuery(List.of(scim), Set.of(4587), List.of(axe), lv, Skill.STRENGTH, false, .9, Boost.NONE, false)
		))
		{
			assertNotEquals(base, other);
		}
	}
}
