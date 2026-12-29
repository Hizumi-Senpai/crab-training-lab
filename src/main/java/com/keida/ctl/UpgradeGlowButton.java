package com.keida.ctl;

import java.awt.*;
import java.awt.geom.Path2D;
import javax.swing.*;
import net.runelite.client.ui.ColorScheme;

/** A gear slot. Rays behind the item invite a click; a short flash shows that it changed. */
final class UpgradeGlowButton extends JButton
{

	private static final int RAYS = 12;
	private int item, flash;
	private final Timer fade = new Timer(60, e ->
	{
		if (--flash <= 0 || !isShowing())
		{
			flash = 0;
			((Timer) e.getSource()).stop();
		}
		repaint();
	});

	UpgradeGlowButton(String text)
	{
		super(text);
		setFont(getFont().deriveFont(10f));
		setMargin(new Insets(1, 1, 1, 1));
		setPreferredSize(new Dimension(46, 38));
		setFocusable(false);
		setContentAreaFilled(false);
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
	}

	/** Owned gear stays quiet, so gear to buy or unlock stands out. */
	void outline(Color status)
	{
		boolean notable = status == EquipmentGrid.PURCHASE || status == EquipmentGrid.LOCKED;
		setBorder(BorderFactory.createLineBorder(notable ? status : EquipmentGrid.QUIET));
	}

	void item(int id)
	{
		if (id != item && item != 0 && id != 0 && isShowing())
		{
			flash = 8;
			fade.restart();
		}
		item = id;
		putClientProperty("item", id);
	}

	/** Marks a slot whose item the user chose. */
	void pinned(boolean on)
	{
		putClientProperty("pinned", on);
		repaint();
	}

	void glow(boolean enabled, int frame)
	{
		putClientProperty("upgradeHint", enabled);
		putClientProperty("glowFrame", frame);
		repaint();
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		Graphics2D p = (Graphics2D) g.create();
		int w = getWidth(),
			h = getHeight();
		p.setColor(isEnabled() && getModel().isRollover() ? ColorScheme.DARK_GRAY_HOVER_COLOR : getBackground());
		p.fillRect(0, 0, w, h);
		if (Boolean.TRUE.equals(getClientProperty("upgradeHint")))
		{
			int f = getClientProperty("glowFrame") instanceof Integer ? (Integer) getClientProperty("glowFrame") : 0;
			double strength = f >= 40 ? .8 : .65 + .35 * Math.sin((f * Math.PI) / 6);
			p.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			float reach = Math.max(w, h) * .62f;
			p.setPaint(new RadialGradientPaint(w / 2f, h / 2f, reach, new float[] { 0, 1 }, new Color[] { gold(strength * 190), gold(strength * 30) }));
			var rays = new Path2D.Double();
			for (int i = 0; i < RAYS; i++)
			{
				double a = (2 * Math.PI * i) / RAYS,
					half = Math.PI / RAYS / 2;
				rays.moveTo(w / 2.0, h / 2.0);
				rays.lineTo(w / 2.0 + w * Math.cos(a - half), h / 2.0 + w * Math.sin(a - half));
				rays.lineTo(w / 2.0 + w * Math.cos(a + half), h / 2.0 + w * Math.sin(a + half));
				rays.closePath();
			}
			p.fill(rays);
			p.setColor(gold(strength * 230));
			p.drawRect(1, 1, w - 3, h - 3);
		}
		if (Boolean.TRUE.equals(getClientProperty("pinned")))
		{
			p.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			p.setColor(gold(255));
			p.fillOval(w - 10, 3, 7, 7);
		}
		if (flash > 0)
		{
			p.setColor(new Color(255, 255, 255, flash * 14));
			p.fillRect(0, 0, w, h);
		}
		p.dispose();
		super.paintComponent(g);
	}

	private static Color gold(double alpha)
	{
		return new Color(226, 184, 94, (int) alpha);
	}
}
