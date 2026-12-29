package com.keida.ctl;

import java.awt.*;
import java.util.List;
import java.util.Locale;
import java.util.function.IntToLongFunction;
import javax.swing.*;
import net.runelite.client.ui.ColorScheme;

/** "What to bring" for as long as the player wants to train, with the same layout for every style. */
final class Supplies extends JPanel
{

	private static final double[] HOURS = { .5, 1, 2, 4 };
	private static final int INVENTORY = 28;
	private final JToggleButton[] times = new JToggleButton[HOURS.length];
	private final JLabel title = Ui.label("What to bring", Dashboard.GOLD);
	private final JPanel rows = new JPanel();
	/** The cost of each part. Shown under Costs. */
	final JLabel breakdown = new JLabel();
	private Upkeep upkeep;
	private IntToLongFunction carried = id -> -1;
	private int time = 1;
	Runnable changed = () -> {};

	Supplies()
	{
		Ui.column(this);
		setName("What to bring");
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
		breakdown.setName("Upkeep estimate");
		breakdown.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
		breakdown.setToolTipText(Text.of("partial-running-costs"));
		var pick = new JPanel(new GridLayout(1, HOURS.length, 2, 0));
		pick.setOpaque(false);
		var group = new ButtonGroup();
		for (int i = 0; i < HOURS.length; i++)
		{
			int choice = i;
			var b = (times[i] = new JToggleButton(HOURS[i] < 1 ? "30m" : (int) HOURS[i] + "h", i == time));
			b.setName("Bring for " + b.getText());
			b.setMargin(new Insets(1, 1, 1, 1));
			group.add(b);
			pick.add(b);
			b.addActionListener(e ->
			{
				time = choice;
				fill();
				changed.run();
			});
		}
		Ui.height(pick, 22);
		Ui.column(rows);
		rows.setOpaque(false);
		add(title);
		add(Box.createVerticalStrut(4));
		add(pick);
		add(Box.createVerticalStrut(4));
		add(rows);
		Ui.alignLeft(this);
		show(null, Double.NaN, 0, null);
	}

	/** 0 is one hour, so that settings saved before this list existed start there. */
	int choice()
	{
		return (time + HOURS.length - 1) % HOURS.length;
	}

	void choose(int choice)
	{
		time = (choice + 1) % HOURS.length;
		times[time].setSelected(true);
		fill();
	}

	/** carried is how many the player has on them, or -1 if unknown. */
	void show(Upkeep next, double toGoal, int level, IntToLongFunction onPlayer)
	{
		upkeep = next;
		if (onPlayer != null)
		{
			carried = onPlayer;
		}
		setVisible(next != null);
		breakdown.setVisible(next != null);
		breakdown.setText(next == null ? "" : next.breakdown(toGoal, level));
		fill();
	}

	private void fill()
	{
		rows.removeAll();
		var needs = upkeep == null ? List.<Upkeep.Need>of() : upkeep.needs(HOURS[time]);
		double potions = 0;
		for (var need : needs)
		{
			if (need.potion())
			{
				potions += need.count;
			}
			boolean ready = need.id > 0 && carried.applyAsLong(need.id) >= need.count;
			var row = new JPanel(new BorderLayout(4, 0));
			row.setOpaque(false);
			row.add(new JLabel(need.name), BorderLayout.CENTER);
			var count = Ui.label(Double.isFinite(need.count) ? String.format(Locale.US, "%,.0f", need.count) : "?", ready ? EquipmentGrid.OWNED : Color.WHITE);
			count.setName("Bring " + (need.id > 0 ? need.id : need.name));
			row.add(count, BorderLayout.EAST);
			row.setToolTipText(ready ? "You have enough on you" : need.id == 0 ? "Charge it before you go" : null);
			Ui.height(row, row.getPreferredSize().height);
			rows.add(row);
		}
		if (needs.isEmpty())
		{
			rows.add(Ui.label("Nothing runs out with this kit.", EquipmentGrid.UNKNOWN));
		}
		if (potions > INVENTORY)
		{
			rows.add(Ui.label("<html>More potions than one inventory holds.</html>", EquipmentGrid.LOCKED));
		}
		title.setToolTipText(
			upkeep == null
				? null
				: "<html><body width=260>" + Text.of("what-to-bring") + "<br>" + String.join("<br>", upkeep.ledger.caveats()) + "</body></html>"
		);
		Ui.alignLeft(rows);
		revalidate();
		repaint();
	}
}
