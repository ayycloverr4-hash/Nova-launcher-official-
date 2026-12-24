package gg.outplay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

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
        leftWas = left;
        rightWas = right;
        while (!LEFT.isEmpty() && now - LEFT.peek() > 1000) LEFT.poll();
        while (!RIGHT.isEmpty() && now - RIGHT.peek() > 1000) RIGHT.poll();
    }

    static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !Config.on("HUD")) return;

        int y = 4;
        if (Config.on("Logo")) {
            Logo.draw(g, 5, y, 2);
            y += 20;
        }
        if (Config.on("FPS")) y = label(g, mc, "FPS " + mc.getFps(), y);
        if (Config.on("Ping") && mc.getConnection() != null) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info != null) y = label(g, mc, "PING " + info.getLatency() + " ms", y);
        }
        if (Config.on("CPS")) y = label(g, mc, "CPS " + LEFT.size() + " | " + RIGHT.size(), y);
        if (Config.on("Coords")) {
            y = label(g, mc, String.format("XYZ %.0f %.0f %.0f  %s", mc.player.getX(), mc.player.getY(),
                    mc.player.getZ(), mc.player.getDirection().getName().toUpperCase()), y);
        }
        if (Config.on("Keystrokes")) {
            int x = 4, top = y + 4;
            key(g, mc, "W", x + 20, top, 18, mc.options.keyUp.isDown());
            key(g, mc, "A", x, top + 20, 18, mc.options.keyLeft.isDown());
            key(g, mc, "S", x + 20, top + 20, 18, mc.options.keyDown.isDown());
            key(g, mc, "D", x + 40, top + 20, 18, mc.options.keyRight.isDown());
            key(g, mc, "LMB", x, top + 40, 28, mc.options.keyAttack.isDown());
            key(g, mc, "RMB", x + 30, top + 40, 28, mc.options.keyUse.isDown());
            key(g, mc, "SPACE", x, top + 60, 58, mc.options.keyJump.isDown());
        }
        if (Config.on("Armor")) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                    EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
            int x = g.guiWidth() - 52;
            int row = g.guiHeight() / 2 - 45;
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
    }

    private static int label(GuiGraphics g, Minecraft mc, String text, int y) {
        g.fill(4, y, 12 + mc.font.width(text), y + 13, 0x90000000);
        g.fill(4, y, 6, y + 13, OutplayClient.BLUE);
        g.drawString(mc.font, text, 9, y + 3, 0xFFFFFFFF);
        return y + 15;
    }

    private static void key(GuiGraphics g, Minecraft mc, String name, int x, int y, int width, boolean down) {
        g.fill(x, y, x + width, y + 18, down ? OutplayClient.BLUE : 0x90000000);
        g.drawString(mc.font, name, x + (width - mc.font.width(name)) / 2 + 1, y + 5,
                down ? 0xFF00131A : 0xFFFFFFFF);
    }
}
