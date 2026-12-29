package com.keida.ctl;

import static com.keida.ctl.TrainingUpkeep.*;

/** Shorter forms of TrainingUpkeep calls, used only by tests. */
final class TrainingUpkeepCalls
{

	private TrainingUpkeepCalls() {}

	static double consumable(long price, double ticks, double uptime)
	{
		return uptime == 0 ? 0 : price > 0 ? attacks(ticks, uptime) * price : Double.NaN;
	}

	static double meleeFuel(Prices p, GearCatalog.Entry e, double ticks, double uptime)
	{
		var cost = new TrainingResources.Cost(p.weaponPrices());
		TrainingResources.fuel(cost, e, attacks(ticks, uptime));
		return cost.total;
	}

	static double scythe(Prices p, double ticks, double uptime)
	{
		var cost = new TrainingResources.Cost(p.weaponPrices());
		TrainingResources.scythe(cost, attacks(ticks, uptime));
		return cost.total;
	}

	// 11 November 2026: one shard now supplies 30 charges, not ten.
	static double obligator(Prices p, double ticks, double uptime)
	{
		var cost = new TrainingResources.Cost(p.weaponPrices());
		TrainingResources.obligator(cost, attacks(ticks, uptime));
		return cost.total;
	}

	static long obligatorStarter(long shard, long nature, long death)
	{
		if (shard <= 0 || nature <= 0 || death <= 0)
		{
			return 0;
		}
		return shard + 60 * nature + 60 * death;
	}

	static double tentacle(Prices p, double ticks, double uptime)
	{
		var cost = new TrainingResources.Cost(p.weaponPrices());
		TrainingResources.tentacle(cost, attacks(ticks, uptime));
		return cost.total;
	}
}
