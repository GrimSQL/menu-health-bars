package com.menuhealthbars;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import net.runelite.api.Client;
import net.runelite.api.IndexedSprite;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.ImageUtil;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class RenderTest
{
    @Test
    public void nativeSpriteRetainsOpaquePixelsAndTransparentGap()
    {
        Client client = mock(Client.class);
        IndexedSprite sprite = mock(IndexedSprite.class);
        when(client.createIndexedSprite()).thenReturn(sprite);
        BufferedImage bar = BarImage.draw(15, 30, true, "", false);
        ImageUtil.getImageIndexedSprite(bar, client);
        ArgumentCaptor<byte[]> pixels = ArgumentCaptor.forClass(byte[].class);
        verify(sprite).setPixels(pixels.capture());
        byte[] data = pixels.getValue();
        assertEquals(0, data[bar.getWidth() * 5 + 2]);
        assertNotEquals(0, data[bar.getWidth() * 5 + 8]);
        assertNotEquals(data[bar.getWidth() * 5 + 8], data[bar.getWidth() * 5 + 55]);
        verify(sprite).setOriginalWidth(bar.getWidth());
        verify(sprite).setOriginalHeight(bar.getHeight());
    }

    @Test
    public void renderMenus() throws IOException
    {
        File dir = new File("build/screens");
        assertTrue(dir.isDirectory() || dir.mkdirs());
        for (int mode = 1; mode < 8; mode++)
        {
            BufferedImage image = menu((mode & 1) != 0, (mode & 2) != 0, (mode & 4) != 0, -1);
            ImageIO.write(image, "png", new File(dir, "menu-" + mode + ".png"));
        }
        for (int i = 0; i < 28; i++)
        {
            int shade = MenuHealthBarsPlugin.shade(i * 50_000_000L);
            ImageIO.write(menu(true, false, false, shade), "png", new File(dir, String.format("pulse-%02d.png", i)));
        }
    }

    // Synthetic menu for comparing the actual sprites at native row spacing.
    private static BufferedImage menu(boolean bar, boolean hp, boolean percent, int pulse)
    {
        int[] values = {23, 10, 28, 2, 17, 7};
        BufferedImage image = new BufferedImage(364, 19 + 15 * (values.length + 3) + 3, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try
        {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            g.setFont(FontManager.getRunescapeBoldFont());
            g.setColor(new Color(0x5d5447));
            g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.setColor(Color.BLACK);
            g.fillRect(1, 1, image.getWidth() - 2, 16);
            g.drawRect(1, 18, image.getWidth() - 3, image.getHeight() - 20);
            line(g, "Choose Option", 4, 14, new Color(0x5d5447));
            int y = 31;
            for (int value : values)
            {
                int x = line(g, "Attack ", 4, y, Color.WHITE);
                x = line(g, "Greater Nechryael ", x, y, Color.YELLOW);
                x = line(g, "(level-200)", x, y, Color.RED);
                String label = BarImage.label(value, 30, hp ? 205 : null, percent);
                BufferedImage sprite = BarImage.draw(value, 30, bar, label, hp && percent, value == 28 ? pulse : -1);
                assertTrue(x + sprite.getWidth() < image.getWidth() - 2);
                g.drawImage(sprite, x, y - sprite.getHeight(), null);
                y += 15;
            }
            int x = line(g, "Take ", 4, y, Color.WHITE);
            line(g, "Death rune (46)", x, y, new Color(0xff9040));
            line(g, "Walk here", 4, y + 15, Color.WHITE);
            line(g, "Cancel", 4, y + 30, Color.WHITE);
            return image;
        }
        finally
        {
            g.dispose();
        }
    }

    private static int line(Graphics2D g, String text, int x, int y, Color color)
    {
        g.setColor(Color.BLACK);
        g.drawString(text, x + 1, y + 1);
        g.setColor(color);
        g.drawString(text, x, y);
        return x + g.getFontMetrics().stringWidth(text);
    }
}
