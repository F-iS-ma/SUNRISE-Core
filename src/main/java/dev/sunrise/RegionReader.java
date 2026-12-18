package dev.sunrise;

import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** A read-only Anvil reader. Never opens a RegionFile with write/create options. */
final class RegionReader {
    private static final int LIMIT = 32 << 20;

    static Map<?,?> read(Path folder, int x, int z) throws IOException {
        Path file = folder.resolve("r." + (x >> 5) + "." + (z >> 5) + ".mca");
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ)) {
            int slot = ((x & 31) + 32 * (z & 31)) * 4;
            long stamp = stamp(channel, slot);
            int location = (int) (stamp >>> 32);
            if (location == 0) return null;
            long offset = (location >>> 8) * 4096L;
            int capacity = (location & 255) * 4096;
            // A live server can leave the last sector unpadded until the region is closed.
            check(offset >= 8192 && capacity > 0);
            ByteBuffer header = bytes(channel, offset, 5);
            int length = header.getInt();
            int method = header.get() & 255;
            check(length >= 1 && length <= capacity - 4 && offset + 4 + length <= channel.size());
            InputStream raw;
            if ((method & 128) != 0) {
                check(length == 1);
                raw = Files.newInputStream(folder.resolve("c." + x + "." + z + ".mcc"));
            } else {
                raw = new ByteArrayInputStream(bytes(channel, offset + 5, length - 1).array());
            }
            try (raw; InputStream decoded = switch (method & 127) {
                case 1 -> new GZIPInputStream(raw);
                case 2 -> new InflaterInputStream(raw);
                case 3 -> raw;
                default -> throw new IOException("compression");
            }) {
                byte[] data = decoded.readNBytes(LIMIT + 1);
                check(data.length <= LIMIT && stamp == stamp(channel, slot));
                return new RegionReader(data).root();
            }
        } catch (NoSuchFileException e) {
            if (file.toString().equals(e.getFile())) return null;
            throw e;
        }
    }

    private static long stamp(FileChannel ch, int slot) throws IOException {
        return ((long) bytes(ch, slot, 4).getInt() << 32)
            | Integer.toUnsignedLong(bytes(ch, 4096 + slot, 4).getInt());
    }

    private static ByteBuffer bytes(FileChannel ch, long pos, int length) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(length);
        while (b.hasRemaining()) if (ch.read(b, pos + b.position()) <= 0) throw new EOFException();
        return b.flip();
    }

    static void check(boolean valid) throws IOException {
        if (!valid) throw new IOException("Invalid or changed chunk");
    }

    private final DataInputStream input;
    private int budget = 500_000;
    private RegionReader(byte[] data) {
        input = new DataInputStream(new ByteArrayInputStream(data));
    }

    private Map<?,?> root() throws IOException {
        check(input.readUnsignedByte() == 10);
        input.readUTF();
        Map<?,?> root = (Map<?,?>) tag(10, 0);
        check(input.available() == 0);
        return root;
    }

    private int length(int scale) throws IOException {
        int count = input.readInt();
        check(count >= 0 && count <= input.available() / scale);
        return count;
    }

    // Only retain scalar values, compounds, lists and packed longs used by chunk inspection.
    private Object tag(int type, int depth) throws IOException {
        check(depth <= 128 && --budget >= 0);
        return switch (type) {
            case 1 -> input.readByte();
            case 2 -> input.readShort();
            case 3 -> input.readInt();
            case 4 -> input.readLong();
            case 5 -> input.readFloat();
            case 6 -> input.readDouble();
            case 7, 11 -> {
                int scale = type == 7 ? 1 : 4;
                input.skipNBytes(length(scale) * scale);
                yield Boolean.TRUE;
            }
            case 8 -> input.readUTF();
            case 9 -> {
                int child = input.readUnsignedByte(), count = length(1);
                check(count <= budget);
                List<Object> result = new ArrayList<>();
                for (int i = 0; i < count; i++) result.add(tag(child, depth + 1));
                yield result;
            }
            case 10 -> {
                Map<String,Object> result = new HashMap<>();
                for (int child; (child = input.readUnsignedByte()) != 0;) {
                    String key = input.readUTF();
                    check(result.put(key, tag(child, depth + 1)) == null);
                }
                yield result;
            }
            case 12 -> {
                long[] result = new long[length(8)];
                for (int i = 0; i < result.length; i++) result[i] = input.readLong();
                yield result;
            }
            default -> throw new IOException("NBT type");
        };
    }
}
