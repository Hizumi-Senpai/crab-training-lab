package com.keida.ctl;

import com.bestdps.data.GearSlot;
import java.awt.*;
import java.util.*;
import java.util.function.Consumer;
import javax.swing.*;
import net.runelite.client.game.ItemManager;

/** The gear picture of every style. Buttons only look at other items, they never equip anything. */
final class EquipmentGrid extends JPanel
{

	static final Color OWNED = new Color(0x70b978),
		PURCHASE = new Color(0xd5a64b),
		UNKNOWN = new Color(0x969696),
		LOCKED = new Color(0xc97575),
		QUIET = new Color(0x454545);
	private static final int GLOW_FRAMES = 40;
	private final Map<GearSlot, UpgradeGlowButton> buttons = new EnumMap<>(GearSlot.class);
	private final Map<GearSlot, String> tips = new EnumMap<>(GearSlot.class),
		hints = new EnumMap<>(GearSlot.class);
	private final Set<GearSlot> inspected = EnumSet.noneOf(GearSlot.class);
	/** Loaded in a blowpipe, so it has no slot of its own. */
	final UpgradeGlowButton darts = new UpgradeGlowButton("Darts");
	private final ItemManager images;
	private String shown = "";
	private int frame;
	private final javax.swing.Timer pulse = new javax.swing.Timer(200, e ->
	{
		frame++;
		paintHints();
	});

	EquipmentGrid(String name, ItemManager images, Consumer<GearSlot> select)
	{
		super(new GridLayout(5, 3, 3, 3));
		this.images = images;
		GearSlot[] layout = {
			null,
			GearSlot.HEAD,
			null,
			GearSlot.CAPE,
			GearSlot.NECK,
			GearSlot.AMMO,
			GearSlot.WEAPON,
			GearSlot.BODY,
			GearSlot.SHIELD,
			null,
			GearSlot.LEGS,
			null,
			GearSlot.HANDS,
			GearSlot.FEET,
			GearSlot.RING,
		};
		for (int i = 0; i < layout.length; i++)
		{
			var slot = layout[i];
			if (slot == null)
			{
				add(i == 9 ? darts : new JPanel());
				continue;
			}
			var b = new UpgradeGlowButton(label(slot));
			b.setName(name + slot);
			b.setEnabled(false);
			b.outline(QUIET);
			b.addActionListener(e ->
			{
				seen(slot);
				select.accept(slot);
			});
			buttons.put(slot, b);
			add(b);
		}
		darts.setName(name + "DARTS");
		darts.setVisible(false);
		darts.outline(QUIET);
		setMaximumSize(new Dimension(180, 202));
		setAlignmentX(Component.LEFT_ALIGNMENT);
	}

	private static String label(GearSlot slot)
	{
		switch (slot)
		{
			case WEAPON:
				return "Wep";
			case SHIELD:
				return "Off";
			case HANDS:
				return "Glove";
			default:
				return slot.name().charAt(0) + slot.name().substring(1).toLowerCase(Locale.ROOT);
		}
	}

	static GearSlot slot(GearCatalog.Slot slot)
	{
		return GearSlot.valueOf(slot.name());
	}

	/** Fill one slot. id is 0 when it is empty. */
	void show(GearSlot slot, int id, Color outline, boolean pinned, boolean enabled, String tip)
	{
		var b = buttons.get(slot);
		b.setVisible(true);
		b.setIcon(null);
		b.setDisabledIcon(null);
		b.setText(label(slot));
		b.item(id);
		b.outline(outline);
		b.pinned(pinned);
		b.setEnabled(enabled);
		if (id > 0)
		{
			Ui.icon(b, images, id);
		}
		tip(slot, tip, outline);
	}

	/** What to say about a slot, keeping its item. */
	void tip(GearSlot slot, String tip, Color outline)
	{
		var b = buttons.get(slot);
		b.outline(outline);
		tips.put(slot, tip == null ? "" : tip);
		b.getAccessibleContext().setAccessibleDescription(tip);
		paintHints();
	}

	void hide(GearSlot slot)
	{
		buttons.get(slot).setVisible(false);
	}

	/** id is 0 when the weapon holds no darts. */
	void darts(int id, String tip)
	{
		darts.setVisible(id > 0);
		darts.setIcon(null);
		darts.setText("Darts");
		darts.setToolTipText(tip);
		if (id > 0)
		{
			Ui.icon(darts, images, id);
		}
	}

	/** Glow where something better is available, and why. A slot the player already looked at stays quiet for this kit. */
	void hints(String kit, Map<GearSlot, String> better)
	{
		if (!kit.equals(shown))
		{
			shown = kit;
			inspected.clear();
			frame = 0;
		}
		hints.clear();
		hints.putAll(better);
		hints.keySet().removeAll(inspected);
		paintHints();
		if (!hints.isEmpty() && frame < GLOW_FRAMES)
		{
			pulse.start();
		}
	}

	boolean hinting()
	{
		return !hints.isEmpty();
	}

	void seen(GearSlot slot)
	{
		inspected.add(slot);
		hints.remove(slot);
		paintHints();
	}

	void stopHints()
	{
		hints.clear();
		inspected.clear();
		shown = "";
		frame = 0;
		paintHints();
	}

	private void paintHints()
	{
		if (!isShowing() || hints.isEmpty() || frame >= GLOW_FRAMES)
		{
			pulse.stop();
		}
		buttons.forEach((slot, b) ->
		{
			b.glow(hints.containsKey(slot), frame);
			String tip = tips.getOrDefault(slot, ""),
				hint = hints.get(slot);
			if (hint != null)
			{
				tip = tip.isEmpty() ? hint : tip.endsWith("</html>") ? tip.replace("</html>", "<br>" + hint + "</html>") : tip + " · " + hint;
			}
			if (!tip.equals(b.getToolTipText()))
			{
				b.setToolTipText(tip.isEmpty() ? null : tip);
			}
		});
		darts.glow(hints.containsKey(GearSlot.WEAPON), frame);
	}
}
