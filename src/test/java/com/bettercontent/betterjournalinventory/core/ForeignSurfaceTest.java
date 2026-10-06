package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ForeignSurfaceTest {
    /** Standard player grid: container indices 0-35 over the player inventory. */
    private static List<int[]> standard() {
        List<int[]> slots = new ArrayList<>();
        for (int i = 0; i < 36; i++) slots.add(new int[]{i, 100 + i});
        return slots;
    }

    @Test
    void standardPlayerGridIsSupported() {
        assertTrue(ForeignSurface.supports("net.minecraft.world.inventory.ChestMenu", standard()));
    }

    @Test
    void duplicatePlayerIndexIsRejected() {
        List<int[]> slots = standard();
        slots.add(new int[]{5, 999});
        assertFalse(ForeignSurface.supports("MysteryMenu", slots));
    }

    @Test
    void missingHotbarIsRejected() {
        List<int[]> slots = standard().subList(9, 36);
        assertFalse(ForeignSurface.supports("MysteryMenu", slots));
    }

    @Test
    void missingMainGridIsRejected() {
        List<int[]> slots = standard().subList(0, 9);
        assertFalse(ForeignSurface.supports("MysteryMenu", slots));
    }

    @Test
    void foreignPlayerIndicesAreRejected() {
        List<int[]> slots = standard();
        slots.add(new int[]{45, 999});
        assertFalse(ForeignSurface.supports("MysteryMenu", slots));
    }

    @Test
    void denylistAlwaysRejects() {
        assertFalse(ForeignSurface.supports("com.example.GhostSlotMenu", standard(), Set.of("GhostSlotMenu")));
    }
}
