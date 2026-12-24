package gg.outplay;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Set;

final class Config {
    private static final Set<String> OFF_BY_DEFAULT = Set.of("Toggle Sprint");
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
        return Boolean.parseBoolean(VALUES.getProperty(name, String.valueOf(!OFF_BY_DEFAULT.contains(name))));
    }

    static void flip(String name) {
        VALUES.setProperty(name, String.valueOf(!on(name)));
        save();
    }

    static int get(String key, int fallback) {
        try {
            return Integer.parseInt(VALUES.getProperty(key, ""));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    static void set(String key, int value) {
        VALUES.setProperty(key, String.valueOf(value));
    }

    static void forget(String key) {
        VALUES.remove(key);
    }

    static void save() {
        try (OutputStream out = Files.newOutputStream(file())) {
            VALUES.store(out, "Outplay Client");
        } catch (Exception ignored) {
        }
    }
}
