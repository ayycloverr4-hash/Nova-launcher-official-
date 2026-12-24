package gg.outplay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;

final class Hud {
    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>();
    private static final ArrayDeque<Long> RIGHT = new ArrayDeque<>();
    private static boolean leftWas, rightWas;

    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        boolean left = mc.options.keyAttack.isDown();
        boolean right = mc.options.keyUse.isDown();
        if (left && !leftWas) LEFT.add(now);
        if (right && !rightWas) RIGHT.add(now);
        if (mc.player != null && Config.on("Toggle Sprint") && mc.options.keyUp.isDown()) {
            mc.options.keySprint.setDown(true);
        }
        leftWas = left;
        rightWas = right;
        while (!LEFT.isEmpty() && now - LEFT.peek() > 1000) LEFT.poll();
        while (!RIGHT.isEmpty() && now - RIGHT.peek() > 1000) RIGHT.poll();
    }

    /** The movable pieces of the HUD, with their starting place and size. */
    enum Part {
        LOGO("Logo", 4, 4, 34, 17), FPS("FPS", 4, 24, 60, 13), PING("Ping", 4, 39, 66, 13),
        CPS("CPS", 4, 54, 60, 13), COORDS("Coords", 4, 69, 150, 13), CLOCK("Clock", 4, 84, 60, 13),
        SPEED("Speed", 4, 99, 70, 13), KEYS("Keystrokes", 4, 116, 58, 78),
        ARMOR("Armor", -52, 40, 48, 94), POTIONS("Potions", -104, 4, 100, 60);

        final String module;
        final int startX, startY, w, h;

        Part(String module, int startX, int startY, int w, int h) {
            this.module = module;
            this.startX = startX;
            this.startY = startY;
            this.w = w;
            this.h = h;
        }

        int x(int screen) {
            int x = Config.get(name() + ".x", startX < 0 ? screen + startX : startX);
            return Math.max(0, Math.min(x, screen - w));
        }

        int y(int screen) {
            return Math.max(0, Math.min(Config.get(name() + ".y", startY), screen - h));
        }
    }

    static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !Config.on("HUD")) return;
        if (mc.screen instanceof HudEditorScreen) return;
        for (Part part : Part.values()) {
            if (Config.on(part.module)) draw(g, mc, part, part.x(g.guiWidth()), part.y(g.guiHeight()));
        }
    }

    private static void draw(GuiGraphics g, Minecraft mc, Part part, int x, int y) {
        switch (part) {
            case LOGO -> Logo.draw(g, x, y, 2);
            case FPS -> label(g, mc, "FPS " + mc.getFps(), x, y);
            case PING -> {
                if (mc.getConnection() == null) return;
                PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                if (info != null) label(g, mc, "PING " + info.getLatency() + " ms", x, y);
            }
            case CPS -> label(g, mc, "CPS " + LEFT.size() + " | " + RIGHT.size(), x, y);
            case COORDS -> label(g, mc, String.format("XYZ %.0f %.0f %.0f  %s", mc.player.getX(), mc.player.getY(),
                    mc.player.getZ(), mc.player.getDirection().getName().toUpperCase()), x, y);
            case CLOCK -> label(g, mc, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")), x, y);
            case SPEED -> {
                double dx = mc.player.getX() - mc.player.xo, dz = mc.player.getZ() - mc.player.zo;
                label(g, mc, String.format("%.1f m/s", Math.sqrt(dx * dx + dz * dz) * 20), x, y);
            }
            case KEYS -> {
                key(g, mc, "W", x + 20, y, 18, mc.options.keyUp.isDown());
                key(g, mc, "A", x, y + 20, 18, mc.options.keyLeft.isDown());
                key(g, mc, "S", x + 20, y + 20, 18, mc.options.keyDown.isDown());
                key(g, mc, "D", x + 40, y + 20, 18, mc.options.keyRight.isDown());
                key(g, mc, "LMB", x, y + 40, 28, mc.options.keyAttack.isDown());
                key(g, mc, "RMB", x + 30, y + 40, 28, mc.options.keyUse.isDown());
                key(g, mc, "SPACE", x, y + 60, 58, mc.options.keyJump.isDown());
            }
            case ARMOR -> {
                EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                        EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
                int row = y;
                for (EquipmentSlot slot : slots) {
                    ItemStack stack = mc.player.getItemBySlot(slot);
                    if (stack.isEmpty()) continue;
                    g.fill(x, row, x + 48, row + 18, 0x90000000);
                    g.renderItem(stack, x + 1, row + 1);
                    String text = stack.isDamageableItem()
                            ? String.valueOf(stack.getMaxDamage() - stack.getDamageValue())
                            : String.valueOf(stack.getCount());
                    g.drawString(mc.font, text, x + 20, row + 5, 0xFFFFFFFF);
                    row += 19;
                }
            }
            case POTIONS -> {
                int row = y;
                for (MobEffectInstance effect : mc.player.getActiveEffects()) {
                    int seconds = effect.getDuration() / 20;
                    String time = effect.isInfiniteDuration() ? "--"
                            : String.format("%d:%02d", seconds / 60, seconds % 60);
                    label(g, mc, effect.getEffect().value().getDisplayName().getString() + " " + time, x, row);
                    row += 15;
                }
            }
        }
    }

    private static void label(GuiGraphics g, Minecraft mc, String text, int x, int y) {
        g.fill(x, y, x + 8 + mc.font.width(text), y + 13, 0x90000000);
        g.fill(x, y, x + 2, y + 13, OutplayClient.BLUE);
        g.drawString(mc.font, text, x + 5, y + 3, 0xFFFFFFFF);
    }

    private static void key(GuiGraphics g, Minecraft mc, String name, int x, int y, int width, boolean down) {
        g.fill(x, y, x + width, y + 18, down ? OutplayClient.BLUE : 0x90000000);
        g.drawString(mc.font, name, x + (width - mc.font.width(name)) / 2 + 1, y + 5,
                down ? 0xFF00131A : 0xFFFFFFFF);
    }
}
