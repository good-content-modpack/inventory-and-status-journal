package com.bettercontent.journaltestsupport;

import java.util.Map;
import java.util.TreeMap;

/** Pure accounting oracle. Keys include complete canonical stack NBT; locations must be unique. */
public final class ContractLedger {
    private final Map<String, Long> totals = new TreeMap<>();
    private final java.util.Set<String> locations = new java.util.HashSet<>();
    public void add(String location, String stackKey, long count) {
        if (!locations.add(location)) throw new IllegalArgumentException("duplicate physical location: " + location);
        if (count < 0) throw new IllegalArgumentException("negative stack count");
        if (count > 0) totals.merge(stackKey, count, Math::addExact);
    }
    public Map<String, Long> totals() { return Map.copyOf(totals); }
    public static Map<String, Long> apply(Map<String, Long> before, Map<String, Long> delta) {
        var expected = new TreeMap<>(before);
        delta.forEach((key, count) -> expected.merge(key, count, Math::addExact));
        if (expected.values().stream().anyMatch(value -> value < 0)) throw new IllegalArgumentException("recipe consumes unavailable items");
        expected.values().removeIf(value -> value == 0);
        return Map.copyOf(expected);
    }
    public static boolean matches(Map<String, Long> before, Map<String, Long> after, Map<String, Long> delta) {
        return apply(before, delta).equals(after);
    }
}
