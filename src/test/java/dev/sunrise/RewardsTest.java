package dev.sunrise;

import com.google.gson.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.Random;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class RewardsTest {
    @TempDir Path dir;
    RewardPolicy policy;

    @BeforeEach void defaults() throws IOException { policy = Config.rewards(dir); }

    private RewardPolicy change(String from, String to) throws IOException {
        Path path = dir.resolve("rewards.properties");
        Files.writeString(path, Files.readString(path).replace(from, to));
        return Config.rewards(dir);
    }

    private static JsonObject table() {
        return JsonParser.parseString("""
           {"pools":[{"rolls":1,"entries":[
             {"type":"minecraft:item","name":"minecraft:book","weight":1,"quality":2,
              "functions":[{"function":"minecraft:enchant_with_levels","levels":30}]},
             {"type":"minecraft:item","name":"minecraft:book"},
             {"type":"minecraft:item","name":"minecraft:bow","weight":4,
              "functions":[{"function":"minecraft:enchant_randomly"}]}
           ]}]}
           """).getAsJsonObject();
    }

    private static JsonArray entries(JsonObject root) {
        return root.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries");
    }

    @Test void postBookWeightIsUsedForAllRates() {
        var root = table();
        int sum = LootAdjustments.apply(RewardPolicy.TREASURE, root, policy, true);
        assertEquals(7, sum);
        assertEquals(0.125, policy.conditional(sum));
        assertEquals(0.00625, policy.probability(sum));
        assertEquals(4, entries(root).size());
        assertEquals(RewardPolicy.TOKEN, entries(root).get(3).getAsJsonObject().get("name").getAsString());
    }

    @Test void onlyBookBaseWeightChanges() {
        var expected = table();
        entries(expected).get(0).getAsJsonObject().addProperty("weight", 2);
        for (String id : new String[]{"minecraft:chests/stronghold_library", "other:chests/castle", RewardPolicy.TREASURE}) {
            var actual = table();
            assertEquals(0, LootAdjustments.apply(id, actual, policy, false));
            assertEquals(expected, actual);
        }
        var direct = table();
        var entry = entries(direct).get(1).getAsJsonObject();
        entry.addProperty("name", "minecraft:enchanted_book");
        LootAdjustments.apply("minecraft:chests/test", direct, policy, true);
        assertEquals(2, entry.get("weight").getAsInt());
    }

    @Test void noRewardsOutsideSelectedPools() {
        for (String path : new String[]{"gameplay/fishing", "gameplay/fishing/fish", "gameplay/fishing/junk",
                "entities/zombie", "blocks/wheat", "gameplay/cat_morning_gift", "spiral_abyss:chests/floor"}) {
            var actual = table();
            assertEquals(0, LootAdjustments.apply(path, actual, policy, true));
            assertEquals(table(), actual);
        }
    }

    @Test void skipExistingTokenAndRepeatRolls() {
        var root = table();
        entries(root).get(2).getAsJsonObject().addProperty("name", RewardPolicy.TOKEN);
        assertEquals(0, LootAdjustments.apply(RewardPolicy.TREASURE, root, policy, true));
        assertEquals(3, entries(root).size());
        root = table();
        root.getAsJsonArray("pools").get(0).getAsJsonObject().addProperty("rolls", 2);
        assertEquals(0, LootAdjustments.apply(RewardPolicy.TREASURE, root, policy, true));
        assertEquals(3, entries(root).size());
    }

    @Test void togglesAndRecalibration() throws IOException {
        var p = change("fishingBooks=true", "fishingBooks=false");
        assertEquals(6, LootAdjustments.apply(RewardPolicy.TREASURE, table(), p, true));
        p = change("baseWeightOverride=0", "baseWeightOverride=9");
        assertEquals(9, LootAdjustments.apply(RewardPolicy.TREASURE, table(), p, true));
        assertEquals(0.005, p.probability(9), 1e-12);
        p = change("tokenWeight=1", "tokenWeight=0");
        assertEquals(0, p.probability(9));
        assertEquals(0, LootAdjustments.apply(RewardPolicy.TREASURE, table(), p, true));
        assertThrows(IOException.class, () -> change("baseTreasureChance=0.05", "baseTreasureChance=NaN"));
    }

    @Test void oneAttemptEvenWhenFirstDrawFails() {
        var window = new RewardWindow<String>();
        assertTrue(window.first(4, "overworld:10"));
        assertFalse(RewardPolicy.wins(0, 0));
        assertFalse(window.first(4, "overworld:10"));
        assertTrue(window.first(4, "nether:10"));
        assertTrue(window.first(5, "overworld:10"));
        assertTrue(RewardPolicy.wins(1, Math.nextDown(1d)));
        assertFalse(RewardPolicy.wins(0.5, 0.5));
    }

    @Test void cropAndMobExclusions() {
        assertTrue(policy.harvest("minecraft:wheat", true, true));
        assertFalse(policy.harvest("minecraft:wheat", false, true));
        assertFalse(policy.harvest("minecraft:wheat", true, false));
        assertFalse(policy.harvest("minecraft:oak_log", true, true));
        assertTrue(policy.monster("minecraft:zombie", "minecraft:overworld", true));
        assertFalse(policy.monster("minecraft:zombie", "spiral_abyss:spiral_abyss", true));
        assertFalse(policy.monster("minecraft:zombie", "minecraft:overworld", false));
        assertFalse(policy.monster("minecraft:cow", "minecraft:overworld", true));
    }

    @Test void compareEqualTrialCountsWithSeededDraws() {
        int n = 1_000_000, crops = 0, mobs = 0, fish = 0;
        Random rng = new Random(12001);
        double p = policy.probability(7);
        for (int i = 0; i < n; i++) {
            if (RewardPolicy.wins(p, rng.nextDouble())) crops++;
            if (RewardPolicy.wins(p, rng.nextDouble())) mobs++;
            if (rng.nextDouble() < policy.baseTreasureChance() && rng.nextInt(8) == 0) fish++;
        }
        System.out.printf("n=%d crops=%d mobs=%d fish=%d%n", n, crops, mobs, fish);
        for (int hits : new int[]{crops, mobs, fish}) assertEquals(n * p, hits, 5 * Math.sqrt(n * p * (1 - p)));
    }
}
