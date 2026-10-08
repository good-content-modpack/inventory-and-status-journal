package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** Pins the ingredient-index contract verified from EMI 8081375's native inventory handler. */
class JournalEmiRecipeLayoutTest {
    @Test void shapedCanvasMapsPaddedEmiIndicesToAllFourPhysicalCells() {
        List<Integer> targets = EmiCraftingTargets.forRecipe(List.of(0, 1, 2, 3), false);
        assertEquals(Arrays.asList(0, 1, null, 2, 3, null, null, null, null), targets);
        assertEquals(List.of(0, 1, 2, 3), List.of(targets.get(0), targets.get(1), targets.get(3), targets.get(4)));
        assertEquals(3, targets.get(4), "canvas fourth ingredient cannot be out of bounds or target a missing cell");
    }

    @Test void narrowAndWideShapedRecipesPreserveTheirTwoDimensionalGeometry() {
        List<Integer> targets = EmiCraftingTargets.forRecipe(List.of(0, 1, 2, 3), false);
        assertEquals(List.of(0, 2), List.of(targets.get(0), targets.get(3)), "1x2 stays vertical");
        assertEquals(List.of(0, 1), List.of(targets.get(0), targets.get(1)), "2x1 stays horizontal");
        for (int missing : new int[]{2, 5, 6, 7, 8}) assertNull(targets.get(missing));
    }

    @Test void shapelessUsesFourCompactTargetsAndNeitherLayoutMutatesThePhysicalGrid() {
        List<String> physical = new ArrayList<>(List.of("a", "b", "c", "d"));
        List<String> compact = EmiCraftingTargets.forRecipe(physical, true);
        assertEquals(List.of("a", "b", "c", "d"), compact);
        compact.set(0, "changed");
        assertEquals("a", physical.get(0));
        List<String> padded = EmiCraftingTargets.forRecipe(physical, false);
        assertDoesNotThrow(() -> padded.set(2, null), "nullable hole descriptors must not use List.of");
        assertEquals(List.of("a", "b", "c", "d"), physical);
    }

    @Test void rejectsInvalidPhysicalGridSizes() {
        for (int count : new int[]{0, 1, 3, 5, 9}) {
            List<Integer> grid = new ArrayList<>();
            for (int i = 0; i < count; i++) grid.add(i);
            assertThrows(IllegalArgumentException.class, () -> EmiCraftingTargets.forRecipe(grid, false));
            assertThrows(IllegalArgumentException.class, () -> EmiCraftingTargets.forRecipe(grid, true));
        }
    }

    @Test void productionRecipeAwareOverrideWiresBothLayoutsWithoutReplacingFillTransport() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/JournalEmiPlugin.java"));
        assertTrue(source.contains("EmiCraftingTargets.forRecipe(physicalCraftingSlots(menu), false)"));
        assertTrue(source.contains("public List<Slot> getCraftingSlots(EmiRecipe recipe, JournalMenu menu)"));
        assertTrue(source.contains("recipe instanceof EmiCraftingRecipe crafting && crafting.shapeless"));
        assertTrue(source.contains("EmiCraftingTargets.forRecipe(physicalCraftingSlots(menu), true)"));
        assertTrue(source.contains("return getCraftingSlots(menu)"));
        assertTrue(source.contains("for (int i = JournalMenu.CRAFT_START; i < JournalMenu.HOTBAR_START; i++)"));
        assertTrue(source.contains("slots.add(menu.getSlot(i))"));
        assertTrue(source.contains("StandardRecipeHandler.super.craft(recipe, context)"), "delegate to StandardRecipeHandler's pinned transport after intent capture");
        assertFalse(source.contains("sendFillRecipe"));
        assertFalse(source.contains("clientFill("));
    }
}
