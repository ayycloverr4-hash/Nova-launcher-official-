package gg.outplay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.Random;

/** Menu background, falling snow, rain and drops on the screen. */
public final class Winter {
    private static final Identifier PICTURE =
            Identifier.fromNamespaceAndPath("outplay", "textures/gui/title.png");
    private static final int PICTURE_W = 675, PICTURE_H = 1200;

    /** Scales the picture to cover the screen, cropping what does not fit. */
    public static void background(GuiGraphics g) {
        int w = g.guiWidth(), h = g.guiHeight();
        float scale = Math.max(w / (float) PICTURE_W, h / (float) PICTURE_H);
        int regionW = Math.min(PICTURE_W, Math.round(w / scale));
        int regionH = Math.min(PICTURE_H, Math.round(h / scale));
        // On wide screens keep the mountain and the aurora in view.
        float v = (PICTURE_H - regionH) * 0.45f;
        g.blit(RenderPipelines.GUI_TEXTURED, PICTURE, 0, 0, (PICTURE_W - regionW) / 2f, v,
                w, h, regionW, regionH, PICTURE_W, PICTURE_H);
    }

    static void weather(GuiGraphics g) {
        int w = g.guiWidth(), h = g.guiHeight();
        double t = System.nanoTime() / 1e9;
        if (Config.on("Snow")) {
            for (int i = 0; i < 140; i++) {
                Random r = new Random(i * 7919L);
                double speed = 12 + r.nextInt(28);
                int x = (int) Math.floorMod((long) (r.nextInt(4096) + Math.sin(t + i) * 8), (long) w);
                int y = (int) ((r.nextInt(4096) + t * speed) % h);
                int size = i % 6 == 0 ? 2 : 1;
                g.fill(x, y, x + size, y + size, 0xD0FFFFFF);
            }
        }
        if (Config.on("Rain")) {
            for (int i = 0; i < 70; i++) {
                Random r = new Random(i * 104729L);
                int x = r.nextInt(w);
                int y = (int) ((r.nextInt(4096) + t * (220 + r.nextInt(120))) % h);
                g.fill(x, y, x + 1, y + 7, 0x55A8D8FF);
            }
        }
        if (Config.on("Drops")) {
            for (int i = 0; i < 24; i++) {
                double period = 3 + (i % 5);
                double clock = t / period + i * 0.37;
                double life = clock - Math.floor(clock);
                Random r = new Random(i * 31L + (long) Math.floor(clock) * 1009L);
                int x = r.nextInt(w);
                int y = r.nextInt(h) + (int) (life * life * 18);
                drop(g, x, y, 2 + r.nextInt(3), (int) ((1 - life) * 130));
            }
        }
    }

    private static void drop(GuiGraphics g, int x, int y, int size, int alpha) {
        int water = alpha << 24 | 0x9FD4FF;
        g.fill(x + 1, y, x + size, y + 1, water);
        g.fill(x, y + 1, x + size + 1, y + size + 1, water);
        g.fill(x + 1, y + size + 1, x + size, y + size + 2, water);
        g.fill(x + 1, y + 1, x + 2, y + 2, Math.min(255, alpha * 2) << 24 | 0xFFFFFF);
    }
}
