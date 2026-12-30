package com.menuhealthbars;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import net.runelite.client.ui.FontManager;

final class BarImage
{
    static final int NORMAL = -1;
    static final int FADED = -2;
    // Indexed sprites have binary transparency. Use opaque, muted colours.
    private static final Color FADED_GREEN = new Color(0x397337);
    private static final Color FADED_RED = new Color(0x803e32);
    private static final Color FADED_TEXT = new Color(0xc5bfb4);
    private static final Color BORDER = new Color(0x100e0b);
    private static final Color GREEN = new Color(0x15bb26);
    private static final Color RED = new Color(0xb22a20);
    private static final int GAP = 6;
    private static final int HEIGHT = 12;

    private BarImage() {}

    static String label(int ratio, int scale, Integer maxHp, boolean percent)
    {
        String hp = maxHp == null || maxHp <= 0 ? "" : Integer.toString(estimate(ratio, scale, maxHp));
        if (!percent)
        {
            return hp;
        }
        return (hp.isEmpty() ? "" : hp + "  ") + Math.round(100.0 * ratio / scale) + "%";
    }

    // The server quantizes HP. Take the midpoint of the integers in the observed bucket.
    static int estimate(int ratio, int scale, int max)
    {
        if (ratio == 0)
        {
            return 0;
        }
        if (scale == 1)
        {
            return (max + 2) / 2;
        }
        long buckets = scale - 1;
        long low = Math.max(1, ((ratio - 1L) * max + buckets - 1) / buckets);
        long high = Math.min(max, ((long) ratio * max - 1) / buckets);
        return (int) ((low + high + 1) / 2);
    }

    static BufferedImage blank(boolean both)
    {
        int width = both ? 76 : 54;
        return new BufferedImage(width + GAP, HEIGHT, BufferedImage.TYPE_INT_ARGB);
    }

    static BufferedImage draw(int ratio, int scale, boolean bar, String label, boolean both)
    {
        return draw(ratio, scale, bar, label, both, NORMAL);
    }

    static BufferedImage draw(int ratio, int scale, boolean bar, String label, boolean both, int pulse)
    {
        BufferedImage image = blank(both);
        int width = image.getWidth() - GAP;
        boolean faded = pulse == FADED;
        Color accent = pulse < 0 ? null : new Color(40 + pulse * 8, 175 + pulse * 8, 54 + pulse * 9);
        Graphics2D g = image.createGraphics();
        try
        {
            if (bar)
            {
                int h = label.isEmpty() ? 9 : HEIGHT;
                int top = (HEIGHT - h) / 2;
                int filled = (int) Math.round((width - 2.0) * ratio / scale);
                if (ratio > 0 && ratio < scale)
                {
                    filled = Math.max(1, Math.min(width - 3, filled));
                }
                g.setColor(accent == null ? BORDER : accent);
                g.fillRect(GAP, top, width, h);
                g.setColor(faded ? FADED_RED : RED);
                g.fillRect(GAP + 1, top + 1, width - 2, h - 2);
                Color fill = faded ? FADED_GREEN : GREEN;
                g.setColor(accent == null ? fill : new Color(20 + pulse * 4, 195 + pulse * 6, 40 + pulse * 5));
                g.fillRect(GAP + 1, top + 1, filled, h - 2);
            }
            if (!label.isEmpty())
            {
                Font font = FontManager.getRunescapeSmallFont();
                g.setFont(font);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
                FontMetrics metrics = g.getFontMetrics();
                int x = GAP + (bar ? (width - metrics.stringWidth(label)) / 2 : 0);
                int y = 11;
                g.setColor(BORDER);
                g.drawString(label, x + 1, y + 1);
                g.drawString(label, x - 1, y);
                g.drawString(label, x, y - 1);
                Color text = faded ? FADED_TEXT : Color.WHITE;
                g.setColor(!bar && accent != null ? accent : text);
                g.drawString(label, x, y);
            }
        }
        finally
        {
            g.dispose();
        }
        return image;
    }
}
