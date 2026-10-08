package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class CraftingCapacityTest {
    @Test void invalidMissingAndFilteredTargetsHaveNoCapacity() {
        assertEquals(0, CraftingCapacity.available(false, true, false, 0, 64, 64));
        assertEquals(0, CraftingCapacity.available(true, true, false, 0, 0, 64));
        assertEquals(0, CraftingCapacity.available(true, true, false, 0, -1, 64));
        assertFalse(CraftingCapacity.fits(4, 0, 0));
    }
    @Test void partialBagPlusHotbarFitsTheEntireOutput() {
        int bag = CraftingCapacity.available(true, false, true, 63, 64, 64);
        int hotbar = CraftingCapacity.available(true, true, false, 0, 64, 64);
        assertEquals(1, bag);
        assertTrue(CraftingCapacity.fits(4, bag, hotbar));
        assertFalse(CraftingCapacity.fits(4, bag, 2));
        assertTrue(CraftingCapacity.fits(4, bag, 3));
    }
    @Test void fullTargetsAndInsufficientPartialCapacityRejectWholeCraft() {
        assertEquals(0, CraftingCapacity.available(true, false, true, 64, 64, 64));
        assertEquals(0, CraftingCapacity.available(true, false, true, 70, 64, 64));
        int[] capacity = {1, 1, 1};
        assertFalse(CraftingCapacity.fits(4, capacity));
        assertArrayEquals(new int[]{1, 1, 1}, capacity, "preflight must not mutate destinations");
    }
    @Test void incompatibleNbtAndItemLimitsCannotProvideCapacity() {
        assertEquals(0, CraftingCapacity.available(true, false, false, 1, 64, 64));
        assertEquals(1, CraftingCapacity.available(true, true, false, 0, 64, 1));
        assertEquals(0, CraftingCapacity.available(true, false, true, 1, 64, 1));
        assertEquals(6, CraftingCapacity.available(true, false, true, 10, 16, 64));
        assertEquals(0, CraftingCapacity.available(true, true, false, 0, 64, 0));
    }
    @Test void capacityAccumulationCannotOverflow() {
        assertTrue(CraftingCapacity.fits(Integer.MAX_VALUE, Integer.MAX_VALUE - 1, Integer.MAX_VALUE));
        assertTrue(CraftingCapacity.fits(Integer.MAX_VALUE, 1, Integer.MAX_VALUE - 1));
        assertFalse(CraftingCapacity.fits(Integer.MAX_VALUE, Integer.MAX_VALUE - 1));
        assertFalse(CraftingCapacity.fits(1, Integer.MIN_VALUE));
        assertTrue(CraftingCapacity.fits(0));
        assertThrows(IllegalArgumentException.class, () -> CraftingCapacity.fits(-1, 64));
        assertThrows(IllegalArgumentException.class, () -> CraftingCapacity.available(true, false, true, -1, 64, 64));
    }
    @Test void productionSlotAndResultRoutingUseThePurePreflight() throws Exception {
        Path source = Path.of("src/main/java/com/bettercontent/betterjournalinventory");
        String slot = Files.readString(source.resolve("JournalBagSlot.java"));
        assertTrue(slot.contains("container.canPlaceItem(getSlotIndex(), stack)"));
        assertTrue(slot.contains("isValidSlot(getSlotIndex())"));
        String container = Files.readString(source.resolve("JournalBagContainer.java"));
        assertTrue(container.contains("Math.max(0, h.getSlotLimit(index))).orElse(0)"));
        assertTrue(container.contains("access().map(a -> a.limit(index, stack)).orElse(0)"));
        String menu = Files.readString(source.resolve("JournalMenu.java"));
        String result = menu.substring(menu.indexOf("if (index == RESULT)"), menu.indexOf("} else if (index >= CRAFT_START"));
        assertTrue(result.indexOf("canFitCraftResult(live)") < result.indexOf("moveToStorage(live)"));
        assertTrue(result.indexOf("moveToStorage(live)") < result.indexOf("slot.onQuickCraft(live, moved)"));
        assertTrue(menu.contains("CraftingCapacity.fits(output.getCount(), capacities)"));
        assertTrue(menu.contains("if (!stack.isEmpty()) moved = this.moveItemStackTo(stack, HOTBAR_START"));
        assertFalse(menu.contains("&& !this.moveItemStackTo(live, HOTBAR_START"), "bag success must not short-circuit hotbar fallback");
    }
}
