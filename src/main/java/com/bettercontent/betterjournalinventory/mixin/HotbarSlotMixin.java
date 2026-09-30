package com.bettercontent.betterjournalinventory.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slot.class)
public abstract class HotbarSlotMixin {
    @Shadow public net.minecraft.world.Container container;
    @Shadow public int index;

    private boolean betterjournalinventory$storageSlot() {
        return container instanceof Inventory && index >= 9 && index < 36;
    }

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$blockPlacement(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (betterjournalinventory$storageSlot()) result.setReturnValue(false);
    }

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$blockPickup(Player player, CallbackInfoReturnable<Boolean> result) {
        if (betterjournalinventory$storageSlot()) result.setReturnValue(false);
    }

    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$hideStorage(CallbackInfoReturnable<Boolean> result) {
        if (betterjournalinventory$storageSlot()) result.setReturnValue(false);
    }
}
