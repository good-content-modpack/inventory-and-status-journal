package com.bettercontent.betterjournalinventory.presentation;

import com.bettercontent.betterjournalinventory.PersonalRecipeGrid;
import dev.emi.emi.api.recipe.*;
import dev.emi.emi.api.stack.*;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

class PersonalRecipeGridTest {
    private static EmiIngredient cell() {
        return (EmiIngredient) Proxy.newProxyInstance(EmiIngredient.class.getClassLoader(), new Class<?>[]{EmiIngredient.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getEmiStacks" -> List.of(); case "isEmpty" -> false; case "getAmount" -> 1L;
                case "getChance" -> 1F; case "toString" -> "test metadata cell";
                case "hashCode" -> System.identityHashCode(proxy); case "equals" -> proxy == args[0];
                default -> null;
            });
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
