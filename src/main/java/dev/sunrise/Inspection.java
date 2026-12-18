package dev.sunrise;

import java.io.IOException;
import java.util.*;

import static dev.sunrise.RegionReader.check;

final class Inspection {
    record Area(int minX, int minZ, int maxX, int maxZ, int minY, int maxY) {
        Area {
            if (minX > maxX || minZ > maxZ || minY >= maxY) throw new IllegalArgumentException("empty area");
        }
        // Block centers inside [min,max) intersected with the configured square.
        static Area clipped(Config.Scan cfg, double west, double north, double east, double south,
                            int minY, int maxY) {
            return new Area(
                Math.max(cfg.x() - cfg.radius(), (int) Math.ceil(west - .5)),
                Math.max(cfg.z() - cfg.radius(), (int) Math.ceil(north - .5)),
                Math.min(cfg.x() + cfg.radius(), (int) Math.ceil(east - .5) - 1),
                Math.min(cfg.z() + cfg.radius(), (int) Math.ceil(south - .5) - 1), minY, maxY);
        }

        boolean contains(int x, int z) {
            return minX <= x && x <= maxX && minZ <= z && z <= maxZ;
        }
        int columns() { return (maxX >> 4) - (minX >> 4) + 1; }
        long total() { return (long) columns() * ((maxZ >> 4) - (minZ >> 4) + 1); }
    }

    record Hit(long count, String sample) {
        Hit add(Hit other) { return new Hit(count + other.count, sample); }
    }

    // Commit only after validating every relevant section of this chunk.
    static Map<String, Hit> inspect(Map<?,?> root, int x, int z, Area area, Set<String> targets)
            throws IOException {
        check(Integer.valueOf(x).equals(root.get("xPos")) && Integer.valueOf(z).equals(root.get("zPos")));
        check("minecraft:full".equals(root.get("Status")) && Integer.valueOf(3465).equals(root.get("DataVersion")));
        Map<String, Hit> hits = new HashMap<>();
        Map<?,?> starts = (Map<?,?>) ((Map<?,?>) root.get("structures")).get("starts");
        for (var entry : starts.entrySet()) {
            Map<?,?> start = (Map<?,?>) entry.getValue();
            if ("INVALID".equals(start.get("id"))) continue;
            check(entry.getKey().equals(start.get("id")) && Integer.valueOf(x).equals(start.get("ChunkX"))
                && Integer.valueOf(z).equals(start.get("ChunkZ")));
            List<?> pieces = (List<?>) start.get("Children");
            if (pieces.isEmpty()) continue;
            check(pieces.stream().allMatch(p -> p instanceof Map<?,?> m && m.get("id") instanceof String));
            String key = "structure." + entry.getKey();
            int cx = x * 16 + 8, cz = z * 16 + 8;
            if (targets.contains(key) && area.contains(cx, cz)) hits.put(key, new Hit(1, cx + ",*," + cz));
        }
        Set<Integer> seen = new HashSet<>();
        for (Object item : (List<?>) root.get("sections")) {
            Map<?,?> section = (Map<?,?>) item;
            int bottom = (Byte) section.get("Y") * 16;
            if (bottom < area.minY || bottom >= area.maxY) continue;
            check(seen.add(bottom));
            Map<?,?> biomes = (Map<?,?>) section.get("biomes");
            List<?> palette = (List<?>) biomes.get("palette");
            int size = palette.size();
            check(size > 0 && size <= 64);
            String[] keys = new String[size];
            for (int i = 0; i < size; i++) {
                check(palette.get(i) instanceof String id && id.contains(":"));
                keys[i] = "biome." + palette.get(i);
            }
            int bits = Math.max(1, 32 - Integer.numberOfLeadingZeros(size - 1));
            int perLong = 64 / bits;
            long[] data = (long[]) biomes.get("data");
            if (size > 1) check(data != null && data.length == (63 / perLong + 1));
            else check(data == null || data.length == 0);
            for (int i = 0; i < 64; i++) {
                int index = size == 1 ? 0 : (int) (data[i / perLong] >>> ((i % perLong) * bits)) & ((1 << bits) - 1);
                check(index < size);
                int bx = x * 16 + (i & 3) * 4 + 2, bz = z * 16 + ((i >> 2) & 3) * 4 + 2;
                if (!area.contains(bx, bz) || !targets.contains(keys[index])) continue;
                int by = bottom + (i >> 4) * 4 + 2;
                hits.merge(keys[index], new Hit(1, bx + "," + by + "," + bz), Hit::add);
            }
        }
        check(seen.size() * 16 == area.maxY - area.minY);
        return hits;
    }
}
