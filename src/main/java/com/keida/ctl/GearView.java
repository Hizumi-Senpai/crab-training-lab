package com.keida.ctl;

import java.util.Locale;
import javax.swing.*;

/** The gear part of the sidebar: what is shown, the picture, how it compares, and what else fits a slot. */
final class GearView extends JPanel
{

	final EquipmentGrid grid;
	final ItemList items;
	private final JButton back = new JButton("Back to best setup");
	private final JLabel status = new JLabel(),
		note = new JLabel(),
		gain = new JLabel();

	GearView(String name, EquipmentGrid grid, ItemList items, Runnable leavePreview)
	{
		this.grid = grid;
		this.items = items;
		Ui.column(this);
		status.setName(name + " status");
		status.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
		status("");
		back.setName(name + " back");
		back.addActionListener(e -> leavePreview.run());
		previewing(false);
		note.setName(name + " note");
		RateLayout.setupHeading(note, "");
		gain.setName(name + " comparison");
		gain.setVisible(false);
		for (var part : new JComponent[] { status, back, RateLayout.centeredGrid(grid), note, gain, items })
		{
			add(part);
		}
		Ui.alignLeft(this);
	}

	void status(String html)
	{
		RateLayout.setupHeading(status, html);
	}

	/** Offers the way back while something else than the suggestion is shown. */
	void previewing(boolean on)
	{
		back.setVisible(on);
	}

	void attention(int buy, int locked)
	{
		RateLayout.setupHeading(note, Ui.attention(buy, locked, grid.hinting()));
	}

	void clear()
	{
		note.setText("");
		noComparison();
	}

	void noComparison()
	{
		gain.setText("");
		gain.setToolTipText(null);
		gain.setVisible(false);
	}

	/** Compare with the best usable gear. xpLeft is -1 if unknown. remarks and purchases are lines of HTML. */
	void compare(double best, double shown, long cost, long xpLeft, String remarks, String purchases)
	{
		double saved = xpLeft < 0 ? Double.NaN : TrainingMath.hoursSaved(xpLeft, best, shown),
			each = TrainingMath.gpPerHourSaved(cost, saved);
		gain.setText(Ui.tiles(shown - best, saved, cost) + remarks + "</html>");
		gain.setToolTipText(
			"<html><b>Compared with your best usable gear</b><br>" +
				number(best) +
				" → " +
				number(shown) +
				" XP/hr" +
				(xpLeft < 0 ? "" : String.format(Locale.US, "<br>%.1f → %.1f hrs", xpLeft / best, xpLeft / shown)) +
				(Double.isFinite(each) ? "<br>Cost per hour saved: " + number(each) + " GP" : "") +
				"<br>Cost: " +
				number(cost) +
				" GP, resale not counted" +
				purchases +
				Text.of("cost-per-hour") +
				"</html>"
		);
		gain.setVisible(true);
	}

	private static String number(double n)
	{
		return String.format(Locale.US, "%,.0f", n);
	}
}
