package gg.outplay;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class OutplayClient implements ClientModInitializer {
    public static final int BLUE = 0xFF00BBFF;

    @Override
    public void onInitializeClient() {
        Config.load();

        KeyMapping menu = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.outplay.menu",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));
        KeyMapping record = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.outplay.record",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F9, KeyMapping.Category.MISC));

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("outplay", "hud"),
                (graphics, delta) -> Hud.render(graphics));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.consumeClick()) client.setScreen(new OutplayScreen(client.screen));
            while (record.consumeClick()) Recorder.toggle(client);
            Hud.tick(client);
            Recorder.tick(client);
        });

        // Touch players have no Right Shift, so there is also an OY button.
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            // Weather on every menu that is not inside a world.
            ScreenEvents.afterRender(screen).register((s, graphics, mouseX, mouseY, delta) -> {
                if (client.level == null) Winter.weather(graphics);
            });
            if (screen instanceof TitleScreen || screen instanceof PauseScreen) {
                Screens.getButtons(screen).add(Button.builder(Component.literal("OY"),
                        b -> client.setScreen(new OutplayScreen(screen))).bounds(4, 4, 32, 20).build());
            }
        });

        ClientLifecycleEvents.CLIENT_STARTED.register(Servers::ensure);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> Recorder.stop());
    }
}
