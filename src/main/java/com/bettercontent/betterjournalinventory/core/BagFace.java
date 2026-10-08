package com.bettercontent.betterjournalinventory.core;

/**
 * The single storage-face model: the equipped backpack is the player's main
 * inventory. Vanilla addresses the player inventory as indices 0-8 (hotbar)
 * and 9-35 (main); the main face maps onto bag slots 0-26, and the full bag
 * (up to {@link #BAG_SLOTS}) is reachable through virtual indices for vanilla
 * gather/consume paths (recipe book) and through the journal menu's bag block.
 *
 * <p>Pure logic, unit tested without Minecraft classes.
 */
public final class BagFace {
    public static final int HOTBAR = 9;
    /** The vanilla main face: inventory indices 9-35. */
    public static final int MAIN_START = 9;
    public static final int MAIN_END = 36;
    /** Bag slots visible through the vanilla main face. */
    public static final int WINDOW = 27;
    /** Fixed journal bag block: tiered capacity, capped, never scrolling. */
    public static final int BAG_SLOTS = 72;
    /** Virtual indices address the full bag from vanilla Inventory consumers. */
    public static final int VIRTUAL_BASE = 1000;

    private BagFace() {}

    /** Minimal mutable stack surface so routing is testable without Minecraft. */
    public interface ItemStackView {
        boolean isEmpty();
        int count();
        void setCount(int count);
        boolean sameAs(ItemStackView other);
        int maxStackSize();
        ItemStackView copy();
    }

    /** The two storage faces: hotbar and live bag storage. */
    public interface Face {
        ItemStackView hotbar(int hotbarIndex);
        void hotbarSet(int hotbarIndex, ItemStackView stack);
        int capacity();
        ItemStackView bag(int bagIndex);
        void bagSet(int bagIndex, ItemStackView stack);
        boolean bagMayPlace(int bagIndex, ItemStackView stack);
        int bagLimit(int bagIndex);
    }

    // ---- index math ----

    public static boolean isMainFace(int inventoryIndex) {
        return inventoryIndex >= MAIN_START && inventoryIndex < MAIN_END;
    }

    public static boolean isVirtual(int index) {
        return index >= VIRTUAL_BASE && index < VIRTUAL_BASE + BAG_SLOTS;
    }

    /** Bag slot behind an inventory index (main face or virtual), or -1. */
    public static int bagSlotOf(int inventoryIndex) {
        if (isVirtual(inventoryIndex)) return inventoryIndex - VIRTUAL_BASE;
        if (isMainFace(inventoryIndex)) return inventoryIndex - MAIN_START;
        return -1;
    }

    public static int virtualOf(int bagIndex) {
        if (bagIndex < 0 || bagIndex >= BAG_SLOTS) throw new IllegalArgumentException("bag index outside exposed capacity: " + bagIndex);
        return VIRTUAL_BASE + bagIndex;
    }

    public static int cappedCapacity(int physicalCapacity) {
        return Math.max(0, Math.min(physicalCapacity, BAG_SLOTS));
    }

    // ---- routing ----

    /**
     * Player pickup order: merge into hotbar, merge into the bag, empty hotbar
     * slot, empty bag slot; the remainder returns to the caller (the world).
     */
    public static ItemStackView pickup(Face face, ItemStackView stack) {
        ItemStackView remainder = stack.copy();
        int capacity = cappedCapacity(face.capacity());
        for (int i = 0; i < HOTBAR && !remainder.isEmpty(); i++) remainder = mergeInto(face, false, i, remainder);
        for (int b = 0; b < capacity && !remainder.isEmpty(); b++) remainder = mergeInto(face, true, b, remainder);
        for (int i = 0; i < HOTBAR && !remainder.isEmpty(); i++)
            if (face.hotbar(i).isEmpty()) remainder = placeInto(face, false, i, remainder);
        for (int b = 0; b < capacity && !remainder.isEmpty(); b++)
            if (face.bag(b).isEmpty() && face.bagMayPlace(b, remainder)) remainder = placeInto(face, true, b, remainder);
        return remainder;
    }

    private static ItemStackView mergeInto(Face face, boolean bag, int i, ItemStackView remainder) {
        ItemStackView slot = bag ? face.bag(i) : face.hotbar(i);
        if (slot.isEmpty() || !slot.sameAs(remainder)) return remainder;
        if (bag && !face.bagMayPlace(i, remainder)) return remainder;
        int limit = bag ? face.bagLimit(i) : Math.min(Math.min(slot.maxStackSize(), remainder.maxStackSize()), 64);
        int moved = Math.min(limit - slot.count(), remainder.count());
        if (moved <= 0) return remainder;
        slot.setCount(slot.count() + moved);
        remainder.setCount(remainder.count() - moved);
        return remainder;
    }

    private static ItemStackView placeInto(Face face, boolean bag, int i, ItemStackView remainder) {
        int limit = bag ? face.bagLimit(i) : Math.min(remainder.maxStackSize(), 64);
        int moved = Math.min(limit, remainder.count());
        if (moved <= 0) return remainder;
        ItemStackView placed = remainder.copy();
        placed.setCount(moved);
        if (bag) face.bagSet(i, placed); else face.hotbarSet(i, placed);
        remainder.setCount(remainder.count() - moved);
        return remainder;
    }
}
