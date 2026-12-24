package gg.outplay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag the HUD boxes to where you want them. */
final class HudEditorScreen extends Screen {
    private final Screen parent;
    private Hud.Part held;
    private int grabX, grabY;

    HudEditorScreen(Screen parent) {
        super(Component.literal("Move modules"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
            for (Hud.Part part : Hud.Part.values()) {
                Config.forget(part.name() + ".x");
                Config.forget(part.name() + ".y");
            }
        }).bounds(width / 2 - 82, height - 28, 80, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(width / 2 + 2, height - 28, 80, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        for (Hud.Part part : Hud.Part.values()) {
            if (!Config.on(part.module)) continue;
            int x = part.x(width), y = part.y(height);
            g.fill(x, y, x + part.w, y + part.h, part == held ? 0xB000BBFF : 0x80103A6B);
            g.drawString(font, part.module, x + 2, y + 2, 0xFFFFFFFF);
        }
        g.drawCenteredString(font, "Drag a box to move it", width / 2, height - 42, OutplayClient.BLUE);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (super.mouseClicked(event, doubled)) return true;
        for (Hud.Part part : Hud.Part.values()) {
            int x = part.x(width), y = part.y(height);
            if (Config.on(part.module) && event.x() >= x && event.x() < x + part.w
                    && event.y() >= y && event.y() < y + part.h) {
                held = part;
                grabX = (int) event.x() - x;
                grabY = (int) event.y() - y;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (held == null) return super.mouseDragged(event, dx, dy);
        Config.set(held.name() + ".x", (int) event.x() - grabX);
        Config.set(held.name() + ".y", (int) event.y() - grabY);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        held = null;
        Config.save();
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        Config.save();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
