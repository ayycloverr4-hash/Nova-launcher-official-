package gg.outplay;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

final class Config {
    static final String[] MODULES = {"HUD", "Logo", "FPS", "Ping", "CPS", "Coords", "Keystrokes", "Armor"};
    private static final Properties VALUES = new Properties();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("outplay.properties");
    }

    static void load() {
        try (InputStream in = Files.newInputStream(file())) {
            VALUES.load(in);
        } catch (Exception ignored) {
        }
    }

    static boolean on(String name) {
        return !"false".equals(VALUES.getProperty(name));
    }

    static void flip(String name) {
        VALUES.setProperty(name, String.valueOf(!on(name)));
        try (OutputStream out = Files.newOutputStream(file())) {
            VALUES.store(out, "Outplay Client");
        } catch (Exception ignored) {
        }
    }
}
