package com.keida.ctl;

import com.keida.ctl.GearCatalog.Levels;
import java.util.List;

/** What making crystal gear and demon tear treads takes. Only the amounts, no prices. */
final class CraftingFacts
{
	private CraftingFacts() {}

	static final int BASE_TREADS = 31088,
		TEARS_PER_BOOT = 4000,
		GLOVE_TEARS = 10000;
	static final List<Integer> TREAD_STATES = List.of(31088, 31091, 31092, 31093, 31094, 31095, 31096, 31097);
	private static final int[] MASKS = { 1, 2, 4, 3, 5, 6, 7 },
		BOOTS = { 13239, 13237, 13235 };

	static int treadsMask(int id)
	{
		return id == BASE_TREADS ? 0 : id >= 31091 && id <= 31097 ? MASKS[id - 31091] : -1;
	}

	static int componentBoot(int bit)
	{
		return BOOTS[bit];
	}

	static int tears(int missing)
	{
		return TEARS_PER_BOOT * Integer.bitCount(missing);
	}

	static boolean canUpgradeTreads(Levels lv)
	{
		return lv.magic >= 80 && lv.get("runecraft") >= 60;
	}

	static boolean canCraftGloves(Levels lv)
	{
		return lv.get("crafting") >= 83 && lv.get("smithing") >= 70;
	}

	static boolean canSing(Levels lv, int tier)
	{
		return lv.get("smithing") >= tier && lv.get("crafting") >= tier;
	}

	enum Crystal
	{
		BOW(25865, 25859, 1, 82, 100, 50, 10000),
		HELM(23971, 23956, 1, 70, 50, 60, 2500),
		BODY(23975, 23956, 3, 74, 150, 60, 2500),
		LEGS(23979, 23956, 2, 72, 100, 60, 2500);

		final int id, seed, seeds, tier, baseShards, fee, initialCharges;

		Crystal(int id, int seed, int seeds, int tier, int baseShards, int fee, int initialCharges)
		{
			this.id = id;
			this.seed = seed;
			this.seeds = seeds;
			this.tier = tier;
			this.baseShards = baseShards;
			this.fee = fee;
			this.initialCharges = initialCharges;
		}

		int shards(Levels lv)
		{
			return baseShards + (canSing(lv, tier) ? 0 : fee);
		}

		static Crystal of(int id)
		{
			switch (id)
			{
				case 25865:
					return BOW;
				case 23971:
					return HELM;
				case 23975:
					return BODY;
				case 23979:
					return LEGS;
				default:
					return null;
			}
		}
	}
}
