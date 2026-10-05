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

/**
 * The vanilla main grid (container indices 9-35 of the player inventory) is
 * inert on every surface: unplaceable, unpickable and never interactive. The
 * check uses the slot's container index, so it is correct on all menus — not
 * only on the player inventory menu.
 */
@Mixin(Slot.class)
public abstract class HotbarSlotMixin {
    @Shadow public net.minecraft.world.Container container;

    private boolean betterjournalinventory$storageSlot() {
        return container instanceof Inventory && ((Slot) (Object) this).getSlotIndex() >= 9
            && ((Slot) (Object) this).getSlotIndex() < 36;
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
