package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.BagFaceBinding;
import com.bettercontent.betterjournalinventory.JournalBagContainer;
import com.bettercontent.betterjournalinventory.core.BagFace;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla host player-main slots must obey the same backing-store validity as journal slots. */
@Mixin(Slot.class)
public abstract class InventoryFaceSlotMixin {
    @Shadow @Final public Container container;
    @Shadow(remap = false) public abstract int getSlotIndex();

    @Unique private Inventory journalFaceInventory() {
        return container instanceof Inventory inventory && inventory.player != null
            && BagFace.isMainFace(getSlotIndex()) ? inventory : null;
    }

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void journalFaceMayPlace(ItemStack stack, CallbackInfoReturnable<Boolean> callback) {
        Inventory inventory = journalFaceInventory();
        if (inventory != null) callback.setReturnValue(Boolean.TRUE.equals(
            BagFaceBinding.faceValid(inventory.player, getSlotIndex(), stack)));
    }

    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
    private void journalFaceActive(CallbackInfoReturnable<Boolean> callback) {
        Inventory inventory = journalFaceInventory();
        if (inventory != null) callback.setReturnValue(JournalBagContainer.handler(inventory.player)
            .map(handler -> getSlotIndex() - BagFace.MAIN_START < Math.min(handler.getSlots(), BagFace.BAG_SLOTS))
            .orElse(false));
    }
}
