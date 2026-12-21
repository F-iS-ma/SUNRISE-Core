package dev.sunrise;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class RulesTest {
    @TempDir Path dir;
    private final RulePolicy on = RulePolicy.DEFAULT;

    @Test void acquisitionAndExchange() {
        assertFalse(on.rejectTransfer(0, 1, 0));
        assertTrue(on.rejectTransfer(0, 2, 0));
        assertTrue(on.rejectTransfer(1, 1, 0));
        assertFalse(on.rejectTransfer(1, 1, 1));
        assertFalse(on.rejectTransfer(1, 0, 1));
    }

    @Test void excessCanBeMovedOrReduced() {
        assertFalse(on.rejectTransfer(3, 1, 1));
        assertFalse(on.rejectTransfer(3, 0, 1));
        assertTrue(on.rejectTransfer(3, 1, 0));
    }

    @Test void onlyVillagers() {
        assertTrue(on.rejectTrade(true));
        assertFalse(on.rejectTrade(false));
    }

    @Test void onlyTableOutput() {
        assertTrue(on.rejectTable("minecraft:enchanting_table"));
        assertFalse(on.rejectTable("other:enchanting_table"));
        assertFalse(on.rejectTable("minecraft:enchanted_book"));
    }

    @Test void backpackBanIsSpecificToCraftingOutput() {
        assertTrue(on.rejectRecipe("backpacked:backpack", true));
        assertFalse(on.rejectRecipe("backpacked:backpack", false));
        assertFalse(on.rejectRecipe("backpacked:unlock_token", true));
        assertFalse(on.rejectRecipe("backpacked:oak_backpack_shelf", true));
        assertFalse(on.rejectRecipe("other:backpack", true));
        assertTrue(on.rejectRecipe("minecraft:enchanting_table", true));
    }

    @Test void previousConfigDefaultsToBlockingCraftsWithoutRewriting() throws IOException {
        Files.createDirectories(dir);
        String previous = "limitBackpacks=false\nblockVillagerTrades=false\nblockEnchantingTables=false";
        Path file = Files.writeString(dir.resolve("rules.properties"), previous);
        assertEquals(new RulePolicy(false, false, false, true), Config.rules(dir));
        assertEquals(previous, Files.readString(file));
        Files.writeString(file, previous + "\nblockBackpackCrafting=maybe");
        assertThrows(IOException.class, () -> Config.rules(dir));
    }

    @Test void independentSwitches() throws IOException {
        assertEquals(new RulePolicy(true, true, true, true), Config.rules(dir));
        for (int mask = 0; mask < 16; mask++) {
            boolean bags = (mask & 1) != 0, trades = (mask & 2) != 0, tables = (mask & 4) != 0;
            boolean blockCraft = (mask & 8) != 0;
            Files.writeString(dir.resolve("rules.properties"), "limitBackpacks=" + bags
                + "\nblockVillagerTrades=" + trades + "\nblockEnchantingTables=" + tables
                + "\nblockBackpackCrafting=" + blockCraft);
            RulePolicy policy = Config.rules(dir);
            assertEquals(blockCraft, policy.rejectRecipe("backpacked:backpack", true));
            assertEquals(bags, policy.rejectTransfer(1, 1, 0));
            assertEquals(trades, policy.rejectTrade(true));
            assertEquals(tables, policy.rejectTable("minecraft:enchanting_table"));
        }
    }

    @Test void invalidConfigIsRejectedAsAWhole() throws IOException {
        Config.rules(dir);
        Path file = dir.resolve("rules.properties");
        String original = Files.readString(file);
        for (String invalid : new String[] {original.replace("true", "yes"), original + "\nextra=true",
                original + "\nlimitBackpacks=false", "limitBackpacks=false"}) {
            Files.writeString(file, invalid);
            assertThrows(IOException.class, () -> Config.rules(dir));
        }
    }
}
