/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.reference.calc;

import com.bestdps.reference.data.GearItem;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A price estimate for manual review. This model cannot place GE offers. */
public final class TradePlan
{
	private final List<Entry> purchases;
	private final List<Entry> sales;
	private final long buyCost;
	private final long netProceeds;
	private final boolean affordable;

	TradePlan(List<Entry> purchases, List<Entry> sales, long buyCost, long netProceeds, boolean affordable)
	{
		this.purchases = Collections.unmodifiableList(new ArrayList<>(purchases));
		this.sales = Collections.unmodifiableList(new ArrayList<>(sales));
		this.buyCost = buyCost;
		this.netProceeds = netProceeds;
		this.affordable = affordable;
	}

	public List<Entry> getPurchases()
	{
		return purchases;
	}

	public List<Entry> getSales()
	{
		return sales;
	}

	public long getBuyCost()
	{
		return buyCost;
	}

	public long getNetProceeds()
	{
		return netProceeds;
	}

	public long getCashNeeded()
	{
		return Math.max(0L, buyCost - netProceeds);
	}

	public boolean isAffordable()
	{
		return affordable;
	}

	public static final class Entry
	{
		private final GearItem item;
		private final int quantity;
		private final long unitPrice;

		Entry(GearItem item, int quantity, long unitPrice)
		{
			this.item = item;
			this.quantity = quantity;
			this.unitPrice = unitPrice;
		}

		public GearItem getItem()
		{
			return item;
		}

		public int getQuantity()
		{
			return quantity;
		}

		/** Net of the tax reserve for sales; estimated offer price for purchases. */
		public long getUnitPrice()
		{
			return unitPrice;
		}

		public long getTotal()
		{
			return unitPrice * quantity;
		}
	}
}
