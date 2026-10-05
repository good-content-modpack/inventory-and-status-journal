package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.JournalBagContainer;
import com.bettercontent.betterjournalinventory.JournalUi;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The hotbar plus the equipped backpack are the player inventory. The vanilla
 * main grid (slots 9-35) is inert storage that nothing routes to: pickup fills
 * hotbar and then the bag, with overflow returning to the world. Bag-backed
 * virtual indices make the vanilla recipe book gather and consume bag items as
 * first-class inventory contents.
 */
@Mixin(Inventory.class)
public abstract class InventoryJournalMixin {
    /** Virtual {@code Inventory} indices holding the equipped bag, for vanilla gather/consume paths. */
    @Unique private static final int betterjournalinventory$BAG_VIRTUAL_BASE = 1000;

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

    @Unique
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

    // ---- virtual bag indices for vanilla inventory consumers (recipe book) ----

    @Inject(method = "getItem", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$bagGetItem(int slot, CallbackInfoReturnable<ItemStack> result) {
        if (slot < betterjournalinventory$BAG_VIRTUAL_BASE) return;
        result.setReturnValue(JournalBagContainer.read(player, slot - betterjournalinventory$BAG_VIRTUAL_BASE));
    }

    @Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$bagSetItem(int slot, ItemStack stack, CallbackInfo ci) {
        if (slot < betterjournalinventory$BAG_VIRTUAL_BASE) return;
        JournalBagContainer.write(player, slot - betterjournalinventory$BAG_VIRTUAL_BASE, stack);
        ci.cancel();
    }

    @Inject(method = "removeItem(II)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$bagRemoveItem(int slot, int amount, CallbackInfoReturnable<ItemStack> result) {
        if (slot < betterjournalinventory$BAG_VIRTUAL_BASE) return;
        result.setReturnValue(JournalBagContainer.extract(player, slot - betterjournalinventory$BAG_VIRTUAL_BASE, amount));
    }

    @Inject(method = "removeItemNoUpdate", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$bagRemoveItemNoUpdate(int slot, CallbackInfoReturnable<ItemStack> result) {
        if (slot < betterjournalinventory$BAG_VIRTUAL_BASE) return;
        result.setReturnValue(JournalBagContainer.take(player, slot - betterjournalinventory$BAG_VIRTUAL_BASE));
    }

    @Inject(method = "fillStackedContents", at = @At("TAIL"))
    private void betterjournalinventory$accountBag(StackedContents contents, CallbackInfo ci) {
        InventoryHandler handler = JournalBagContainer.handler(player).orElse(null);
        if (handler == null) return;
        for (int i = 0; i < handler.getSlots(); i++) contents.accountStack(handler.getStackInSlot(i));
    }

    @Inject(method = "findSlotMatchingUnusedItem", at = @At("RETURN"), cancellable = true)
    private void betterjournalinventory$findInBag(ItemStack stack, CallbackInfoReturnable<Integer> result) {
        if (result.getReturnValue() != -1 || stack.isEmpty()) return;
        InventoryHandler handler = JournalBagContainer.handler(player).orElse(null);
        if (handler == null) return;
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack stored = handler.getStackInSlot(i);
            if (!stored.isEmpty() && ItemStack.isSameItemSameTags(stored, stack)) {
                result.setReturnValue(betterjournalinventory$BAG_VIRTUAL_BASE + i);
                return;
            }
        }
    }
}
