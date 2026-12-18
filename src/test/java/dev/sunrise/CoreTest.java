package dev.sunrise;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.zip.DeflaterOutputStream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static dev.sunrise.Config.*;
import static dev.sunrise.Inspection.*;
import static dev.sunrise.ScanJob.State.*;

class CoreTest {
    @TempDir Path dir;
    static final String NETHER = GATES.get(0);
    static final String PLAINS = "biome.minecraft:plains", TOWER = "structure.mod:tower";
    static final Area CHUNK = new Area(0, 0, 15, 15, 0, 16);

    @Test void schedulesAndManualRestart() throws Exception {
        assertNotNull(Config.gates(dir).blocked(NETHER, Instant.MAX));
        Path path = dir.resolve("gates.properties");
        Files.writeString(path, Files.readString(path).replace(NETHER + "=", NETHER + "=2030-01-01T09:00"));
        Gates rules = Config.gates(dir);
        Instant time = Instant.parse("2030-01-01T00:00:00Z");
        assertNotNull(rules.blocked(NETHER, time.minusNanos(1)));
        assertNull(rules.blocked(NETHER, time));
        assertNull(rules.blocked(NETHER, time.plusNanos(1)));
        assertNull(rules.blocked("mod:spiral_abyss", time));
        assertNull(rules.blocked("minecraft:overworld", time));
        rules.change(dir, NETHER, Mode.CLOSED);
        assertNotNull(Config.gates(dir).blocked(NETHER, time));
        Config.gates(dir).change(dir, NETHER, Mode.OPEN);
        assertNull(Config.gates(dir).blocked(NETHER, Instant.MIN));
        Config.gates(dir).change(dir, NETHER, Mode.AUTO);
        assertNotNull(Config.gates(dir).blocked(NETHER, Instant.MIN));
    }

    @Test void invalidReloadAndIndependentSwitches() throws Exception {
        Gates initial = Config.gates(dir);
        Path path = dir.resolve("gates.properties");
        String valid = Files.readString(path);
        Files.writeString(path, valid.replace("Asia/Seoul", "bad"));
        assertTrue(assertThrows(IOException.class, () -> Config.gates(dir)).getMessage().contains("zone"));
        assertNotNull(initial.blocked(NETHER, Instant.now()));
        assertTrue(Config.scan(dir).enabled());
        Files.writeString(path, valid.replace("true", "false"));
        assertNull(Config.gates(dir).blocked(NETHER, Instant.now()));
        Path scan = dir.resolve("scan.properties");
        String config = Files.readString(scan);
        Files.writeString(scan, config.replace("=1\n", "=\n").replace("true", "false"));
        assertFalse(Config.scan(dir).enabled());
        assertEquals(1, Config.scan(dir).targets().get(PLAINS));
        Files.writeString(scan, config.replace("chunksPerSecond=50", "chunksPerSecond=0"));
        assertThrows(IOException.class, () -> Config.scan(dir));
    }

    // A compressed 1.20.1 Anvil fixture with two references but a single valid start.
    private static void field(DataOutputStream out, int type, String key) throws IOException {
        out.writeByte(type);
        out.writeUTF(key);
    }

