package com.bettercontent.betterjournalinventory.core;

import java.util.List;
import java.util.Objects;

/** Short-lived pre-action identity/count observations for reveal only, never an authoritative cache. */
public final class StorageIntent {
    public record Item(String identity, int count) {
        public Item { if (identity == null || count < 0) throw new IllegalArgumentException("invalid intent observation"); }
    }
    private Object binding;
    private List<Item> before = List.of();
    private int ticks;
    public void begin(Object binding, List<Item> before, int lifetimeTicks) {
        if (lifetimeTicks < 1) throw new IllegalArgumentException("intent must be bounded");
        this.binding = binding;
        this.before = List.copyOf(before);
        ticks = lifetimeTicks;
    }
    public boolean pending() { return ticks > 0; }
    public void tick() { if (ticks > 0 && --ticks == 0) clear(); }
    public void clear() { binding = null; before = List.of(); ticks = 0; }
    /** Keep waiting through non-positive packets; consume on first positive slot diff or expiry. */
    public int firstPositive(Object binding, List<Item> current) {
        if (!pending()) return -1;
        if (!Objects.equals(this.binding, binding) || before.size() != current.size()) { clear(); return -1; }
        for (int index = 0; index < current.size(); index++) {
            Item old = before.get(index), now = current.get(index);
            if (now.count > 0 && (!now.identity.equals(old.identity) || now.count > old.count)) {
                clear();
                return index;
            }
        }
        return -1;
    }
}
