package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.CombinedMenuAccess;
import com.bettercontent.betterjournalinventory.PersonalCraftingMetadata;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.RecipeType;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.compat.recipeviewers.emi.EmiGridMenuInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.List;

/** Retain Sophisticated's handler and transfer protocol; restrict only introduced grid/source metadata. */
@Mixin(value = EmiGridMenuInfo.class, remap = false)
public abstract class PersonalCraftingEmiMixin {
    @Shadow @Final private RecipeType<?> recipeType;
    @Inject(method = "getInputSources(Lnet/p3pp3rf1y/sophisticatedcore/common/gui/StorageContainerMenuBase;)Ljava/util/List;", at = @At("RETURN"), cancellable = true, require = 1)
    private void equipmentNotIngredients(StorageContainerMenuBase<?> menu, CallbackInfoReturnable<List<Slot>> callback) {
        if (menu instanceof CombinedMenuAccess access && access.personalCrafting() != null)
            callback.setReturnValue(callback.getReturnValue().stream().filter(slot -> !access.equipmentSlots().contains(slot)).toList());
    }
    @Inject(method = {"canCraft", "craft"}, at = @At("HEAD"), cancellable = true, require = 2)
    private void rejectOversizePersonalRecipe(EmiRecipe recipe, EmiCraftContext<?> context, CallbackInfoReturnable<Boolean> callback) {
        if (recipeType == RecipeType.CRAFTING && PersonalCraftingMetadata.selected(context.getScreenHandler()) && !PersonalCraftingMetadata.fits(recipe))
            callback.setReturnValue(false);
    }
}
