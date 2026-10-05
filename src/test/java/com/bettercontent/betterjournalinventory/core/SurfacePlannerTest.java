package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfacePlannerTest {
    /** InventoryMenu-like: result0, craft 1-4, armor 5-8, main 9-35, hotbar 36-44, offhand 45. */
    private static List<SlotRef> journalSurface() {
        List<SlotRef> slots = new ArrayList<>();
        slots.add(new SlotRef(false, 0, 0, true, null));
        for (int i = 1; i <= 4; i++) slots.add(SlotRef.of(JournalRole.CRAFT_INPUT, i));
        for (int i = 0; i < 4; i++) slots.add(SlotRef.player(39 - i, 5 + i));
        for (int i = 9; i < 36; i++) slots.add(SlotRef.player(i, i));
        for (int i = 0; i < 9; i++) slots.add(SlotRef.player(i, 36 + i));
        slots.add(SlotRef.player(40, 45));
        return slots;
    }

    /** Chest-like: 27 container slots, then player main (inv 9-35) and hotbar (inv 0-8). */
    private static List<SlotRef> chestSurface() {
        List<SlotRef> slots = new ArrayList<>();
        for (int i = 0; i < 27; i++) slots.add(SlotRef.container(i));
        for (int i = 9; i < 36; i++) slots.add(SlotRef.player(i, 27 + (i - 9)));
        for (int i = 0; i < 9; i++) slots.add(SlotRef.player(i, 54 + i));
        return slots;
    }

    @Test
    void journalSurfaceClassifiesWithNativeCraftAndEquipment() {
        SurfacePlan plan = SurfacePlanner.plan("net.minecraft.world.inventory.InventoryMenu", true, journalSurface());
        assertEquals(SurfacePlan.Kind.JOURNAL, plan.kind());
        assertEquals(JournalRole.CRAFT_RESULT, plan.role(0));
        assertEquals(JournalRole.CRAFT_INPUT, plan.role(3));
        assertEquals(JournalRole.ARMOR, plan.role(5));
        assertEquals(JournalRole.MAIN, plan.role(20));
        assertEquals(JournalRole.HOTBAR, plan.role(40));
        assertEquals(JournalRole.OFFHAND, plan.role(45));
        assertTrue(plan.containerRanges().isEmpty());
    }

    @Test
    void chestSurfaceMapsContainerRegionAndPlayerRoles() {
        SurfacePlan plan = SurfacePlanner.plan("net.minecraft.world.inventory.ChestMenu", false, chestSurface());
        assertEquals(SurfacePlan.Kind.AUGMENTED, plan.kind());
        assertEquals(JournalRole.CONTAINER, plan.role(5));
        assertEquals(JournalRole.MAIN, plan.role(30));
        assertEquals(JournalRole.HOTBAR, plan.role(58));
        assertEquals(1, plan.containerRanges().size());
        assertEquals(0, plan.containerRanges().get(0)[0]);
        assertEquals(27, plan.containerRanges().get(0)[1]);
    }

    @Test
    void duplicatePlayerSlotDenies() {
        List<SlotRef> slots = chestSurface();
        slots.add(SlotRef.player(3, 70));
        SurfacePlan plan = SurfacePlanner.plan("MysteryMenu", false, slots);
        assertEquals(SurfacePlan.Kind.DENYLISTED, plan.kind());
        assertTrue(plan.reason().contains("duplicate"));
    }

    @Test
    void missingHotbarDenies() {
        List<SlotRef> slots = new ArrayList<>();
        for (int i = 0; i < 27; i++) slots.add(SlotRef.container(i));
        SurfacePlan plan = SurfacePlanner.plan("MysteryMenu", false, slots);
        assertEquals(SurfacePlan.Kind.DENYLISTED, plan.kind());
    }

    @Test
    void partialMainGridDenies() {
        List<SlotRef> slots = new ArrayList<>();
        for (int i = 0; i < 9; i++) slots.add(SlotRef.player(i, i));
        slots.add(SlotRef.player(9, 20));
        SurfacePlan plan = SurfacePlanner.plan("MysteryMenu", false, slots);
        assertEquals(SurfacePlan.Kind.DENYLISTED, plan.kind());
        assertTrue(plan.reason().contains("partial main grid"));
    }

    @Test
    void classDenylistAlwaysDenies() {
        SurfacePlan plan = SurfacePlanner.plan("com.example.GhostSlotMenu", false, chestSurface(),
            Set.of("GhostSlotMenu"));
        assertEquals(SurfacePlan.Kind.DENYLISTED, plan.kind());
    }

    @Test
    void hintedJournalSlotsKeepExplicitRoles() {
        List<SlotRef> slots = chestSurface();
        slots.add(SlotRef.of(JournalRole.BAG, 63));
        slots.add(SlotRef.of(JournalRole.CURIOS, 64));
        SurfacePlan plan = SurfacePlanner.plan("ChestMenu", false, slots);
        assertEquals(SurfacePlan.Kind.AUGMENTED, plan.kind());
        assertEquals(JournalRole.BAG, plan.role(63));
        assertEquals(JournalRole.CURIOS, plan.role(64));
    }
}
