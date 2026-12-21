package dev.sunrise;

import com.google.gson.*;

/** Edits fresh server data, before Forge deserializes it. No result rerolls. */
final class LootAdjustments {
    private LootAdjustments() {}

    // Return the non-token baseline only when we installed a single competing entry.
    static int apply(String id, JsonObject table, RewardPolicy policy, boolean available) {
        boolean treasure = id.equals(RewardPolicy.TREASURE);
        String path = id.substring(id.indexOf(':') + 1);
        boolean structure = path.startsWith("chests/") || path.startsWith("archaeology/");
        if (!treasure && (!structure || id.startsWith("spiral_abyss:"))) return 0;
        if (!table.has("pools") || !table.get("pools").isJsonArray()) return 0;
        JsonArray pools = table.getAsJsonArray("pools");
        if (treasure ? policy.fishingBooks() : policy.structureBooks()) {
            for (JsonElement pool : pools) {
                adjustBooks(pool.getAsJsonObject().getAsJsonArray("entries"), policy.bookMultiplier());
            }
        }
        if (!treasure || !available || !policy.tokens() || policy.tokenWeight() == 0 || pools.size() != 1) return 0;

        JsonObject pool = pools.get(0).getAsJsonObject();
        if (!fixed(pool, "rolls", 1) || !fixed(pool, "bonus_rolls", 0)) return 0;
        JsonArray entries = pool.getAsJsonArray("entries");
        if (entries == null || entries.size() == 0 || containsToken(entries)) return 0;
        long sum = 0;
        for (JsonElement element : entries) {
            JsonObject entry = element.getAsJsonObject();
            sum += Math.max(0, entry.has("weight") ? entry.get("weight").getAsInt() : 1);
        }
        if (sum <= 0 || sum + policy.tokenWeight() > Integer.MAX_VALUE) return 0;
        JsonObject token = new JsonObject();
        token.addProperty("type", "minecraft:item");
        token.addProperty("name", RewardPolicy.TOKEN);
        token.addProperty("weight", policy.tokenWeight());
        if (policy.tokenCount() != 1) {
            JsonObject count = new JsonObject();
            count.addProperty("function", "minecraft:set_count");
            count.addProperty("count", policy.tokenCount());
            JsonArray functions = new JsonArray();
            functions.add(count);
            token.add("functions", functions);
        }
        entries.add(token);
        return policy.baseWeightOverride() > 0 ? policy.baseWeightOverride() : (int) sum;
    }

    private static boolean fixed(JsonObject pool, String key, int value) {
        JsonElement n = pool.get(key);
        if (n == null) return value == 0;
        if (n.isJsonObject() && "minecraft:constant".equals(text(n.getAsJsonObject(), "type")))
            n = n.getAsJsonObject().get("value");
        return n != null && n.isJsonPrimitive() && n.getAsDouble() == value;
    }

    private static boolean containsToken(JsonArray entries) {
        for (JsonElement element : entries) {
            JsonObject entry = element.getAsJsonObject();
            if (RewardPolicy.TOKEN.equals(text(entry, "name"))) return true;
            if (entry.has("children") && containsToken(entry.getAsJsonArray("children"))) return true;
        }
        return false;
    }

    private static void adjustBooks(JsonArray entries, int multiplier) {
        if (entries == null || multiplier == 1) return;
        for (JsonElement element : entries) {
            JsonObject entry = element.getAsJsonObject();
            if (entry.has("children")) adjustBooks(entry.getAsJsonArray("children"), multiplier);
            if (!vanilla(entry, "type", "item")) continue;
            if (!vanilla(entry, "name", "enchanted_book")
                    && !(vanilla(entry, "name", "book") && enchanted(entry))) continue;
            int weight = entry.has("weight") ? entry.get("weight").getAsInt() : 1;
            if (weight > 0 && weight <= Integer.MAX_VALUE / multiplier)
                entry.addProperty("weight", weight * multiplier);
        }
    }

    private static boolean enchanted(JsonObject entry) {
        if (!entry.has("functions") || !entry.get("functions").isJsonArray()) return false;
        for (JsonElement element : entry.getAsJsonArray("functions")) {
            if (!element.isJsonObject()) continue;
            JsonObject fn = element.getAsJsonObject();
            if (vanilla(fn, "function", "enchant_randomly") || vanilla(fn, "function", "enchant_with_levels")
                    || vanilla(fn, "function", "set_enchantments")) return true;
        }
        return false;
    }

    private static boolean vanilla(JsonObject object, String key, String name) {
        String value = text(object, key);
        return value.equals(name) || value.equals("minecraft:" + name);
    }

    private static String text(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }
}
