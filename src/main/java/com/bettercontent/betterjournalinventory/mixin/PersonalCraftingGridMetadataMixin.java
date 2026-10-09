package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.PersonalCraftingMetadata;
import com.bettercontent.betterjournalinventory.PersonalRecipeGrid;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.crafting.RecipeType;
import net.p3pp3rf1y.sophisticatedcore.compat.recipeviewers.emi.EmiGridMenuInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Adapt native Core's filler argument, leaving EMI's guarded internal filler entirely untouched. */
@Mixin(value = EmiGridMenuInfo.class, remap = false)
public abstract class PersonalCraftingGridMetadataMixin {
    @Shadow @Final private RecipeType<?> recipeType;
    @ModifyArg(method = "craft", at = @At(value = "INVOKE", target = "Ldev/emi/emi/registry/EmiRecipeFiller;getStacks(Ldev/emi/emi/api/recipe/handler/StandardRecipeHandler;Ldev/emi/emi/api/recipe/EmiRecipe;Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;I)Ljava/util/List;"), index = 1, require = 1)
    private EmiRecipe personalInputs(StandardRecipeHandler<?> handler, EmiRecipe recipe, AbstractContainerScreen<?> screen, int amount) {
        if (recipeType == RecipeType.CRAFTING && PersonalCraftingMetadata.selected(screen.getMenu()) && PersonalCraftingMetadata.fits(recipe))
            return new PersonalRecipeGrid(recipe, PersonalCraftingMetadata.inputs(recipe));
        return recipe;
    }
}
