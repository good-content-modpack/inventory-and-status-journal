package com.bettercontent.betterjournalinventory;

import dev.emi.emi.api.recipe.EmiCraftingRecipe;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.crafting.RecipeType;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import java.util.ArrayList;
import java.util.List;

/** Four-cell grid metadata for the existing native EMI filler; never fills or transfers items. */
public final class PersonalCraftingMetadata {
    private PersonalCraftingMetadata() { }
    public static boolean selected(AbstractContainerMenu menu) {
        return menu instanceof CombinedMenuAccess access && access.personalCrafting() != null
            && menu instanceof StorageContainerMenuBase<?> storage
            && storage.getOpenOrFirstCraftingContainer(RecipeType.CRAFTING).orElse(null) == access.personalCrafting();
    }
    public static boolean fits(EmiRecipe recipe) {
        if (!(recipe instanceof EmiCraftingRecipe crafting)) return false;
        if (crafting.shapeless) return crafting.getInputs().stream().filter(input -> !input.isEmpty()).count() <= 4;
        return crafting.canFit(2, 2);
    }
    public static List<EmiIngredient> inputs(EmiRecipe recipe) {
        if (!fits(recipe)) throw new IllegalArgumentException("Recipe does not fit personal 2x2 grid");
        EmiCraftingRecipe crafting = (EmiCraftingRecipe) recipe;
        List<EmiIngredient> source = crafting.getInputs();
        List<EmiIngredient> grid = new ArrayList<>(4);
        if (crafting.shapeless) source.stream().filter(input -> !input.isEmpty()).forEach(grid::add);
        else for (int index : new int[]{0, 1, 3, 4}) grid.add(index < source.size() ? source.get(index) : EmiStack.EMPTY);
        while (grid.size() < 4) grid.add(EmiStack.EMPTY);
        return List.copyOf(grid);
    }
}
