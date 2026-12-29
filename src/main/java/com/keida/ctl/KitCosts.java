package com.keida.ctl;

import com.keida.ctl.TrainingEconomics.Order;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.BiConsumer;
import javax.swing.*;

/** The "Compare kits" button with its options, and up to four winners. W is a winner. */
final class KitCosts<W>
{

	private static final String TITLE = "Compare kits by cost";
	final JButton button = new JButton("+ " + TITLE);
	final JPanel results = new JPanel();
	private final JCheckBox[] options;
	private final SearchWorkerSlot<WholeKitWinners<W>> worker = new SearchWorkerSlot<>();

	/** Winners by what they say, so a kit that wins twice is listed once. */
	private final Map<String, JButton> cards = new LinkedHashMap<>();
	private final Map<String, String> wins = new HashMap<>();

	KitCosts(String style, String tip, Runnable compare, JCheckBox... options)
	{
		this.options = options;
		button.setName(style + " economic comparison");
		button.setToolTipText(tip);
		button.addActionListener(e ->
		{
			if (open())
			{
				clear();
			}
			else
			{
				compare.run();
			}
		});
		for (var option : options)
		{
			option.addActionListener(e ->
			{
				if (open())
				{
					compare.run();
				}
			});
		}
		results.setName(style + " economic results");
		Ui.column(results);
		show(false);
	}

	private boolean open()
	{
		return results.getComponentCount() > 0;
	}

	void show(boolean possible)
	{
		button.setVisible(possible);
		for (var option : options)
		{
			option.setVisible(possible);
		}
	}

	private void enable(boolean on)
	{
		button.setEnabled(on);
		for (var option : options)
		{
			option.setEnabled(on);
		}
	}

	void clear()
	{
		worker.cancel();
		results.removeAll();
		refresh();
		enable(true);
		button.setText("+ " + TITLE);
	}

	private void refresh()
	{
		results.revalidate();
		results.repaint();
	}

	void compare(Callable<WholeKitWinners<W>> search, String advice, boolean prayer, BiConsumer<String, W> add)
	{
		clear();
		enable(false);
		button.setText("– " + TITLE);
		results.add(new JLabel("Comparing kits…"));
		refresh();
		worker.start(
			search,
			() ->
			{
				enable(true);
				results.removeAll();
				refresh();
			},
			found ->
			{
				if (!found.complete)
				{
					results.add(new JLabel("<html>Comparison stopped: " + found.limitReason + advice + "</html>"));
				}
				else if (found.empty)
				{
					results.add(new JLabel("No kit to compare."));
				}
				else
				{
					cards.clear();
					wins.clear();
					var titles = new String[] { "Most XP", "Cheapest per hour", "Cheapest per XP", "Longest prayer" };
					for (int i = 0; i < (prayer ? 4 : 3); i++)
					{
						var winner = i < 3 ? found.best(Order.values()[i]) : found.longestPrayer();
						String title = titles[i];
						winner.ifPresentOrElse(w -> add.accept(title, w), () -> results.add(new JLabel(title + ": price missing")));
					}
				}
			},
			ex -> results.add(new JLabel("Comparison failed."))
		);
	}

	/** One winner. Clicking it shows the kit. minutes is how long full prayer lasts, NaN to leave it out. */
	void add(String title, String weapon, double xp, String attack, double upkeep, String unverified, long cost, double minutes, Runnable preview)
	{
		String text =
			String.format(Locale.US, "<br>%s · %s<br>%,.0f XP/hr<br>", weapon, attack, xp) +
			(Double.isFinite(upkeep) ? BudgetScale.compact(upkeep) + String.format(Locale.US, " GP/hr · %.2f GP/XP", upkeep / xp) : "Price missing") +
			(cost > 0 ? "<br>" + BudgetScale.compact(cost) + " GP to buy" : "") +
			(Double.isFinite(minutes) ? String.format(Locale.US, "<br>Prayer lasts %.1f min", minutes) : "") +
			(unverified.isEmpty() ? "" : "<br>Unverified: " + unverified) +
			"</html>";
		String won = wins.merge(text, title, (a, b) -> a + ", " + Character.toLowerCase(b.charAt(0)) + b.substring(1));
		var card = cards.computeIfAbsent(text, t ->
		{
			var kit = new JButton();
			kit.setHorizontalAlignment(SwingConstants.LEFT);
			kit.setToolTipText("Show this kit");
			kit.addActionListener(e -> preview.run());
			results.add(kit);
			return kit;
		});
		card.setText("<html><body width=170><b>" + won + "</b>" + text);
	}
}
