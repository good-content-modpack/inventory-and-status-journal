package com.bettercontent.betterjournalinventory.core;

/**
 * The single storage-face model: the equipped backpack is the player's main
 * inventory. Vanilla addresses the player inventory as indices 0-8 (hotbar)
 * and 9-35 (main); the main face maps onto bag slots 0-26, and the full bag
 * uses its complete native capacity. Recipe-only virtual indices reach beyond
 * the first window; general free/merge/picker APIs must not emit virtual indices.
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
    /** Legacy layout baseline only, never an authoritative native capacity. */
    public static final int BAG_SLOTS = 72;
    /** Virtual indices are confined to recipe gather/consume, not general inventory indices. */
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
        default int bagLimit(int bagIndex, ItemStackView stack) { return bagLimit(bagIndex); }
    }

    // ---- index math ----

    public static boolean isMainFace(int inventoryIndex) {
        return inventoryIndex >= MAIN_START && inventoryIndex < MAIN_END;
    }

    public static boolean isVirtual(int index) { return index >= VIRTUAL_BASE; }
    public static boolean isVirtual(int index, int capacity) {
        return index >= VIRTUAL_BASE && (long)index - VIRTUAL_BASE < Math.max(0, capacity);
    }

    /** Bag slot behind an inventory index (main face or virtual), or -1. */
    public static int bagSlotOf(int inventoryIndex) {
        if (isVirtual(inventoryIndex)) return inventoryIndex - VIRTUAL_BASE;
        if (isMainFace(inventoryIndex)) return inventoryIndex - MAIN_START;
        return -1;
    }

    public static int virtualOf(int bagIndex) {
        if (bagIndex < 0 || bagIndex > Integer.MAX_VALUE - VIRTUAL_BASE) throw new IllegalArgumentException("invalid virtual bag index");
        return VIRTUAL_BASE + bagIndex;
    }
    public static int virtualOf(int bagIndex, int capacity) {
        if (bagIndex < 0 || bagIndex >= capacity) throw new IllegalArgumentException("bag index outside native capacity");
        return virtualOf(bagIndex);
    }
    public static int bagSlotOf(int index, int capacity) {
        if (isMainFace(index)) return index - MAIN_START;
        return isVirtual(index, capacity) ? index - VIRTUAL_BASE : -1;
    }

    public static int cappedCapacity(int physicalCapacity) { return Math.max(0, physicalCapacity); }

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
        int limit = bag ? face.bagLimit(i, remainder) : Math.min(Math.min(slot.maxStackSize(), remainder.maxStackSize()), 64);
        int moved = Math.min(limit - slot.count(), remainder.count());
        if (moved <= 0) return remainder;
        ItemStackView merged = slot.copy();
        merged.setCount(slot.count() + moved);
        if (bag) face.bagSet(i, merged); else face.hotbarSet(i, merged);
        remainder.setCount(remainder.count() - moved);
        return remainder;
    }

    private static ItemStackView placeInto(Face face, boolean bag, int i, ItemStackView remainder) {
        int limit = bag ? face.bagLimit(i, remainder) : Math.min(remainder.maxStackSize(), 64);
        int moved = Math.min(limit, remainder.count());
        if (moved <= 0) return remainder;
        ItemStackView placed = remainder.copy();
        placed.setCount(moved);
        if (bag) face.bagSet(i, placed); else face.hotbarSet(i, placed);
        remainder.setCount(remainder.count() - moved);
        return remainder;
    }
}
