package com.bettercontent.betterjournalinventory.presentation;

import com.bettercontent.betterjournalinventory.PersonalRecipeGrid;
import dev.emi.emi.api.recipe.*;
import dev.emi.emi.api.stack.*;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

class PersonalRecipeGridTest {
    private static EmiIngredient cell() {
        return new EmiIngredient() {
            public List<EmiStack> getEmiStacks() { return List.of(); }
            public boolean isEmpty() { return false; }
            public EmiIngredient copy() { return this; }
            public long getAmount() { return 1; }
            public EmiIngredient setAmount(long amount) { return this; }
            public float getChance() { return 1; }
            public EmiIngredient setChance(float chance) { return this; }
            public void render(net.minecraft.client.gui.GuiGraphics g, int x, int y, float delta, int flags) {}
            public List<net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent> getTooltip() { return List.of(); }
        };
    }
    @Test void fourCellMetadataIsImmutableAndOtherRecipePropertiesDelegate() {
        var source = new ArrayList<>(List.of(cell(), cell(), cell(), cell()));
        AtomicBoolean drawn = new AtomicBoolean();
        EmiRecipe original = new EmiRecipe() {
            public EmiRecipeCategory getCategory() { return null; }
            public ResourceLocation getId() { return null; }
            public List<EmiIngredient> getInputs() { return List.of(); }
            public List<EmiStack> getOutputs() { return List.of(); }
            public int getDisplayWidth() { return 37; }
            public int getDisplayHeight() { return 43; }
            public void addWidgets(WidgetHolder widgets) { drawn.set(true); }
            public boolean supportsRecipeTree() { return false; }
            public boolean hideCraftable() { return true; }
            public net.minecraft.world.item.crafting.Recipe<?> getBackingRecipe() { return null; }
        };
        var view = new PersonalRecipeGrid(original, source);
        source.clear();
        assertEquals(4, view.getInputs().size());
        assertThrows(UnsupportedOperationException.class, () -> view.getInputs().clear());
        assertEquals(37, view.getDisplayWidth()); assertEquals(43, view.getDisplayHeight());
        assertSame(original.getOutputs(), view.getOutputs());
        assertFalse(view.supportsRecipeTree()); assertTrue(view.hideCraftable());
        view.addWidgets(null); assertTrue(drawn.get());
        assertNull(view.getBackingRecipe());
    }
    @Test void rejectsNonFourCellMetadata() {
        assertThrows(IllegalArgumentException.class, () -> new PersonalRecipeGrid(null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new PersonalRecipeGrid(null, List.of(cell(), cell(), cell())));
    }
}
