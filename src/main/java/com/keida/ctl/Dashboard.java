package com.keida.ctl;

import java.awt.*;
import java.util.Hashtable;
import java.util.Locale;
import javax.swing.*;
import net.runelite.client.ui.ColorScheme;

/** Shared by every training style: estimated and real rate, gear view and budget. */
final class Dashboard extends JPanel
{

	enum View
	{
		WORN,
		OWNED,
		AFFORDABLE,
	}

	static final Color GOLD = new Color(0xe2b85e);
	/** A step smaller than this is not worth pointing out. */
	private static final double NOTABLE = 1.01;
	private final JLabel rate = named("Gear summary", GOLD, 32),
		hours = named("Gear time to target", Color.WHITE, 16);
	final JSpinner level = new JSpinner(new SpinnerNumberModel(99, 1, 99, 1));
	private final JLabel stats = named("Kit stats", Color.WHITE, 0),
		actual = named("Actual XP rate", EquipmentGrid.UNKNOWN, 0),
		actualTime = named("Actual time to target", EquipmentGrid.UNKNOWN, 0);
	private final JLabel cost = named("GP per hour", Color.WHITE, 0),
		perXp = named("GP per XP", EquipmentGrid.UNKNOWN, 0);
	/** Placed below the gear by the sidebar. */
	final Supplies supplies = new Supplies();
	private final JToggleButton[] views = new JToggleButton[3];
	private final JPanel budgetBox = new JPanel();
	private final JSlider slider = new JSlider(0, BudgetScale.last());
	private final JSpinner exact = Ui.whole(0L, 0L, 100_000_000_000L, 1_000_000L);
	private final JLabel unlimited = named("Budget selection", Color.WHITE, 0);
	private final JButton next = new JButton();
	private final Hashtable<Integer, Mark> dots = new Hashtable<>();
	private double[][] steps = {};
	private long nextCost;
	private boolean sync;
	final Pins pins = new Pins();
	View view = View.OWNED;
	long budget;
	Runnable viewChanged = () -> {},
		budgetChanged = () -> {};

