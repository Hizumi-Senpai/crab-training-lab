package com.keida.ctl;

import java.util.*;
import java.util.List;
import java.util.function.*;
import java.util.stream.Collectors;
import javax.swing.*;
import net.runelite.client.game.ItemManager;

/** What else could go in the clicked slot. The same for every style. */
final class ItemList extends JPanel
{

	private static final int PAGE = 8,
		LOCKED_ROWS = 4;

	/** An item to try. use picks it, look only shows it. */
	static final class Row
	{

		final int id;
		final String name, details, tip;
		final double gain;
		final boolean cheaper;
		final Runnable use, look;

		Row(int id, String name, double gain, boolean cheaper, String details, String tip, Runnable use, Runnable look)
		{
			this.id = id;
			this.name = name;
			this.gain = gain;
			this.cheaper = cheaper;
			this.details = details;
			this.tip = tip;
			this.use = use;
			this.look = look;
		}
	}

	/** An item the player can't use yet, and why. Some are only listed when searched for. */
	static final class Locked
	{

		final String name, why;
		final boolean searchedOnly;

		Locked(String name, String why, boolean searchedOnly)
		{
			this.name = name;
			this.why = why;
			this.searchedOnly = searchedOnly;
		}
	}

	private final JLabel heading = new JLabel(),
		about = new JLabel();
	private final JTextField search = new JTextField();
	private final JPanel cards = new JPanel();
	private final ItemManager images;
	private final BooleanSupplier previewOnly;
	private List<Row> rows = List.of();
	private List<Locked> locked = List.of();
	private String[] notes = {};
	private Function<String, List<Locked>> explain = query -> List.of();
	private int limit = PAGE;

	/** controls go between the heading and the search field. */
	ItemList(String name, ItemManager images, BooleanSupplier previewOnly, JComponent... controls)
	{
		this.images = images;
		this.previewOnly = previewOnly;
		Ui.column(this);
		Ui.column(cards);
		setVisible(false);
		setName(name + " list");
		cards.setName(name + " alternatives");
		about.setName(name + " explanation");
		search.setName("Search " + name + " alternatives");
		search.setToolTipText("Search everything that fits this slot");
		Ui.height(search, 26);
		Ui.onEdit(search, this::fill);
		add(about);
		add(heading);
		for (var control : controls)
		{
			add(control);
		}
		add(search);
		add(cards);
		Ui.alignLeft(this);
	}

	/** Start on a slot. about is HTML without its outer tags. */
	void open(String title, String text)
	{
		if (!title.equals(heading.getText()) || !isVisible())
		{
			limit = PAGE;
			search.setText("");
		}
		heading.setText(title);
		about.setText("<html>" + text + "</html>");
		setVisible(true);
	}

	void close()
	{
		setVisible(false);
		rows = List.of();
		locked = List.of();
		notes = new String[0];
		heading.setText("");
		search.setText("");
		cards.removeAll();
	}

	void message(String text)
	{
		rows = List.of();
		locked = List.of();
		search.setVisible(false);
		cards.removeAll();
		cards.add(new JLabel("<html>" + text + "</html>"));
		refresh();
	}

	/** explain says why items matching a search are missing. */
	void show(List<Row> rows, List<Locked> locked, Function<String, List<Locked>> explain, String... notes)
	{
		this.rows = rows;
		this.locked = locked;
		this.explain = explain;
		this.notes = notes;
		search.setVisible(true);
		fill();
	}

	private static boolean matches(String name, String query)
	{
		return name.toLowerCase(Locale.ROOT).contains(query);
	}

	private void fill()
	{
		if (!search.isVisible())
		{
			return;
		}
		cards.removeAll();
		String query = search.getText().strip().toLowerCase(Locale.ROOT);
		var found = rows
			.stream()
			.filter(r -> matches(r.name, query))
			.collect(Collectors.toList());
		if (found.isEmpty())
		{
			cards.add(new JLabel(Text.of("no-eligible-alternatives")));
		}
		else if (found.stream().noneMatch(r -> r.gain > 1e-7 || r.cheaper))
		{
			cards.add(new JLabel(Text.of("no-listed-alternative")));
		}
		for (var row : found.subList(0, Math.min(limit, found.size())))
		{
			var card = Ui.card(images, row.id, row.name, row.gain, row.details, previewOnly.getAsBoolean(), row.use);
			card.setName("Preview swap " + row.id);
			card.setToolTipText(row.tip);
			card.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
			card.addMouseListener(
				new java.awt.event.MouseAdapter()
				{
					@Override
					public void mouseClicked(java.awt.event.MouseEvent e)
					{
						if (SwingUtilities.isLeftMouseButton(e))
						{
							row.look.run();
						}
					}
				}
			);
			cards.add(card);
			cards.add(Box.createVerticalStrut(2));
		}
		if (found.size() > limit)
		{
			var more = new JButton("Show more (" + limit + "/" + found.size() + ")");
			more.setName("More slot alternatives");
			more.addActionListener(e ->
			{
				limit += PAGE;
				fill();
			});
			cards.add(more);
		}
		var names = new HashSet<String>();
		for (var row : found)
		{
			names.add(row.name);
		}
		var later = locked
			.stream()
			.filter(l -> (!query.isEmpty() || !l.searchedOnly) && matches(l.name, query) && names.add(l.name))
			.limit(LOCKED_ROWS)
			.collect(Collectors.toList());
		if (found.isEmpty() && !query.isEmpty())
		{
			explain
				.apply(query)
				.stream()
				.filter(l -> names.add(l.name))
				.limit(PAGE)
				.forEach(later::add);
		}
		if (!later.isEmpty())
		{
			cards.add(new JLabel("Not available yet"));
		}
		for (var item : later)
		{
			cards.add(Ui.label("<html>" + item.name + "<br>" + item.why + "</html>", EquipmentGrid.LOCKED));
		}
		for (var note : notes)
		{
			cards.add(new JLabel("<html>" + note + "</html>"));
		}
		refresh();
	}

	private void refresh()
	{
		Ui.alignLeft(cards);
		cards.revalidate();
		cards.repaint();
	}
}
