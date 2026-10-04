package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.JournalUi;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
public abstract class HotbarInventoryMixin {
    @Shadow public NonNullList<ItemStack> items;
    @Shadow public int selected;
    @Shadow public Player player;

    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$hotbarFreeSlot(CallbackInfoReturnable<Integer> result) {
        for (int i = 0; i < 9; i++) if (items.get(i).isEmpty()) { result.setReturnValue(i); return; }
        result.setReturnValue(-1);
    }

    @Inject(method = "getSlotWithRemainingSpace", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$hotbarMerge(ItemStack incoming, CallbackInfoReturnable<Integer> result) {
        if (selected >= 0 && selected < 9 && betterjournalinventory$canMerge(items.get(selected), incoming)) {
            result.setReturnValue(selected); return;
        }
        for (int i = 0; i < 9; i++) if (betterjournalinventory$canMerge(items.get(i), incoming)) {
            result.setReturnValue(i); return;
        }
        result.setReturnValue(-1);
    }

    private static boolean betterjournalinventory$canMerge(ItemStack existing, ItemStack incoming) {
        return !existing.isEmpty() && ItemStack.isSameItemSameTags(existing, incoming)
            && existing.getCount() < Math.min(existing.getMaxStackSize(), 64);
    }

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$rejectMainSlots(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (slot >= 9 && slot < 36) result.setReturnValue(false);
    }

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"), cancellable = true)
    private void betterjournalinventory$backpackOverflow(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (slot >= 0 || stack.isEmpty() || !(player instanceof ServerPlayer serverPlayer)) return;
        int before = stack.getCount();
        ItemStack remainder = JournalUi.insertOverflow(serverPlayer, stack.copy());
        stack.setCount(remainder.getCount());
        if (remainder.getCount() < before) result.setReturnValue(true);
    }
}
