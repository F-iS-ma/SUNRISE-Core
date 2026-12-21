package dev.sunrise;

/** All decisions use server-side state before the operation. */
record RulePolicy(boolean limitBackpacks, boolean blockVillagerTrades, boolean blockEnchantingTables,
                  boolean blockBackpackCrafting) {
    static final RulePolicy DEFAULT = new RulePolicy(true, true, true, true);
    static final String BACKPACK = "backpacked:backpack";
    static final String TABLE = "minecraft:enchanting_table";

    boolean rejectTransfer(int owned, int incoming, int outgoing) {
        // Existing excess may be moved or reduced. Never delete it to enforce the limit.
        return limitBackpacks && incoming > outgoing && owned + incoming - outgoing > 1;
    }

    boolean rejectTrade(boolean villager) {
        return blockVillagerTrades && villager;
    }

    boolean rejectRecipe(String output, boolean crafting) {
        return rejectTable(output) || (crafting && blockBackpackCrafting && BACKPACK.equals(output));
    }

    boolean rejectTable(String id) {
        return blockEnchantingTables && TABLE.equals(id);
    }
}
