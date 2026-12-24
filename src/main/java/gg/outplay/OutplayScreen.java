package gg.outplay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The module menu. */
final class OutplayScreen extends Screen {
    private static final String[] TABS = {"PvP", "HUD", "Winter"};
    private static final String[][] MODULES = {
            {"Toggle Sprint", "Keystrokes", "CPS", "Armor", "Potions", "Ping"},
            {"HUD", "Logo", "FPS", "Coords", "Clock", "Speed"},
            {"Snow", "Rain", "Drops"}
    };
    private static int tab;
    private final Screen parent;

    OutplayScreen(Screen parent) {
        super(Component.literal("Outplay"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int left = width / 2 - 122;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            Button button = Button.builder(Component.literal(TABS[i]), b -> {
                tab = index;
                rebuildWidgets();
            }).bounds(left + i * 82, 48, 80, 20).build();
            button.active = tab != i;
            addRenderableWidget(button);
        }
        for (int i = 0; i < MODULES[tab].length; i++) {
            String name = MODULES[tab][i];
            addRenderableWidget(Button.builder(label(name), button -> {
                Config.flip(name);
                button.setMessage(label(name));
                if (name.equals("Toggle Sprint")) minecraft.options.keySprint.setDown(false);
            }).bounds(left + (i % 2) * 124, 74 + (i / 2) * 22, 120, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Move modules"),
                b -> minecraft.setScreen(new HudEditorScreen(this))).bounds(left, 144, 120, 20).build());
        addRenderableWidget(Button.builder(recordLabel(), button -> {
            Recorder.toggle(minecraft);
            button.setMessage(recordLabel());
        }).bounds(left + 124, 144, 120, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(width / 2 - 60, 168, 120, 20).build());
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
        Logo.draw(g, width / 2 - 22, 8, 3);
        g.drawCenteredString(font, "O U T P L A Y", width / 2, 35, OutplayClient.BLUE);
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
