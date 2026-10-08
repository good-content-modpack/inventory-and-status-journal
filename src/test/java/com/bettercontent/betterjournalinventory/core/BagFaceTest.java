package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BagFaceTest {
    /** Minimal mutable stack: an item key plus a count. */
    static final class Stack implements BagFace.ItemStackView {
        String item;
        int count;
        int max;
        Stack(String item, int count, int max) { this.item = item; this.count = count; this.max = max; }
        @Override public boolean isEmpty() { return count <= 0; }
        @Override public int count() { return count; }
        @Override public void setCount(int count) { this.count = count; }
        @Override public boolean sameAs(BagFace.ItemStackView other) { return item.equals(((Stack) other).item); }
        @Override public int maxStackSize() { return max; }
        @Override public BagFace.ItemStackView copy() { return new Stack(item, count, max); }
    }

    static final class Face implements BagFace.Face {
        final Stack[] hotbar = new Stack[9];
        final List<Stack> bag = new ArrayList<>();
        final List<Boolean> mayPlace = new ArrayList<>();
        final List<Integer> limits = new ArrayList<>();
        Face(int bagSlots) {
            for (int i = 0; i < 9; i++) hotbar[i] = new Stack("", 0, 64);
            for (int i = 0; i < bagSlots; i++) { bag.add(new Stack("", 0, 64)); mayPlace.add(true); limits.add(64); }
        }
        @Override public BagFace.ItemStackView hotbar(int i) { return hotbar[i]; }
        @Override public void hotbarSet(int i, BagFace.ItemStackView stack) {
            Stack s = (Stack) stack;
            hotbar[i] = new Stack(s.item, s.count, s.max);
        }
        @Override public int capacity() { return bag.size(); }
        @Override public BagFace.ItemStackView bag(int b) { return bag.get(b); }
        @Override public void bagSet(int b, BagFace.ItemStackView stack) {
            Stack s = (Stack) stack;
            bag.set(b, new Stack(s.item, s.count, s.max));
        }
        @Override public boolean bagMayPlace(int b, BagFace.ItemStackView stack) { return mayPlace.get(b); }
        @Override public int bagLimit(int b) { return limits.get(b); }
    }

    @Test
    void indexMathMapsFaceAndVirtualIndices() {
        assertEquals(0, BagFace.bagSlotOf(9));
        assertEquals(26, BagFace.bagSlotOf(35));
        assertEquals(5, BagFace.bagSlotOf(BagFace.virtualOf(5)));
        assertEquals(-1, BagFace.bagSlotOf(8));
        assertEquals(-1, BagFace.bagSlotOf(36));
        assertTrue(BagFace.isMainFace(20) && !BagFace.isMainFace(36));
    }

    @Test
    void virtualAndPickupViewsUseNativeCapacityWithoutEscapingItsBounds() {
        assertEquals(107, BagFace.bagSlotOf(BagFace.VIRTUAL_BASE + 107, 108));
        assertEquals(-1, BagFace.bagSlotOf(BagFace.VIRTUAL_BASE + 108, 108));
        assertEquals(-1, BagFace.bagSlotOf(Integer.MAX_VALUE, 108));
        assertThrows(IllegalArgumentException.class, () -> BagFace.virtualOf(108, 108));
        assertThrows(IllegalArgumentException.class, () -> BagFace.virtualOf(-1, 108));
        assertEquals(144, BagFace.cappedCapacity(144));
        assertEquals(0, BagFace.cappedCapacity(-1));
        Face face = new Face(108);
        for (int i=0;i<9;i++) face.hotbar[i]=new Stack("stone",64,64);
        for (int i=0;i<107;i++) face.bag.set(i,new Stack("stone",64,64));
        assertEquals(0, BagFace.pickup(face,new Stack("torch",1,64)).count());
        assertEquals(1, face.bag.get(107).count);
    }

    @Test
    void gatherAdapterUsesFullFacadeAndNativeSlotsValidateBackingStorage() throws Exception {
        String adapter=java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/bettercontent/betterjournalinventory/BagFaceBinding.java"));
        assertTrue(adapter.contains("b < a.capacity()"));
        assertTrue(adapter.contains("contents.accountStack(a.item(b), a.item(b).getCount())"));
        assertTrue(!adapter.contains("BagFace.cappedCapacity(handler.getSlots())"));
        String slots=java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/bettercontent/betterjournalinventory/mixin/InventoryFaceSlotMixin.java"));
        assertTrue(slots.contains("BagFaceBinding.faceValid"));
        assertTrue(slots.contains("method = \"mayPlace\""));
        assertTrue(slots.contains("method = \"isActive\""));
    }

    @Test
    void pickupMergesHotbarBeforeBag() {
        Face face = new Face(4);
        face.hotbar[3] = new Stack("oak", 10, 64);
        face.bag.set(1, new Stack("oak", 5, 64));
        BagFace.pickup(face, new Stack("oak", 20, 64));
        assertEquals(64 > 30 ? 30 : 64, face.hotbar[3].count);
        assertEquals(5, face.bag.get(1).count);
    }

    @Test
    void pickupMergesBagBeforeUsingEmptySlots() {
        Face face = new Face(4);
        face.bag.set(2, new Stack("stone", 3, 64));
        BagFace.pickup(face, new Stack("stone", 5, 64));
        assertEquals(8, face.bag.get(2).count);
        assertTrue(face.hotbar[0].isEmpty());
        assertTrue(face.bag.get(0).isEmpty());
    }

    @Test
    void pickupUsesEmptyHotbarBeforeEmptyBag() {
        Face face = new Face(4);
        BagFace.pickup(face, new Stack("dirt", 12, 64));
        assertEquals(12, face.hotbar[0].count);
        assertTrue(face.bag.get(0).isEmpty());
    }

    @Test
    void pickupFallsThroughToBagSlots() {
        Face face = new Face(2);
        for (int i = 0; i < 9; i++) face.hotbar[i] = new Stack("cobble", 64, 64);
        BagFace.pickup(face, new Stack("dirt", 30, 64));
        assertEquals(30, face.bag.get(0).count);
    }

    @Test
    void pickupRespectsBagFiltersAndLimits() {
        Face face = new Face(2);
        for (int i = 0; i < 9; i++) face.hotbar[i] = new Stack("x", 64, 64);
        face.mayPlace.set(0, false);
        face.limits.set(1, 16);
        BagFace.ItemStackView remainder = BagFace.pickup(face, new Stack("gold", 20, 64));
        assertTrue(face.bag.get(0).isEmpty());
        assertEquals(16, face.bag.get(1).count);
        assertEquals(4, remainder.count());
    }

    @Test
    void pickupWithoutBagFillsHotbarThenReportsRemainder() {
        Face face = new Face(0);
        BagFace.ItemStackView remainder = BagFace.pickup(face, new Stack("apple", 20, 64));
        assertEquals(20, face.hotbar[0].count);
        assertTrue(remainder.isEmpty());
        Face empty = new Face(0);
        for (int i = 0; i < 9; i++) empty.hotbar[i] = new Stack("x", 64, 64);
        assertEquals(7, BagFace.pickup(empty, new Stack("apple", 7, 64)).count());
    }

    @Test
    void pickupMergesOnlyMatchingStacks() {
        Face face = new Face(2);
        face.hotbar[0] = new Stack("apple", 5, 64);
        face.hotbar[1] = new Stack("pear", 5, 64);
        BagFace.pickup(face, new Stack("apple", 3, 64));
        assertEquals(8, face.hotbar[0].count);
        assertEquals(5, face.hotbar[1].count);
    }
}
