package com.bettercontent.betterjournalinventory.core;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable classification of one menu surface. A plan is derived purely from
 * slot roles, so client and server always agree on the classification.
 */
public final class SurfacePlan {
    public enum Kind {
        /** The full journal page (player inventory or backpack menu). */
        JOURNAL,
        /** A foreign container screen that receives the journal backpack panel. */
        AUGMENTED,
        /** Kept native with an explicit transfer warning; no journal slots are added. */
        DENYLISTED
    }

    private final Kind kind;
    private final Map<Integer, JournalRole> roles;
    private final List<int[]> containerRanges;
    private final String reason;

    public SurfacePlan(Kind kind, Map<Integer, JournalRole> roles, List<int[]> containerRanges, String reason) {
        this.kind = kind;
        this.roles = Collections.unmodifiableMap(new HashMap<>(roles));
        this.containerRanges = containerRanges;
        this.reason = reason;
    }

    public Kind kind() { return kind; }
    public String reason() { return reason; }
    public List<int[]> containerRanges() { return containerRanges; }
    public Map<Integer, JournalRole> roles() { return roles; }

    public JournalRole role(int menuIndex) {
        return roles.getOrDefault(menuIndex, JournalRole.OTHER);
    }

    public int count(JournalRole role) {
        int count = 0;
        for (JournalRole candidate : roles.values()) if (candidate == role) count++;
        return count;
    }

    public boolean journaled() { return kind == Kind.JOURNAL; }
    public boolean augmented() { return kind == Kind.AUGMENTED || kind == Kind.JOURNAL; }
}
