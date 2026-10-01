package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.JournalBackpackMenuAccess;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public abstract class MenuCraftingChangeMixin {
    @Inject(method = "slotsChanged", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$craftingChanged(Container container, CallbackInfo ci) {
        if ((Object) this instanceof JournalBackpackMenuAccess access
            && access.betterjournalinventory$craftingChanged(container)) ci.cancel();
    }
}
