package com.bettercontent.betterjournalinventory;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import java.util.List;

/** Transient argument metadata for the existing native filler, not a registered recipe or handler.
 * Only input display padding changes. Identity/output/catalysts and rendering remain delegated.
 */
public record PersonalRecipeGrid(EmiRecipe original, List<EmiIngredient> inputs) implements EmiRecipe {
    public PersonalRecipeGrid {
        if (inputs.size() != 4) throw new IllegalArgumentException("Personal recipe metadata requires four cells");
        inputs = List.copyOf(inputs);
    }
    @Override public EmiRecipeCategory getCategory() { return original.getCategory(); }
    @Override public ResourceLocation getId() { return original.getId(); }
    @Override public List<EmiIngredient> getInputs() { return inputs; }
    @Override public List<EmiIngredient> getCatalysts() { return original.getCatalysts(); }
    @Override public List<EmiStack> getOutputs() { return original.getOutputs(); }
    @Override public int getDisplayWidth() { return original.getDisplayWidth(); }
    @Override public int getDisplayHeight() { return original.getDisplayHeight(); }
    @Override public void addWidgets(WidgetHolder widgets) { original.addWidgets(widgets); }
    @Override public boolean supportsRecipeTree() { return original.supportsRecipeTree(); }
    @Override public boolean hideCraftable() { return original.hideCraftable(); }
    @Override public Recipe<?> getBackingRecipe() { return original.getBackingRecipe(); }
}
