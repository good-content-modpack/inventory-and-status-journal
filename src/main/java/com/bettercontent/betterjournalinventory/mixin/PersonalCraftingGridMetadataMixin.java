package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.PersonalCraftingMetadata;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.registry.EmiRecipeFiller;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import java.util.List;

/** Project EMI's padded recipe display into the native four-cell personal grid, in this menu only. */
@Mixin(value = EmiRecipeFiller.class, remap = false)
public abstract class PersonalCraftingGridMetadataMixin {
    @Redirect(method = "getStacks", at = @At(value = "INVOKE", target = "Ldev/emi/emi/api/recipe/EmiRecipe;getInputs()Ljava/util/List;"), require = 1)
    private static List<EmiIngredient> personalInputs(EmiRecipe recipe, StandardRecipeHandler<?> handler,
            EmiRecipe requested, AbstractContainerScreen<?> screen, int amount) {
        if (PersonalCraftingMetadata.selected(screen.getMenu()) && PersonalCraftingMetadata.fits(recipe))
            return PersonalCraftingMetadata.inputs(recipe);
        return recipe.getInputs();
    }
}
