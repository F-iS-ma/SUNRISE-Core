package dev.sunrise;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.function.Function;

final class Config {
    static final List<String> GATES = List.of("minecraft:the_nether", "minecraft:the_end");
    enum Mode { AUTO, OPEN, CLOSED }

    record Gate(Mode mode, Optional<Instant> at) {
        boolean open(Instant now) {
            return mode == Mode.OPEN || (mode == Mode.AUTO && at.filter(t -> !now.isBefore(t)).isPresent());
        }

        String reason(ZoneId zone) {
            if (mode == Mode.CLOSED) return "운영자 수동 폐쇄 (개방 일정 보류)";
            return at.map(t -> "개방 예정 " + t.atZone(zone)).orElse("수동 개방 대기 (일정 미정)");
        }
    }

    record Gates(boolean enabled, ZoneId zone, Map<String, Gate> rules) {
        Gate blocked(String id, Instant now) {
            Gate rule = rules.get(id);
            return enabled && rule != null && !rule.open(now) ? rule : null;
        }

        Gates change(Path dir, String id, Mode mode) throws IOException {
            Map<String, Gate> next = new TreeMap<>(rules);
            next.put(id, new Gate(mode, rules.get(id).at));
            StringBuilder out = new StringBuilder();
            next.forEach((key, value) -> out.append(key).append('=').append(value.mode).append('\n'));
            Path tmp = Files.createTempFile(dir, "manual", ".tmp");
            try {
                Files.writeString(tmp, out);
                Files.move(tmp, dir.resolve("manual.properties"), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(tmp); }
            return new Gates(enabled, zone, Map.copyOf(next));
        }
    }

    record Scan(boolean enabled, String dimension, int x, int z, int radius, int rate,
                Map<String, Integer> targets) {}

    static Gates defaults() {
        return new Gates(true, ZoneId.of("Asia/Seoul"), Map.of(
            GATES.get(0), new Gate(Mode.AUTO, Optional.empty()),
            GATES.get(1), new Gate(Mode.AUTO, Optional.empty())));
    }

    static Gates gates(Path dir) throws IOException {
        Config c = new Config(dir, "gates.properties");
        Config manual = new Config(dir, "manual.properties");
        boolean enabled = c.bool();
        ZoneId zone = c.get("zone", ZoneId::of);
        Map<String, Gate> rules = new HashMap<>();
        for (String id : GATES) {
            Mode mode = manual.values.containsKey(id) ? manual.get(id, Mode::valueOf) : Mode.AUTO;
            Optional<Instant> at = c.get(id, s -> {
                if (s.isEmpty()) return Optional.empty();
                LocalDateTime time = LocalDateTime.parse(s);
                if (zone.getRules().getValidOffsets(time).size() != 1) throw new IllegalArgumentException();
                return Optional.of(time.atZone(zone).toInstant());
            });
            rules.put(id, new Gate(mode, at));
        }
        c.finish();
        manual.finish();
        return new Gates(enabled, zone, Map.copyOf(rules));
    }

    static RulePolicy rules(Path dir) throws IOException {
        Config c = new Config(dir, "rules.properties");
        RulePolicy rules = new RulePolicy(c.bool("limitBackpacks"), c.bool("blockVillagerTrades"),
            c.bool("blockEnchantingTables"),
            // Existing installations have only the original three keys.
            !c.values.containsKey("blockBackpackCrafting") || c.bool("blockBackpackCrafting"));
        c.finish();
        return rules;
    }

    static RewardPolicy rewards(Path dir) throws IOException {
        Config c = new Config(dir, "rewards.properties");
        var policy = new RewardPolicy(c.bool("fishingBooks"), c.bool("structureBooks"),
            c.number("bookMultiplier", 1, 100), c.bool("tokens"), c.number("tokenWeight", 0, 1000000),
            c.number("tokenCount", 1, 64), c.get("baseTreasureChance", Config::probability),
            c.number("baseWeightOverride", 0, 100000000), c.ids("crops"), c.ids("monsters"),
            c.ids("excludedDimensions"));
        c.finish();
        return policy;
    }

    private Set<String> ids(String key) throws IOException {
        return get(key, value -> {
            Set<String> ids = new HashSet<>();
            if (!value.isEmpty()) for (String part : value.split(",", -1)) ids.add(id(part.strip()));
            return Set.copyOf(ids);
        });
    }

    private static double probability(String s) {
        double value = Double.parseDouble(s);
        if (!(value >= 0 && value <= 1)) throw new IllegalArgumentException();
        return value;
    }

    static Scan scan(Path dir) throws IOException {
        Config c = new Config(dir, "scan.properties");
        boolean enabled = c.bool();
        String dimension = c.get("dimension", Config::id);
        int x = c.number("centerX", -29999984, 29999984);
        int z = c.number("centerZ", -29999984, 29999984);
        int radius = c.number("radius", 0, 60000000);
        int rate = c.number("chunksPerSecond", 1, 1000);
        Map<String, Integer> targets = new TreeMap<>();
        for (String key : List.copyOf(c.values.keySet())) {
            if (!key.startsWith("biome.") && !key.startsWith("structure.")) throw c.error(key);
            try { id(key.substring(key.indexOf('.') + 1)); }
            catch (IllegalArgumentException e) { throw c.error(key); }
            targets.put(key, c.values.get(key).isEmpty() ? 1 : c.number(key, 1, Integer.MAX_VALUE));
        }
        if (enabled && targets.isEmpty()) throw c.error("biome / structure");
        return new Scan(enabled, dimension, x, z, radius, rate, Map.copyOf(targets));
    }

    private final Map<String,String> values = new LinkedHashMap<>();
    private final String file;

    // Split only at '=' so a namespace colon is part of a key.
    private Config(Path dir, String file) throws IOException {
        this.file = file;
        Files.createDirectories(dir);
        Path path = dir.resolve(file);
        if (Files.notExists(path)) {
            if (file.equals("manual.properties")) return;
            try (InputStream stream = Config.class.getResourceAsStream("/" + file)) {
                Files.copy(Objects.requireNonNull(stream), path);
            }
        }
        int n = 0;
        for (String line : Files.readAllLines(path)) {
            n++;
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            int at = line.indexOf('=');
            if (at < 1 || values.put(line.substring(0, at).strip(), line.substring(at + 1).strip()) != null)
                throw error("line " + n);
        }
    }

    private static String id(String s) {
        if (!s.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) throw new IllegalArgumentException();
        return s;
    }

    private IOException error(String key) { return new IOException(file + " [" + key + "]"); }
    private void finish() throws IOException {
        if (!values.isEmpty()) throw error(values.keySet().iterator().next());
    }

    private <T> T get(String key, Function<String,T> parse) throws IOException {
        try { return parse.apply(Objects.requireNonNull(values.remove(key))); }
        catch (RuntimeException e) { throw error(key); }
    }

    private boolean bool() throws IOException {
        return bool("enabled");
    }

    private boolean bool(String key) throws IOException {
        return get(key, s -> switch (s) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException();
        });
    }

    private int number(String key, int min, int max) throws IOException {
        return get(key, s -> {
            int value = Integer.parseInt(s);
            if (value < min || value > max) throw new IllegalArgumentException();
            return value;
        });
    }
}
