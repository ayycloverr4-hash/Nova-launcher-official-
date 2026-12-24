package gg.outplay;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import org.lwjgl.stb.STBIWriteCallback;
import org.lwjgl.stb.STBImageWrite;
import org.lwjgl.system.MemoryUtil;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Records the game's own picture. Touch controls are drawn by the launcher on top of
 * the game, so they never appear in the video. No sound.
 */
final class Recorder {
    private static final int FPS = 20;
    private static final long MAX_BYTES = 1_500_000_000L;

    private static Session session;

    private static final class Session {
        final ExecutorService worker = Executors.newSingleThreadExecutor();
        final AtomicInteger pending = new AtomicInteger();
        final long start = System.nanoTime();
        final Path file;
        AviWriter writer;
        volatile boolean failed, full;

        Session(Path file) {
            this.file = file;
        }
    }

    static boolean isRecording() {
        return session != null;
    }

    static void toggle(Minecraft mc) {
        if (session != null) {
            Path file = session.file;
            stop();
            say(mc, "Saved outplay-recordings/" + file.getFileName());
            return;
        }
        try {
            Path folder = mc.gameDirectory.toPath().resolve("outplay-recordings");
            Files.createDirectories(folder);
            String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
            session = new Session(folder.resolve(name + ".avi"));
            say(mc, "Recording started");
        } catch (IOException e) {
            say(mc, "Could not start recording: " + e.getMessage());
        }
    }

    static void tick(Minecraft mc) {
        Session current = session;
        if (current == null) return;
        if (current.failed || current.full) {
            toggle(mc);
            return;
        }
        // Skip a frame instead of piling them up on slow phones.
        if (current.pending.get() >= 2) return;
        current.pending.incrementAndGet();
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
            if (current.worker.isShutdown()) {
                image.close();
                return;
            }
            long at = System.nanoTime();
            current.worker.execute(() -> {
                try (NativeImage frame = image) {
                    encode(current, frame, at);
                } catch (Exception e) {
                    current.failed = true;
                } finally {
                    current.pending.decrementAndGet();
                }
            });
        });
    }

    static void stop() {
        Session current = session;
        if (current == null) return;
        session = null;
        current.worker.execute(() -> {
            try {
                if (current.writer != null) current.writer.close();
            } catch (IOException ignored) {
            }
        });
        current.worker.shutdown();
    }

    private static void encode(Session s, NativeImage image, long at) throws IOException {
        int scale = image.getHeight() > 800 ? 2 : 1;
        int width = (image.getWidth() / scale) & ~1;
        int height = (image.getHeight() / scale) & ~1;
        if (s.writer == null) s.writer = new AviWriter(s.file, width, height, FPS);
        // The window changed size mid-recording: end this file cleanly.
        if (width != s.writer.width || height != s.writer.height) {
            s.full = true;
            return;
        }

        ByteBuffer pixels = MemoryUtil.memAlloc(width * height * 3);
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream(1 << 17);
        STBIWriteCallback callback = STBIWriteCallback.create((context, data, size) -> {
            ByteBuffer chunk = STBIWriteCallback.getData(data, size);
            byte[] bytes = new byte[chunk.remaining()];
            chunk.get(bytes);
            jpeg.write(bytes, 0, bytes.length);
        });
        try {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int argb = image.getPixel(x * scale, y * scale);
                    pixels.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb);
                }
            }
            pixels.flip();
            STBImageWrite.stbi_write_jpg_to_func(callback, 0L, width, height, 3, pixels, 80);
        } finally {
            callback.free();
            MemoryUtil.memFree(pixels);
        }

        // Repeat frames as needed so playback speed matches real time.
        long due = (at - s.start) * FPS / 1_000_000_000L + 1;
        byte[] frame = jpeg.toByteArray();
        while (s.writer.frames() < due && s.writer.size() < MAX_BYTES) s.writer.add(frame);
        if (s.writer.size() >= MAX_BYTES) s.full = true;
    }

    private static void say(Minecraft mc, String text) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal("[Outplay] " + text), false);
    }
}
