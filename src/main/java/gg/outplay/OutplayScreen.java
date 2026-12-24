package gg.outplay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class OutplayScreen extends Screen {
    private final Screen parent;

    OutplayScreen(Screen parent) {
        super(Component.literal("Outplay"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int left = width / 2 - 122;
        int top = 64;
        for (int i = 0; i < Config.MODULES.length; i++) {
            String name = Config.MODULES[i];
            addRenderableWidget(Button.builder(label(name), button -> {
                Config.flip(name);
                button.setMessage(label(name));
            }).bounds(left + (i % 2) * 124, top + (i / 2) * 22, 120, 20).build());
        }
        int bottom = top + 92;
        addRenderableWidget(Button.builder(recordLabel(), button -> {
            Recorder.toggle(minecraft);
            button.setMessage(recordLabel());
        }).bounds(left, bottom, 120, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(left + 124, bottom, 120, 20).build());
    }

    private static Component label(String name) {
        return Component.literal(name + (Config.on(name) ? ": ON" : ": OFF"));
    }

    private static Component recordLabel() {
        return Component.literal(Recorder.isRecording() ? "Stop recording" : "Start recording");
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        Logo.draw(g, width / 2 - 37, 6, 5);
        g.drawCenteredString(font, "O U T P L A Y", width / 2, 50, OutplayClient.BLUE);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
