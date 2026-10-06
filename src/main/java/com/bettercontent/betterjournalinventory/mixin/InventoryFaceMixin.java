package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.JournalBagContainer;
import com.bettercontent.betterjournalinventory.core.BagFace;
import net.minecraft.nbt.ListTag;
import net.minecraft.core.NonNullList;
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

import java.util.Optional;

/**
 * THE storage binding: the equipped backpack is the player's main inventory.
 * Inventory indices 9-35 are a live face over bag slots 0-26, and virtual
 * indices ({@code BagFace.VIRTUAL_BASE + n}) address the full bag for vanilla
 * gather/consume paths such as the recipe book. Pickup fills hotbar, then the
 * bag, then the world. The physical main list stays empty forever (save skips
 * it structurally); legacy contents are drained into the bag on load.
 */
@Mixin(Inventory.class)
public abstract class InventoryFaceMixin {
    @Shadow public NonNullList<ItemStack> items;
    @Shadow public int selected;
    @Shadow public Player player;

    @Unique
    private static final int betterjournalinventory$VIRTUAL = BagFace.VIRTUAL_BASE;

    @Unique
    private Optional<InventoryHandler> betterjournalinventory$bag() {
        return JournalBagContainer.handler(player);
    }

    // ---- index-routed accessors ----

