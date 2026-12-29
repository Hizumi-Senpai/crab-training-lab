package com.keida.ctl;

import java.util.*;
import java.util.function.*;
import javax.swing.*;

/**
 * Items the player wants in every suggestion, per style. Each is a row under the budget; clicking it lets the plugin
 * choose again.
 */
final class Pins extends JPanel
{

	private static final String KEY = "ctl_pin_";
	private final Map<String, Map<String, Integer>> styles = new TreeMap<>();
	private Set<Integer> owned = Set.of();
	private String style = "melee";
	private List<String> rows = List.of();
	Runnable changed = () -> {};
	/** Receives the saved form after each change by the user. */
	Consumer<String> save = text -> {};
	/** What getting an item of a style takes, such as a price. */
	BiFunction<String, Integer, String> missing = (style, id) -> "";

	Pins()
	{
		Ui.column(this);
		setName("Pinned gear");
	}

	private Map<String, Integer> of(String style)
	{
		return styles.computeIfAbsent(style, k -> new TreeMap<>());
	}

	private static OtherStyleOptimizer.Item item(int id)
	{
		return OtherStyleOptimizer.ITEMS.get(id);
	}

	private static boolean twoHanded(Integer id)
	{
		return id != null && ((GearCatalog.ITEMS.containsKey(id) && GearCatalog.ITEMS.get(id).twoHanded) || (item(id) != null && item(id).gear.isTwoHanded()));
	}

	private static String name(int id)
	{
		return item(id) != null ? item(id).label() : GearCatalog.ITEMS.containsKey(id) ? GearCatalog.ITEMS.get(id).name : "Item " + id;
	}

	void pin(Object slot, int id)
	{
		var pins = of(style);
		if (slot.toString().equals("WEAPON") && twoHanded(id))
		{
			pins.remove("SHIELD");
		}
		if (slot.toString().equals("SHIELD") && twoHanded(pins.get("WEAPON")))
		{
			pins.remove("WEAPON");
		}
		pins.put(slot.toString(), id);
		edited();
	}

	private void edited()
	{
		refresh();
		save.accept(encode());
		changed.run();
	}

	boolean isEmpty()
	{
		return of(style).isEmpty();
	}

	void style(String style)
	{
		this.style = style;
		refresh();
	}

	/** Pins outlive a world hop, which briefly reports no items at all. */
	void owned(Set<Integer> ids)
	{
		if (!ids.isEmpty())
		{
			owned = Set.copyOf(ids);
		}
		refresh();
	}

	private void refresh()
	{
		var next = new ArrayList<String>();
		of(style).forEach((slot, id) ->
			next.add("<html>Pinned: <font color=#e2b85e>" + name(id) + "</font> ×" + (owns(id) ? "" : "<br>Not owned" + missing.apply(style, id)) + "</html>")
		);
		if (next.equals(rows))
		{
			return;
		}
		rows = next;
		removeAll();
		var slots = List.copyOf(of(style).keySet());
		for (int i = 0; i < slots.size(); i++)
		{
			String slot = slots.get(i);
			var row = new JButton(rows.get(i));
			row.setName("Unpin " + slot);
			row.setToolTipText(Text.of("pinned"));
			row.setHorizontalAlignment(JButton.LEFT);
			row.setMargin(new java.awt.Insets(2, 4, 2, 4));
			Ui.height(row, owns(of(style).get(slot)) ? 24 : 38);
			row.addActionListener(e ->
			{
				of(style).remove(slot);
				edited();
			});
			add(row);
		}
		Ui.alignLeft(this);
		revalidate();
		repaint();
	}

	private boolean owns(int pin)
	{
		return StyleAcquisition.owns(owned, pin) || owned.stream().anyMatch(id -> GearCatalog.equivalentId(id) == GearCatalog.equivalentId(pin));
	}

	private String encode()
	{
		var out = new ArrayList<String>();
		styles.forEach((style, pins) -> pins.forEach((slot, id) -> out.add(style + "," + slot + "," + id)));
		return String.join(";", out);
	}

	/** Replace all pins with a saved form. Anything unreadable or unknown is left out. */
	void restore(String text)
	{
		styles.clear();
		if (text != null && text.length() < 2000)
		{
			for (String part : text.split(";"))
			{
				if (part.matches("(melee|ranged|magic),[A-Z]+,\\d{1,6}"))
				{
					var p = part.split(",");
					int id = Integer.parseInt(p[2]);
					boolean known = p[0].equals("melee")
						? GearCatalog.ITEMS.containsKey(id) && GearCatalog.ITEMS.get(id).slot.name().equals(p[1])
						: (item(id) != null && item(id).slot.name().equals(p[1])) || (OtherStyleOptimizer.THROWN.containsKey(id) && p[1].equals("WEAPON"));
					if (known)
					{
						of(p[0]).put(p[1], id);
					}
				}
			}
		}
		refresh();
		changed.run();
	}

	/** The search reads pins from the levels, so remembered results never mix. */
	GearCatalog.Levels apply(GearCatalog.Levels lv, String style)
	{
		if (lv == null)
		{
			return null;
		}
		var extra = new HashMap<>(lv.extra);
		extra.keySet().removeIf(k -> k.startsWith(KEY));
		of(style).forEach((slot, id) -> extra.put(KEY + slot, id));
		return lv.with(extra);
	}

	/** Pinned items count as owned: they never use up the budget. */
	Set<Integer> with(Set<Integer> ids, String style)
	{
		var out = new HashSet<>(ids);
		out.addAll(of(style).values());
		return out;
	}

	static int at(GearCatalog.Levels lv, Object slot)
	{
		return lv == null ? 0 : lv.get(KEY + slot);
	}
}
