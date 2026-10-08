package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.BagFaceBinding;
import com.bettercontent.betterjournalinventory.PortableStorageAccess;
import com.bettercontent.betterjournalinventory.core.BagFace;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * THE storage binding: the equipped backpack is the player's main inventory.
 * Inventory indices 9-35 are a live face over bag slots 0-26; virtual indices
 * address the full bag for vanilla gather/consume (recipe book). Thin
 * delegation only — all logic lives in {@link BagFaceBinding} and
 * {@link BagFace} (mixin classes may not reference nested mixin-package types).
 */
@Mixin(Inventory.class)
public abstract class InventoryFaceMixin implements net.minecraft.world.Container {
    @Shadow public NonNullList<ItemStack> items;
    @Shadow public Player player;

    @Inject(method = "getItem", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceGet(int index, CallbackInfoReturnable<ItemStack> result) {
        ItemStack stack = BagFaceBinding.faceGet(player, index);
        if (stack != null) result.setReturnValue(stack);
    }

    @Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceSet(int index, ItemStack stack, CallbackInfo ci) {
        if (BagFaceBinding.faceSet(player, index, stack) != null) ci.cancel();
    }

    @Inject(method = "removeItem(II)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceRemove(int index, int amount, CallbackInfoReturnable<ItemStack> result) {
        ItemStack stack = BagFaceBinding.faceExtract(player, index, amount);
        if (stack != null) result.setReturnValue(stack);
    }

    @Inject(method = "removeItemNoUpdate", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceTake(int index, CallbackInfoReturnable<ItemStack> result) {
        ItemStack stack = BagFaceBinding.faceTake(player, index);
        if (stack != null) result.setReturnValue(stack);
    }

    @Inject(method = "removeItem(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"))
    private void betterjournalinventory$faceRemoveStack(ItemStack stack, CallbackInfo ci) {
        // Vanilla removes by object identity, not by consuming equivalent copied stacks.
        BagFaceBinding.faceRemoveStack(player, stack);
    }

    /** Overrides the {@code Container} default so vanilla slots respect bag filters. */
    @Override public boolean canPlaceItem(int index, ItemStack stack) {
        Boolean valid = BagFaceBinding.faceValid(player, index, stack);
        return valid == null || valid;
    }

    @Inject(method = "add(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$facePickup(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        result.setReturnValue(BagFaceBinding.pickup((Inventory) (Object) this, stack));
    }

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceAddTo(int index, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (index < 0) {
            result.setReturnValue(BagFaceBinding.pickup((Inventory) (Object) this, stack));
            return;
        }
        Boolean added = BagFaceBinding.addAt((Inventory) (Object) this, index, stack);
        if (added != null) result.setReturnValue(added);
    }

    @Inject(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceReturn(ItemStack stack, boolean trace, CallbackInfo ci) {
        ci.cancel();
        BagFaceBinding.pickup((Inventory) (Object) this, stack);
        if (!stack.isEmpty()) player.drop(stack, trace);
    }

    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceFreeSlot(CallbackInfoReturnable<Integer> result) {
        result.setReturnValue(BagFaceBinding.freeSlot(player, (Inventory) (Object) this));
    }

    @Inject(method = "getSlotWithRemainingSpace", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceMergeSlot(ItemStack incoming, CallbackInfoReturnable<Integer> result) {
        result.setReturnValue(BagFaceBinding.mergeSlot(player, incoming, (Inventory) (Object) this));
    }

    @Inject(method = "fillStackedContents", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceGather(StackedContents contents, CallbackInfo ci) {
        ci.cancel();
        BagFaceBinding.accountAll(player, contents, (Inventory) (Object) this);
    }

    @Inject(method = "findSlotMatchingUnusedItem", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$faceFind(ItemStack stack, CallbackInfoReturnable<Integer> result) {
        result.setReturnValue(BagFaceBinding.findMatch(player, stack, (Inventory) (Object) this));
    }

    @Inject(method = "findSlotMatchingItem", at = @At("HEAD"), cancellable = true)
    private void journalWindowMatch(ItemStack stack, CallbackInfoReturnable<Integer> callback) {
        if (!player.getAbilities().instabuild) callback.setReturnValue(BagFaceBinding.findWindowMatch(player, stack, (Inventory)(Object)this));
    }
    @Inject(method = "pickSlot", at = @At("HEAD"), cancellable = true)
    private void journalPickSlot(int index, CallbackInfo callback) {
        if (player.getAbilities().instabuild) return;
        callback.cancel(); BagFaceBinding.pickSlot((Inventory)(Object)this, index);
    }
    @Inject(method = "setPickedItem", at = @At("HEAD"), cancellable = true)
    private void journalSetPicked(ItemStack stack, CallbackInfo callback) {
        if (player.getAbilities().instabuild) return;
        callback.cancel(); BagFaceBinding.setPickedItem((Inventory)(Object)this, stack);
    }

    // Container defaults otherwise count only the 27-slot alias window.
    @Override public int countItem(net.minecraft.world.item.Item item) { return BagFaceBinding.count(player, s -> s.is(item)); }
    @Override public boolean hasAnyOf(java.util.Set<net.minecraft.world.item.Item> items) { return hasAnyMatching(s -> items.contains(s.getItem())); }
    @Override public boolean hasAnyMatching(java.util.function.Predicate<ItemStack> predicate) {
        return BagFaceBinding.count(player, s -> !s.isEmpty() && predicate.test(s)) > 0;
    }

    @Inject(method = "contains(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void journalContains(ItemStack stack, CallbackInfoReturnable<Boolean> callback) {
        callback.setReturnValue(BagFaceBinding.count(player, s -> !s.isEmpty() && ItemStack.isSameItemSameTags(s, stack)) > 0);
    }
    @Inject(method = "contains(Lnet/minecraft/tags/TagKey;)Z", at = @At("HEAD"), cancellable = true)
    private void journalContainsTag(net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag, CallbackInfoReturnable<Boolean> callback) {
        callback.setReturnValue(BagFaceBinding.count(player, s -> !s.isEmpty() && s.is(tag)) > 0);
    }
    @Inject(method = "isEmpty", at = @At("HEAD"), cancellable = true)
    private void journalEmpty(CallbackInfoReturnable<Boolean> callback) {
        callback.setReturnValue(BagFaceBinding.count(player, s -> !s.isEmpty()) == 0);
    }
    @Inject(method = "clearOrCountMatchingItems", at = @At("HEAD"), cancellable = true)
    private void journalClearMatching(java.util.function.Predicate<ItemStack> predicate, int maximum,
        net.minecraft.world.Container extra, CallbackInfoReturnable<Integer> callback) {
        callback.setReturnValue(BagFaceBinding.clearMatching(player, predicate, maximum, extra));
    }
    @Inject(method = "clearContent", at = @At("HEAD"))
    private void journalClearBag(CallbackInfo callback) {
        PortableStorageAccess.resolve(player, PortableStorageAccess.binding(player))
            .ifPresent(a -> { for (int i = 0; i < a.capacity(); i++)
                if (!a.item(i).isEmpty() && a.replace(i, ItemStack.EMPTY)) a.markChanged(i); });
    }
    // Inventory.load runs before Curios is deserialized; lifecycle migration waits for readiness.
}