    @Inject(method = "getItem", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceGet(int index, CallbackInfoReturnable<ItemStack> result) {
        int bagIndex = BagFace.bagSlotOf(index);
        if (bagIndex < 0) return;
        InventoryHandler handler = betterjournalinventory$bag().orElse(null);
        result.setReturnValue(handler == null || bagIndex >= handler.getSlots()
            ? ItemStack.EMPTY : handler.getStackInSlot(bagIndex));
    }

    @Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceSet(int index, ItemStack stack, CallbackInfo ci) {
        int bagIndex = BagFace.bagSlotOf(index);
        if (bagIndex < 0) return;
        ci.cancel();
        InventoryHandler handler = betterjournalinventory$bag().orElse(null);
        if (handler != null && bagIndex < handler.getSlots()) handler.setStackInSlot(bagIndex, stack);
        else if (!stack.isEmpty() && !player.level().isClientSide) player.drop(stack, false);
    }

    @Inject(method = "removeItem(II)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceRemove(int index, int amount, CallbackInfoReturnable<ItemStack> result) {
        int bagIndex = BagFace.bagSlotOf(index);
        if (bagIndex < 0) return;
        InventoryHandler handler = betterjournalinventory$bag().orElse(null);
        result.setReturnValue(handler == null || bagIndex >= handler.getSlots()
            ? ItemStack.EMPTY : handler.extractItem(bagIndex, amount, false));
    }

    @Inject(method = "removeItemNoUpdate", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceTake(int index, CallbackInfoReturnable<ItemStack> result) {
        int bagIndex = BagFace.bagSlotOf(index);
        if (bagIndex < 0) return;
        InventoryHandler handler = betterjournalinventory$bag().orElse(null);
        if (handler == null || bagIndex >= handler.getSlots()) {
            result.setReturnValue(ItemStack.EMPTY);
            return;
        }
        ItemStack stack = handler.getStackInSlot(bagIndex);
        if (stack.isEmpty()) {
            result.setReturnValue(ItemStack.EMPTY);
            return;
        }
        handler.setStackInSlot(bagIndex, ItemStack.EMPTY);
        result.setReturnValue(stack);
    }

    @Inject(method = "removeItem(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceRemoveStack(ItemStack stack, CallbackInfo ci) {
        InventoryHandler handler = betterjournalinventory$bag().orElse(null);
        if (handler == null) return;
        ci.cancel();
        for (int i = 0; i < handler.getSlots() && !stack.isEmpty(); i++) {
            ItemStack stored = handler.getStackInSlot(i);
            if (!stored.isEmpty() && ItemStack.isSameItemSameTags(stored, stack)) {
                int moved = Math.min(stored.getCount(), stack.getCount());
                stored.shrink(moved);
                stack.shrink(moved);
                handler.setStackInSlot(i, stored);
            }
        }
    }

    /** Overrides the {@code Container} default so vanilla slots respect bag filters. */
    public boolean canPlaceItem(int index, ItemStack stack) {
        int bagIndex = BagFace.bagSlotOf(index);
        if (bagIndex < 0) return true;
        InventoryHandler handler = betterjournalinventory$bag().orElse(null);
        return handler != null && bagIndex < handler.getSlots() && handler.isItemValid(bagIndex, stack);
    }

    // ---- pickup and free-slot routing ----

    @Inject(method = "add(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$facePickup(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (stack.isEmpty()) {
            result.setReturnValue(false);
            return;
        }
        int before = stack.getCount();
        BagFace.ItemStackView remainder = BagFace.pickup(betterjournalinventory$face(), betterjournalinventory$view(stack));
        stack.setCount(remainder.count());
        result.setReturnValue(remainder.count() < before);
    }

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceAddTo(int index, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (index < 0) {
            result.setReturnValue(false);
            betterjournalinventory$facePickup(stack, result);
            return;
        }
        int bagIndex = BagFace.bagSlotOf(index);
        if (bagIndex < 0) return;
        result.setReturnValue(false);
        if (stack.isEmpty()) return;
        InventoryHandler handler = betterjournalinventory$bag().orElse(null);
        if (handler == null || bagIndex >= handler.getSlots()) return;
        ItemStack stored = handler.getStackInSlot(bagIndex);
        if (stored.isEmpty()) {
            if (!handler.isItemValid(bagIndex, stack)) return;
            handler.setStackInSlot(bagIndex, stack.copy());
            stack.setCount(0);
            result.setReturnValue(true);
        } else if (ItemStack.isSameItemSameTags(stored, stack)) {
            int moved = Math.min(handler.getSlotLimit(bagIndex) - stored.getCount(), stack.getCount());
            if (moved <= 0) return;
            stored.grow(moved);
            stack.shrink(moved);
            handler.setStackInSlot(bagIndex, stored);
            result.setReturnValue(true);
        }
    }

    @Inject(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceReturn(ItemStack stack, boolean trace, CallbackInfo ci) {
        ci.cancel();
        BagFace.ItemStackView remainder = BagFace.pickup(betterjournalinventory$face(), betterjournalinventory$view(stack));
        stack.setCount(remainder.count());
        if (!stack.isEmpty()) player.drop(stack, trace);
    }

    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceFreeSlot(CallbackInfoReturnable<Integer> result) {
        for (int i = 0; i < BagFace.HOTBAR; i++) if (this.items.get(i).isEmpty()) { result.setReturnValue(i); return; }
        InventoryHandler handler = betterjournalinventory$bag().orElse(null);
        if (handler != null)
            for (int b = 0; b < handler.getSlots(); b++) if (handler.getStackInSlot(b).isEmpty()) {
                result.setReturnValue(b < BagFace.WINDOW ? BagFace.MAIN_START + b : BagFace.virtualOf(b));
                return;
            }
        result.setReturnValue(-1);
    }

    @Inject(method = "getSlotWithRemainingSpace", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceMergeSlot(ItemStack incoming, CallbackInfoReturnable<Integer> result) {
        for (int i = 0; i < BagFace.HOTBAR; i++) {
            ItemStack slot = this.items.get(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameTags(slot, incoming)
                && slot.getCount() < Math.min(slot.getMaxStackSize(), 64)) {
                result.setReturnValue(i);
                return;
            }
        }
        InventoryHandler handler = betterjournalinventory$bag().orElse(null);
        if (handler != null)
            for (int b = 0; b < handler.getSlots(); b++) {
                ItemStack slot = handler.getStackInSlot(b);
                if (!slot.isEmpty() && ItemStack.isSameItemSameTags(slot, incoming)
                    && slot.getCount() < Math.min(slot.getMaxStackSize(), handler.getSlotLimit(b))) {
                    result.setReturnValue(b < BagFace.WINDOW ? BagFace.MAIN_START + b : BagFace.virtualOf(b));
                    return;
                }
            }
        result.setReturnValue(-1);
    }

    // ---- recipe book gather/consume over the full bag ----

    @Inject(method = "fillStackedContents", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceGather(StackedContents contents, CallbackInfo ci) {
        ci.cancel();
        for (int i = 0; i < BagFace.HOTBAR; i++) contents.accountStack(this.items.get(i));
        InventoryHandler handler = betterjournalinventory$bag().orElse(null);
        if (handler != null)
            for (int b = 0; b < handler.getSlots(); b++) contents.accountStack(handler.getStackInSlot(b));
    }

    @Inject(method = "findSlotMatchingUnusedItem", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceFind(ItemStack stack, CallbackInfoReturnable<Integer> result) {
        if (stack.isEmpty()) {
            result.setReturnValue(-1);
            return;
        }
        for (int i = 0; i < BagFace.HOTBAR; i++) {
            ItemStack slot = this.items.get(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameTags(slot, stack)) {
                result.setReturnValue(i);
                return;
            }
        }
        InventoryHandler handler = betterjournalinventory$bag().orElse(null);
        if (handler != null)
            for (int b = 0; b < handler.getSlots(); b++) {
                ItemStack slot = handler.getStackInSlot(b);
                if (!slot.isEmpty() && ItemStack.isSameItemSameTags(slot, stack)) {
                    result.setReturnValue(b < BagFace.WINDOW ? BagFace.MAIN_START + b : BagFace.virtualOf(b));
                    return;
                }
            }
        result.setReturnValue(-1);
    }

    // ---- legacy drain: anything restored into the main face moves to the bag ----

    @Inject(method = "load", at = @At("TAIL"))
    private void betterjournalinventory$drainLegacy(ListTag list, CallbackInfo ci) {
        for (int i = BagFace.MAIN_START; i < BagFace.MAIN_END; i++) {
            ItemStack stack = this.items.get(i);
            if (stack.isEmpty()) continue;
            this.items.set(i, ItemStack.EMPTY);
            BagFace.ItemStackView remainder = BagFace.pickup(betterjournalinventory$face(), betterjournalinventory$view(stack));
            if (remainder.count() > 0) {
                stack.setCount(remainder.count());
                player.drop(stack, false);
            }
        }
    }

    // ---- adapters ----

    @Unique
    private ItemStack betterjournalinventory$real(BagFace.ItemStackView view) {
        return ((View) view).stack;
    }

    @Unique
    private BagFace.ItemStackView betterjournalinventory$view(ItemStack stack) {
        return new View(stack);
    }

    @Unique
    private BagFace.Face betterjournalinventory$face() {
        Inventory self = (Inventory) (Object) this;
        return new BagFace.Face() {
            @Override public BagFace.ItemStackView hotbar(int i) { return new View(self.items.get(i)); }
            @Override public void hotbarSet(int i, BagFace.ItemStackView stack) { self.items.set(i, betterjournalinventory$real(stack)); }
            @Override public int capacity() {
                InventoryHandler handler = betterjournalinventory$bag().orElse(null);
                return handler == null ? 0 : Math.min(handler.getSlots(), BagFace.BAG_SLOTS);
            }
            @Override public BagFace.ItemStackView bag(int b) {
                InventoryHandler handler = betterjournalinventory$bag().orElse(null);
                return new View(handler == null ? ItemStack.EMPTY : handler.getStackInSlot(b));
            }
            @Override public void bagSet(int b, BagFace.ItemStackView stack) {
                InventoryHandler handler = betterjournalinventory$bag().orElse(null);
                if (handler != null && b < handler.getSlots()) handler.setStackInSlot(b, betterjournalinventory$real(stack));
            }
            @Override public boolean bagMayPlace(int b, BagFace.ItemStackView stack) {
                InventoryHandler handler = betterjournalinventory$bag().orElse(null);
                return handler != null && b < handler.getSlots() && handler.isItemValid(b, betterjournalinventory$real(stack));
            }
            @Override public int bagLimit(int b) {
                InventoryHandler handler = betterjournalinventory$bag().orElse(null);
                return handler == null || b >= handler.getSlots() ? 64 : handler.getSlotLimit(b);
            }
        };
    }

    /** Mutable view over a live ItemStack for the pure routing logic. */
    @Unique
    private static final class View implements BagFace.ItemStackView {
        final ItemStack stack;
        View(ItemStack stack) { this.stack = stack; }
        @Override public boolean isEmpty() { return stack.isEmpty(); }
        @Override public int count() { return stack.getCount(); }
        @Override public void setCount(int count) { stack.setCount(count); }
        @Override public boolean sameAs(BagFace.ItemStackView other) { return ItemStack.isSameItemSameTags(stack, ((View) other).stack); }
        @Override public int maxStackSize() { return stack.getMaxStackSize(); }
        @Override public BagFace.ItemStackView copy() { return new View(stack.copy()); }
    }
}