	Dashboard()
	{
		Ui.column(this);
		var card = new JPanel();
		Ui.column(card);
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(
			BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(2, 0, 0, 0, ColorScheme.BRAND_ORANGE),
				BorderFactory.createEmptyBorder(6, 8, 6, 8)
			)
		);
		rate.setToolTipText(Text.of("estimated-xp-hr"));
		hours.setToolTipText(Text.of("integrates-xp-needed"));
		card.add(pair(rate, hours));
		var goal = new JPanel(new BorderLayout(4, 0));
		goal.setOpaque(false);
		goal.add(new JLabel("hours to"), BorderLayout.WEST);
		goal.add(level, BorderLayout.EAST);
		level.setName("Target level");
		level.setToolTipText("The level you are training to");
		level.setPreferredSize(new Dimension(48, 20));
		card.add(pair(new JLabel("Est. XP/hr"), goal));
		card.add(Box.createVerticalStrut(5));
		card.add(pair(stats, null));
		card.add(pair(actual, actualTime));
		card.add(pair(cost, perXp));
		add(card);
		add(Box.createVerticalStrut(6));
		var row = new JPanel(new GridLayout(1, 3, 2, 0));
		var group = new ButtonGroup();
		for (var v : View.values())
		{
			var b = (views[v.ordinal()] = new JToggleButton(v == View.WORN ? "Worn" : v == View.OWNED ? "Owned" : "Budget", v == view));
			b.setName("Gear view " + v);
			b.setMargin(new Insets(2, 1, 2, 1));
			group.add(b);
			row.add(b);
			b.addActionListener(e ->
			{
				show(v);
				viewChanged.run();
			});
		}
		Ui.height(row, 26);
		add(row);
		Ui.column(budgetBox);
		slider.setName("Budget slider");
		exact.setName("Purchase budget GP");
		next.setName("Next upgrade");
		for (int i = 0; i <= BudgetScale.last(); i++)
		{
			dots.put(i, new Mark());
		}
		slider.setLabelTable(dots);
		slider.setPaintLabels(true);
		slider.setSnapToTicks(true);
		slider.setMajorTickSpacing(1);
		slider.setToolTipText(Text.of("budget-marks"));
		Ui.height(slider, 36);
		next.setHorizontalAlignment(SwingConstants.LEFT);
		next.setMargin(new Insets(2, 4, 2, 4));
		Ui.height(next, 24);
		next.setToolTipText(Text.of("next-upgrade"));
		next.addActionListener(e -> choose(nextCost));
		budgetBox.add(Box.createVerticalStrut(6));
		Ui.height(exact, 26);
		budgetBox.add(exact);
		budgetBox.add(unlimited);
		budgetBox.add(slider);
		budgetBox.add(next);
		add(budgetBox);
		add(pins);
		Ui.alignLeft(this);
		slider.addChangeListener(e -> choose(BudgetScale.at(slider.getValue())));
		exact.addChangeListener(e -> choose(((Number) exact.getValue()).longValue()));
		budget(20_000_000);
		show(view);
		estimate(null, "");
		target(-1, 99, Double.NaN);
	}

	/** Under each slider stop: a small dot, or a gold bar where the gear improves. */
	private static final class Mark extends JLabel
	{

		private boolean upgrade;

		Mark()
		{
			setPreferredSize(new Dimension(5, 10));
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			g.setColor(upgrade ? GOLD : Color.GRAY);
			g.fillRect(1, upgrade ? 0 : 3, upgrade ? 3 : 2, upgrade ? 10 : 2);
		}
	}

	private static JLabel named(String name, Color color, int size)
	{
		var l = Ui.label(" ", color);
		l.setName(name);
		if (size > 0)
		{
			l.setFont(l.getFont().deriveFont(Font.BOLD, size));
		}
		return l;
	}

	private static JPanel pair(JLabel left, JComponent right)
	{
		var p = new JPanel(new BorderLayout());
		p.setOpaque(false);
		p.add(left, BorderLayout.WEST);
		if (right != null)
		{
			p.add(right, BorderLayout.EAST);
		}
		Ui.height(p, p.getPreferredSize().height);
		return p;
	}

	void show(View v)
	{
		view = v;
		views[v.ordinal()].setSelected(true);
		budgetBox.setVisible(v == View.AFFORDABLE);
		pins.setVisible(v != View.WORN);
		revalidate();
	}

	private void choose(long gp)
	{
		if (!sync && gp != budget)
		{
			budget(gp);
			budgetChanged.run();
		}
	}

	void budget(long gp)
	{
		sync = true;
		budget = gp;
		slider.setValue(BudgetScale.position(gp));
		boolean finite = gp != BudgetScale.UNLIMITED;
		if (finite)
		{
			exact.setValue(gp);
		}
		exact.setEnabled(finite);
		exact.setVisible(finite);
		unlimited.setVisible(!finite);
		unlimited.setText(BudgetScale.label(gp));
		sync = false;
		markUpgrades();
	}

	/** Mark where the gear really improves. Null while the full range is not known yet. */
	void upgrades(ResultCache.Entry range)
	{
		steps = range != null && range.envelope() == BudgetScale.UNLIMITED ? range.steps() : new double[0][];
		markUpgrades();
	}

	private void markUpgrades()
	{
		dots.values().forEach(dot -> dot.upgrade = false);
		double marked = steps.length == 0 ? 0 : steps[0][1],
			now = 0;
		int found = -1;
		for (int i = 0; i < steps.length; i++)
		{
			double cost = steps[i][0],
				xp = steps[i][1];
			if (xp >= marked * NOTABLE)
			{
				marked = xp;
				dots.get(BudgetScale.position((long) cost)).upgrade = true;
			}
			if (cost <= budget)
			{
				now = xp;
			}
			else if (found < 0 && xp >= now * NOTABLE)
			{
				found = i;
			}
		}
		next.setVisible(found >= 0);
		slider.repaint();
		if (found >= 0)
		{
			nextCost = (long) steps[found][0];
			next.setText(
				"<html>Next upgrade at " +
					BudgetScale.compact(nextCost) +
					" <font color=#8fd397>+" +
					String.format(Locale.US, "%,.0f", steps[found][1] - now) +
					"</font></html>"
			);
		}
	}

	void statsTip(String tip)
	{
		stats.setToolTipText(tip);
	}

	void estimate(Double xp, String details)
	{
		rate.setText(xp == null ? "—" : String.format(Locale.US, "%,.0f", xp));
		stats.setText(details);
	}

	static String stats(int maxHit, double accuracy, double dps)
	{
		return String.format(Locale.US, "<html><b>%d</b> max · <b>%.0f%%</b> hit · <b>%.1f</b> DPS</html>", maxHit, accuracy * 100, dps);
	}

	/** What training costs, and what to bring. ahead counts the levels gained on the way to the target, null if that's unknown. */
	void upkeep(Upkeep u, double xp, LevelProjection.Projection ahead, java.util.function.IntToLongFunction carried)
	{
		boolean known = ahead != null && ahead.complete;
		supplies.show(u, known ? ahead.consumption : Double.NaN, Ui.integer(level), carried);
		if (known)
		{
			hours.setText(RateLayout.hours(ahead.hours));
		}
		double total = u == null ? 0 : u.total();
		cost.setText(
			u == null ? " " : Double.isNaN(total) ? "GP/hr: price missing" : total < .5 ? "No running cost" : "Costs " + BudgetScale.compact(total) + " GP/hr"
		);
		perXp.setText(u == null || !(total >= .5) || !(xp > 0) ? " " : String.format(Locale.US, "%.2f GP/XP", total / xp));
		cost.setToolTipText(u == null ? null : supplies.breakdown.getText());
	}

	void target(int xp, int level, double perHour)
	{
		hours.setText(RateLayout.hours(xp, level, perHour));
	}

	void actual(double xp, double estimated, int liveXp, int target, String value, String tip)
	{
		actual.setText("Yours: " + value);
		actual.setForeground(RateLayout.actualColor(xp, estimated));
		actual.setToolTipText(tip);
		actualTime.setText(Double.isFinite(xp) ? RateLayout.hours(liveXp, target, xp) + " hrs" : " ");
	}
}
