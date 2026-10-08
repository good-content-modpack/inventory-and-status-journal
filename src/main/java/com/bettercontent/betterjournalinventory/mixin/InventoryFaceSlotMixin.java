package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.BagFaceBinding;
import com.bettercontent.betterjournalinventory.JournalBagContainer;
import com.bettercontent.betterjournalinventory.PortableStorageAccess;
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
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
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

    @Inject(method = "setChanged", at = @At("HEAD"))
    private void journalFaceChanged(CallbackInfo callback) {
        Inventory inventory = journalFaceInventory();
        if (inventory != null) JournalBagContainer.markChanged(inventory.player, getSlotIndex() - BagFace.MAIN_START);
    }

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void journalFaceMayPlace(ItemStack stack, CallbackInfoReturnable<Boolean> callback) {
        Inventory inventory = journalFaceInventory();
        if (inventory != null) callback.setReturnValue(Boolean.TRUE.equals(
            BagFaceBinding.faceValid(inventory.player, getSlotIndex(), stack)));
    }

    @Inject(method = "getMaxStackSize()I", at = @At("HEAD"), cancellable = true)
    private void journalFaceLimit(CallbackInfoReturnable<Integer> callback) {
        Inventory inventory = journalFaceInventory();
        if (inventory != null) callback.setReturnValue(JournalBagContainer.handler(inventory.player)
            .filter(h -> getSlotIndex() - BagFace.MAIN_START < h.getSlots())
            .map(h -> h.getSlotLimit(getSlotIndex() - BagFace.MAIN_START)).orElse(0));
    }

    @Inject(method = "getMaxStackSize(Lnet/minecraft/world/item/ItemStack;)I", at = @At("HEAD"), cancellable = true)
    private void journalFaceItemLimit(ItemStack stack, CallbackInfoReturnable<Integer> callback) {
        Inventory inventory = journalFaceInventory();
        if (inventory != null) callback.setReturnValue(PortableStorageAccess.resolve(inventory.player, PortableStorageAccess.binding(inventory.player))
            .map(a -> a.limit(getSlotIndex() - BagFace.MAIN_START, stack)).orElse(0));
    }

    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void journalFaceCursorExtract(int amount, CallbackInfoReturnable<ItemStack> callback) {
        Inventory inventory = journalFaceInventory();
        if (inventory != null) {
            int index = getSlotIndex() - BagFace.MAIN_START;
            ItemStack stack = JournalBagContainer.read(inventory.player, index);
            callback.setReturnValue(JournalBagContainer.extract(inventory.player, index, Math.min(amount, stack.getMaxStackSize())));
        }
    }

    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
    private void journalFaceActive(CallbackInfoReturnable<Boolean> callback) {
        Inventory inventory = journalFaceInventory();
        if (inventory != null) callback.setReturnValue(PortableStorageAccess.resolve(inventory.player, PortableStorageAccess.binding(inventory.player))
            .map(a -> getSlotIndex() - BagFace.MAIN_START < a.capacity()).orElse(false));
    }
}
