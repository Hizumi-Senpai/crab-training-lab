package com.keida.ctl;

/** Live count snapshot; no rank inferred from bank ownership. */
final class CollectionRank
{

	private CollectionRank() {}

	private static final int[] FIXED = { 100, 300, 500, 700, 900, 1000, 1100, 1200 };
	private static final String[] NAMES = { "Bronze", "Iron", "Steel", "Black", "Mithril", "Adamant", "Rune", "Dragon", "Gilded" };

	static int rank(int count, int total)
	{
		if (count < 0 || total <= 0 || count > total)
		{
			return 0;
		}
		int rank = 0;
		for (int threshold : FIXED)
		{
			if (count >= threshold)
			{
				rank++;
			}
		}
		// floor(90% of total / 25) * 25; do not rely on a dated static threshold.
		if (rank == 8 && count >= (((long) total * 9) / 250) * 25)
		{
			return 9;
		}
		return rank;
	}

	static boolean permits(GearCatalog.Levels lv, GearCatalog.Entry e)
	{
		return lv.get("collection_rank") >= e.extra.getOrDefault("collection_rank", 0);
	}

	static String requirement(int rank)
	{
		return rank >= 1 && rank <= 9
			? "Current " + NAMES[rank - 1] + " collection rank" + (rank == 9 ? " (90% of total rounded down to 25)" : " (" + FIXED[rank - 1] + " logged)")
			: "Current collection rank";
	}
}
