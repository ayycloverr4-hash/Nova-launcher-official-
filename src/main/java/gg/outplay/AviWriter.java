package gg.outplay;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Minimal Motion-JPEG AVI file. */
final class AviWriter implements AutoCloseable {
    final int width, height;
    private final RandomAccessFile out;
    private final List<int[]> index = new ArrayList<>();

    AviWriter(Path file, int width, int height, int fps) throws IOException {
        this.width = width;
        this.height = height;
        out = new RandomAccessFile(file.toFile(), "rw");
        ByteBuffer h = ByteBuffer.allocate(224).order(ByteOrder.LITTLE_ENDIAN);
        tag(h, "RIFF").putInt(0);
        tag(h, "AVI ");
        tag(h, "LIST").putInt(192);
        tag(h, "hdrl");
        tag(h, "avih").putInt(56);
        h.putInt(1_000_000 / fps).putInt(0).putInt(0).putInt(0x10).putInt(0).putInt(0).putInt(1)
                .putInt(width * height * 3).putInt(width).putInt(height).putInt(0).putInt(0).putInt(0).putInt(0);
        tag(h, "LIST").putInt(116);
        tag(h, "strl");
        tag(h, "strh").putInt(56);
        tag(h, "vids");
        tag(h, "MJPG");
        h.putInt(0).putInt(0).putInt(0).putInt(1).putInt(fps).putInt(0).putInt(0)
                .putInt(width * height * 3).putInt(-1).putInt(0)
                .putShort((short) 0).putShort((short) 0).putShort((short) width).putShort((short) height);
        tag(h, "strf").putInt(40);
        h.putInt(40).putInt(width).putInt(height).putShort((short) 1).putShort((short) 24);
        tag(h, "MJPG");
        h.putInt(width * height * 3).putInt(0).putInt(0).putInt(0).putInt(0);
        tag(h, "LIST").putInt(0);
        tag(h, "movi");
        out.write(h.array());
    }

    private static ByteBuffer tag(ByteBuffer buffer, String name) {
        return buffer.put(name.getBytes(StandardCharsets.US_ASCII));
    }

    int frames() {
        return index.size();
    }

    long size() throws IOException {
        return out.length();
    }

    void add(byte[] jpeg) throws IOException {
        int offset = (int) (out.getFilePointer() - 220);
        ByteBuffer head = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        tag(head, "00dc").putInt(jpeg.length);
        out.write(head.array());
        out.write(jpeg);
        if ((jpeg.length & 1) == 1) out.write(0);
        index.add(new int[]{offset, jpeg.length});
    }

    @Override
    public void close() throws IOException {
        long moviEnd = out.getFilePointer();
        ByteBuffer idx = ByteBuffer.allocate(8 + index.size() * 16).order(ByteOrder.LITTLE_ENDIAN);
        tag(idx, "idx1").putInt(index.size() * 16);
        for (int[] entry : index) tag(idx, "00dc").putInt(0x10).putInt(entry[0]).putInt(entry[1]);
        out.write(idx.array());
        patch(4, (int) (out.length() - 8));
        patch(48, index.size());
        patch(140, index.size());
        patch(216, (int) (moviEnd - 220));
        out.close();
    }

    private void patch(long position, int value) throws IOException {
        out.seek(position);
        out.writeInt(Integer.reverseBytes(value));
    }
}
