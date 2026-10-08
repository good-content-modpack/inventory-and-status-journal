package com.bettercontent.betterjournalinventory.mixin;

import dev.emi.emi.registry.EmiRecipeFiller;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=EmiRecipeFiller.class,remap=false)
public abstract class StorageEmiIntentMixin {
    @Inject(method="performFill",at=@At("HEAD"),remap=false)
    private static void betterjournalinventory$intent(EmiRecipe recipe,AbstractContainerScreen<?> screen,
            EmiCraftContext.Type type,EmiCraftContext.Destination destination,int amount,CallbackInfoReturnable<Boolean> callback) {
        com.bettercontent.betterjournalinventory.StorageClientNetwork.noteIntent(screen.getMenu().containerId);
    }
}