    private Path fixture() throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(new DeflaterOutputStream(data))) {
            field(out, 10, "");
            field(out, 3, "DataVersion"); out.writeInt(3465);
            field(out, 3, "xPos"); out.writeInt(0);
            field(out, 3, "zPos"); out.writeInt(0);
            field(out, 8, "Status"); out.writeUTF("minecraft:full");
            field(out, 10, "structures");
            field(out, 10, "References");
            field(out, 12, "mod:tower"); out.writeInt(2); out.writeLong(0); out.writeLong(0);
            out.writeByte(0);
            field(out, 10, "starts");
            field(out, 10, "mod:tower");
            field(out, 8, "id"); out.writeUTF("mod:tower");
            field(out, 3, "ChunkX"); out.writeInt(0);
            field(out, 3, "ChunkZ"); out.writeInt(0);
            field(out, 9, "Children"); out.writeByte(10); out.writeInt(1);
            field(out, 8, "id"); out.writeUTF("mod:piece");
            out.writeInt(0); // end piece, start, starts and structures
            field(out, 9, "sections"); out.writeByte(10); out.writeInt(1);
            field(out, 1, "Y"); out.writeByte(0);
            field(out, 10, "biomes");
            field(out, 9, "palette"); out.writeByte(8); out.writeInt(3);
            out.writeUTF("minecraft:plains"); out.writeUTF("mod:valley"); out.writeUTF("mod:unused");
            field(out, 12, "data"); out.writeInt(2); out.writeLong(1); out.writeLong(0);
            out.writeByte(0); out.writeByte(0); out.writeByte(0);
        }
        Path path = dir.resolve("r.0.0.mca");
        try (var file = new RandomAccessFile(path.toFile(), "rw")) {
            file.setLength(12288);
            file.writeInt(0x201);
            file.seek(8192);
            file.writeInt(data.size() + 1);
            file.writeByte(2);
            file.write(data.toByteArray());
        }
        return path;
    }

    @Test void liveUnpaddedRegionStillRequiresCompletePayload() throws Exception {
        Path file = fixture();
        try (var out = new RandomAccessFile(file.toFile(), "rw")) {
            out.seek(8192);
            long end = 8192L + 4 + out.readInt();
            out.setLength(end);
            assertEquals(3465, RegionReader.read(dir, 0, 0).get("DataVersion"));
            out.setLength(end - 1);
            assertThrows(IOException.class, () -> RegionReader.read(dir, 0, 0));
        }
    }

    @Test void countsStartsAndRealCellsOnly() throws Exception {
        Path path = fixture();
        byte[] before = Files.readAllBytes(path);
        Map<?,?> root = RegionReader.read(dir, 0, 0);
        Set<String> keys = Set.of(TOWER, PLAINS, "biome.mod:valley", "biome.mod:unused");
        var hits = inspect(root, 0, 0, CHUNK, keys);
        assertEquals(1, hits.get(TOWER).count());
        assertEquals(63, hits.get(PLAINS).count());
        assertEquals(new Hit(1, "2,2,2"), hits.get("biome.mod:valley"));
        assertFalse(hits.containsKey("biome.mod:unused"));
        var partial = inspect(root, 0, 0, new Area(0,0,7,7,0,16), keys);
        assertFalse(partial.containsKey(TOWER));
        assertEquals(15, partial.get(PLAINS).count());
        assertTrue(inspect(root, 0, 0, new Area(8,8,8,8,0,16), keys).containsKey(TOWER));
        assertThrows(IOException.class, () -> inspect(root, 1, 0, CHUNK, keys));
        assertArrayEquals(before, Files.readAllBytes(path));
        assertNull(RegionReader.read(dir, -1, -1));
        assertFalse(Files.exists(dir.resolve("r.-1.-1.mca")));
    }

    private ScanJob job(Area area, int rate, Map<String,Integer> targets, Set<String> unknown) {
        return new ScanJob(new Scan(true, "mod:test", 0, 0, 16, rate, targets), area, dir,
            dir.resolve("reports"), unknown, "world=test");
    }

    private String report() throws IOException {
        try (var files = Files.list(dir.resolve("reports"))) {
            return Files.readString(files.findFirst().orElseThrow());
        }
    }

    @Test void borderClipsNegativeAndPartialChunks() {
        Scan cfg = new Scan(true, "mod:test", 0, 0, 17, 1, Map.of(PLAINS, 1));
        Area area = Area.clipped(cfg, -16.5, -100, 16.5, 1, -64, 320);
        assertEquals(new Area(-17, -17, 15, 0, -64, 320), area);
        assertEquals(9, area.total());
        assertThrows(IllegalArgumentException.class, () -> Area.clipped(cfg, 100, 100, 200, 200, 0, 16));
    }

    @Test void nonPowerOfTwoPackingAndInvalidStarts() throws Exception {
        var start = Map.of("id", "INVALID");
        long[] packed = new long[4]; // five values, 3 bits each, 21 cells per long
        packed[3] = 4;
        var palette = List.of("mod:a", "mod:b", "mod:c", "mod:d", "minecraft:plains");
        var section = Map.of("Y", (byte)0, "biomes", Map.of("palette", palette, "data", packed));
        var root = Map.of("xPos", 0, "zPos", 0, "DataVersion", 3465, "Status", "minecraft:full",
            "sections", List.of(section), "structures", Map.of("starts", Map.of("mod:tower", start)));
        assertEquals(Map.of(PLAINS, new Hit(1, "14,14,14")), inspect(root, 0, 0, CHUNK, Set.of(PLAINS, TOWER)));
        packed[3] = 7;
        assertThrows(IOException.class, () -> inspect(root, 0, 0, CHUNK, Set.of(PLAINS)));
    }

    @Test void completeReport() throws Exception {
        fixture();
        job(CHUNK, 1000, Map.of(TOWER, 1, PLAINS, 63), Set.of()).run();
        assertTrue(report().contains("COMPLETE pass=true"));
    }

    @Test void missingAndUnknownAreDistinct() throws Exception {
        fixture();
        job(CHUNK, 1000, Map.of("biome.mod:no", 1, PLAINS, 64, "biome.mod:unused", 1),
            Set.of("biome.mod:no")).run();
        String result = report();
        assertTrue(result.contains("UNREGISTERED"));
        assertTrue(result.contains("ABSENT"));
        assertTrue(result.contains("BELOW_MINIMUM"));
        assertTrue(result.contains("pass=false"));
    }

    @Test void corruptAndUngeneratedAreInconclusive() throws Exception {
        Files.write(fixture(), new byte[0]);
        job(new Area(-1,0,1,1,0,16), 1000, Map.of(PLAINS, 1), Set.of()).run();
        assertTrue(report().contains("missing=1 errors=1"));
        assertTrue(report().contains("UNKNOWN"));
        assertTrue(report().contains("pass=false"));
    }

    @Test @Timeout(5) void pauseResumeCancel() throws Exception {
        var job = job(new Area(-16,0,160,1,0,16), 10, Map.of(TOWER, 1), Set.of());
        assertTrue(job.control(PAUSED));
        Thread thread = new Thread(job);
        thread.setDaemon(true);
        thread.start();
        assertTrue(job.status().contains("PAUSED 0/12"));
        assertTrue(job.control(RUNNING));
        while (job.status().contains(" 0/12")) Thread.sleep(5);
        assertTrue(job.control(PAUSED));
        assertTrue(job.control(CANCELLING));
        thread.join();
        assertFalse(job.active());
        assertTrue(report().contains("CANCELLED pass=false"));
        assertTrue(report().contains("UNKNOWN"));
    }
}
