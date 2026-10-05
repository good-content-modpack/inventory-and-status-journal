package com.bettercontent.betterjournalinventory.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Procedural surface classification: maps every menu slot to a {@link JournalRole}
 * and decides how the journal may treat the menu. Pure logic, unit tested without
 * Minecraft classes.
 */
public final class SurfacePlanner {
    /** Class-name fragments that always deny journal treatment. */
    private static final Set<String> DEFAULT_DENY = Set.of();

    private SurfacePlanner() {}

    public static SurfacePlan plan(String menuClassName, boolean journalSurface, List<SlotRef> slots) {
        return plan(menuClassName, journalSurface, slots, DEFAULT_DENY);
    }

    public static SurfacePlan plan(String menuClassName, boolean journalSurface, List<SlotRef> slots,
                                   Set<String> denylist) {
        for (String denied : denylist) {
            if (menuClassName != null && menuClassName.contains(denied)) {
                return new SurfacePlan(SurfacePlan.Kind.DENYLISTED, Map.of(), List.of(),
                    "denylisted menu " + menuClassName);
            }
        }

        Map<Integer, JournalRole> roles = new HashMap<>();
        Map<Integer, Integer> playerIndices = new HashMap<>();
        boolean hotbar[] = new boolean[9];
        boolean main[] = new boolean[27];
        int mainSeen = 0, hotbarSeen = 0;
        boolean otherPlayerIndex = false;

        for (SlotRef ref : slots) {
            if (ref.hintedRole() != null) {
                roles.put(ref.menuIndex(), ref.hintedRole());
                continue;
            }
            if (ref.playerBacked()) {
                int index = ref.containerIndex();
                if (index >= 0 && index < 9) {
                    if (hotbar[index]) return deny(menuClassName, "duplicate player slot " + index);
                    hotbar[index] = true;
                    hotbarSeen++;
                    roles.put(ref.menuIndex(), JournalRole.HOTBAR);
                } else if (index >= 9 && index < 36) {
                    if (main[index - 9]) return deny(menuClassName, "duplicate player slot " + index);
                    main[index - 9] = true;
                    mainSeen++;
                    roles.put(ref.menuIndex(), JournalRole.MAIN);
                } else if (index >= 36 && index < 40) {
                    roles.put(ref.menuIndex(), JournalRole.ARMOR);
                } else if (index == 40) {
                    roles.put(ref.menuIndex(), JournalRole.OFFHAND);
                } else {
                    otherPlayerIndex = true;
                    roles.put(ref.menuIndex(), JournalRole.OTHER);
                }
                Integer previous = playerIndices.put(index, ref.menuIndex());
                if (previous != null && index < 41) return deny(menuClassName, "duplicate player slot " + index);
            } else if (ref.result()) {
                roles.put(ref.menuIndex(), JournalRole.CRAFT_RESULT);
            } else {
                roles.put(ref.menuIndex(), JournalRole.CONTAINER);
            }
        }

        if (hotbarSeen != 0 && hotbarSeen != 9) return deny(menuClassName, "partial hotbar");
        if (hotbarSeen == 0) return deny(menuClassName, "no hotbar");
        if (mainSeen != 0 && mainSeen != 27) return deny(menuClassName, "partial main grid");
        if (otherPlayerIndex) return deny(menuClassName, "unmapped player slot");

        List<int[]> ranges = new ArrayList<>();
        int start = -1, end = -1;
        for (SlotRef ref : slots) {
            if (roles.get(ref.menuIndex()) != JournalRole.CONTAINER) continue;
            if (start < 0) { start = ref.menuIndex(); end = start + 1; }
            else if (ref.menuIndex() == end) end++;
            else { ranges.add(new int[]{start, end}); start = ref.menuIndex(); end = start + 1; }
        }
        if (start >= 0) ranges.add(new int[]{start, end});

        return new SurfacePlan(journalSurface ? SurfacePlan.Kind.JOURNAL : SurfacePlan.Kind.AUGMENTED,
            roles, ranges, "ok");
    }

    private static SurfacePlan deny(String menuClassName, String reason) {
        return new SurfacePlan(SurfacePlan.Kind.DENYLISTED, Map.of(), List.of(),
            (menuClassName == null ? "menu" : menuClassName) + ": " + reason);
    }

    /** Deterministic slot id list for a role, ascending, for use as move destinations. */
    public static List<Integer> indices(SurfacePlan plan, JournalRole role) {
        TreeSet<Integer> indices = new TreeSet<>();
        for (Map.Entry<Integer, JournalRole> entry : plan.roles().entrySet())
            if (entry.getValue() == role) indices.add(entry.getKey());
        return new ArrayList<>(indices);
    }
}
