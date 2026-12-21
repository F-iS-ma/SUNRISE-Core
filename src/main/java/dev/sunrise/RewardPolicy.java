package dev.sunrise;

import java.util.Set;

record RewardPolicy(boolean fishingBooks, boolean structureBooks, int bookMultiplier, boolean tokens,
                    int tokenWeight, int tokenCount, double baseTreasureChance, int baseWeightOverride,
                    Set<String> crops, Set<String> monsters, Set<String> excludedDimensions) {
    static final String TOKEN = "backpacked:unlock_token";
    static final String TREASURE = "minecraft:gameplay/fishing/treasure";

    double conditional(int weight) {
        return !tokens || weight <= 0 || tokenWeight == 0 ? 0 : tokenWeight / ((double) weight + tokenWeight);
    }

    double probability(int weight) {
        return baseTreasureChance * conditional(weight);
    }

    boolean monster(String id, String dimension, boolean playerKill) {
        return playerKill && monsters.contains(id) && !excludedDimensions.contains(dimension);
    }

    boolean harvest(String id, boolean mature, boolean changed) {
        return mature && changed && crops.contains(id);
    }

    static boolean wins(double probability, double draw) {
        return draw < probability;
    }
}
