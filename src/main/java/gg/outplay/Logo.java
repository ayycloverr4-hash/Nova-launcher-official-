package gg.outplay;

import net.minecraft.client.gui.GuiGraphics;

/** The big blocky OY. */
final class Logo {
    private static final String[] ART = {
            ".XXXXX..XX...XX",
            "XX...XX.XX...XX",
            "XX...XX..XX.XX.",
            "XX...XX...XXX..",
            "XX...XX....X...",
            "XX...XX....X...",
            ".XXXXX.....X..."
    };

    static void draw(GuiGraphics g, int x, int y, int px) {
        paint(g, x + px / 2 + 1, y + px / 2 + 1, px, 0xFF003B52);
        paint(g, x, y, px, OutplayClient.BLUE);
    }

    private static void paint(GuiGraphics g, int x, int y, int px, int color) {
        for (int row = 0; row < ART.length; row++)
            for (int col = 0; col < ART[row].length(); col++)
                if (ART[row].charAt(col) == 'X')
                    g.fill(x + col * px, y + row * px, x + (col + 1) * px, y + (row + 1) * px, color);
    }
}
