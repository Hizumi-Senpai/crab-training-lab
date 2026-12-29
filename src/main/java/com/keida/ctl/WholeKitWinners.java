package com.keida.ctl;

import com.bestdps.calc.PrayerBonuses;
import com.keida.ctl.WinnerSearch.Goal;
import java.util.*;

/** The sidebar's kit comparison: up to four winners, or why there are none. */
final class WholeKitWinners<W>
{

	/** The melee panel has no extended option, so it gets more headroom. */
	static final long MELEE_LIMIT = 3_000_000;

	static final class StyleKit
	{

		final StyleScoring.Plan plan;
		final double prayerMinutes, upkeep;

		StyleKit(StyleScoring.Plan plan, double prayerMinutes, double upkeep)
		{
			this.plan = plan;
			this.prayerMinutes = prayerMinutes;
			this.upkeep = upkeep;
		}
	}

	static final class MeleeKit
	{

		final BudgetOptimizer.Plan plan;
		final double upkeep, prayerMinutes;

		MeleeKit(BudgetOptimizer.Plan plan, double upkeep, double prayerMinutes)
		{
			this.plan = plan;
			this.upkeep = upkeep;
			this.prayerMinutes = prayerMinutes;
		}
	}

	final boolean complete, empty;
	final String limitReason;
	private final Map<Goal, W> winners;

	private WholeKitWinners(WinnerSearch.Result<W> r)
	{
		complete = r.complete;
		limitReason = r.limitReason;
		winners = r.winners;
		empty = winners.isEmpty();
	}

	Optional<W> best(TrainingEconomics.Order order)
	{
		return Optional.ofNullable(winners.get(Goal.values()[order.ordinal()]));
	}

	Optional<W> longestPrayer()
	{
		return Optional.ofNullable(winners.get(Goal.PRAYER));
	}

	static WholeKitWinners<StyleKit> style(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int selectedAmmo,
		Spell selectedSpell,
		boolean allowLevels,
		int prayerPoints,
		int drain,
		boolean extended,
		boolean inventoryRestore,
		int selectedWeapon
	)
	{
		return of(
			new StyleWinnerSearch.Query(
				range,
				lv,
				owned,
				prices,
				budget,
				potion,
				prayers,
				uptime,
				selectedAmmo,
				selectedSpell,
				allowLevels,
				prayerPoints,
				drain,
				true,
				inventoryRestore,
				selectedWeapon
			)
				.search(extended ? WinnerSearch.EXTENDED_LIMIT : WinnerSearch.DEFAULT_LIMIT, WinnerSearch.DEFAULT_LIVE_KITS)
				.run()
		);
	}

	static WholeKitWinners<MeleeKit> melee(
		List<CrabOptimizer.Gear> owned,
		Set<Integer> ids,
		List<UpgradePlanner.Quote> quotes,
		GearCatalog.Levels lv,
		TrainingMath.Skill skill,
		boolean shared,
		double uptime,
		CrabOptimizer.Boost boost,
		long budget,
		boolean future,
		TrainingUpkeep.Prices prices,
		double fixedUpkeep,
		boolean autoPrayer,
		boolean inventoryRestore
	)
	{
		return of(
			new MeleeWinnerSearch(
				owned,
				ids,
				quotes,
				lv,
				skill,
				shared,
				uptime,
				boost,
				budget,
				future,
				prices,
				fixedUpkeep,
				MELEE_LIMIT,
				WinnerSearch.DEFAULT_LIVE_KITS,
				autoPrayer,
				inventoryRestore
			).run()
		);
	}

	static <W> WholeKitWinners<W> of(WinnerSearch.Result<W> r)
	{
		return new WholeKitWinners<>(r);
	}
}
