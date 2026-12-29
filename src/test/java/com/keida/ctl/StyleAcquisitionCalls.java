package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.tomePage;
import static com.keida.ctl.OtherStyleOptimizer.tomeRune;
import static com.keida.ctl.StyleAcquisition.*;

import com.bestdps.data.GearSlot;
import com.keida.ctl.OtherStyleOptimizer.Item;
import java.util.*;

/** Shorter forms of StyleAcquisition calls, used only by tests. */
final class StyleAcquisitionCalls
{

	private StyleAcquisitionCalls() {}

	// A recipe is an alternative to a GE purchase only with verified owned untradeable cloth.
	static long conflictionAcquisition(Map<Integer, Long> prices, GearCatalog.Levels lv, Set<Integer> owned)
	{
		long direct = prices.getOrDefault(31106, -1L);
		if (!owned.contains(31109) || !CraftingFacts.canCraftGloves(lv))
		{
			return direct;
		}
		long bracelet = owned.contains(19544) ? 0 : prices.getOrDefault(19544, -1L);
		long tears = prices.getOrDefault(31111, -1L);
		if (bracelet < 0 || tears <= 0 || (bracelet == 0 && !owned.contains(19544)))
		{
			return direct;
		}
		try
		{
			long recipe = Math.addExact(bracelet, Math.multiplyExact(CraftingFacts.GLOVE_TEARS, tears));
			return direct > 0 ? Math.min(direct, recipe) : recipe;
		}
		catch (ArithmeticException e)
		{
			return direct;
		}
	}

	static long tomeAcquisition(int id, Map<Integer, Long> prices, Set<Integer> owned)
	{
		int page = tomePage(id);
		if (page == 0)
		{
			return -1;
		}
		long book = owned.contains(purchaseId(id)) ? 0 : prices.getOrDefault(purchaseId(id), -1L);
		long cost = prices.getOrDefault(page, -1L);
		return book >= 0 && cost > 0 && book <= Long.MAX_VALUE - cost ? book + cost : -1;
	}

	static Map<Integer, Long> scenarioPrices(Map<Integer, Long> prices, Set<Integer> owned, Spell spell)
	{
		return StyleAcquisition.scenarioPrices(prices, owned, spell, new GearCatalog.Levels(0, 0, 0, 0, 0, 0));
	}
}
