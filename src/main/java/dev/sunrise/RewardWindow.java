package dev.sunrise;

import java.util.HashSet;
import java.util.Set;

/** Claim an action before sampling, so a failed roll cannot be retried by another hook. */
final class RewardWindow<K> {
    private long tick;
    private final Set<K> seen = new HashSet<>();

    boolean first(long now, K key) {
        if (now != tick) {
            tick = now;
            seen.clear();
        }
        return seen.add(key);
    }
}
