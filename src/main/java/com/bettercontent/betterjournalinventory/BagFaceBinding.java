package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.BagFace;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;

import java.util.Optional;

/**
 * The live adapters behind {@link BagFace}: a mutable view over a real
 * {@link ItemStack} and the two-face model over the equipped backpack. Kept
 * outside the mixin package so mixin class loading stays legal; the Inventory
 * mixin is only a thin delegation layer.
 */
public final class BagFaceBinding {
    private BagFaceBinding() {}

    /** Mutable view over a live ItemStack for the pure routing logic. */
    public static final class View implements BagFace.ItemStackView {
        public final ItemStack stack;
        public View(ItemStack stack) { this.stack = stack; }
        @Override public boolean isEmpty() { return stack.isEmpty(); }
        @Override public int count() { return stack.getCount(); }
        @Override public void setCount(int count) { stack.setCount(count); }
        @Override public boolean sameAs(BagFace.ItemStackView other) { return ItemStack.isSameItemSameTags(stack, ((View) other).stack); }
        @Override public int maxStackSize() { return stack.getMaxStackSize(); }
        @Override public BagFace.ItemStackView copy() { return new View(stack.copy()); }
    }

    public static Optional<InventoryHandler> bag(Player player) {
        return JournalBagContainer.handler(player);
    }

    private static int capacity(InventoryHandler handler) {
        return handler == null ? 0 : BagFace.cappedCapacity(handler.getSlots());
    }
    private static boolean valid(InventoryHandler handler, int index) {
        return index >= 0 && index < capacity(handler);
    }

    /** The two faces: hotbar (physical) and the live bag. */
    public static BagFace.Face face(Inventory inventory) {
        return new BagFace.Face() {
            @Override public BagFace.ItemStackView hotbar(int i) { return new View(inventory.items.get(i)); }
            @Override public void hotbarSet(int i, BagFace.ItemStackView stack) {
                inventory.items.set(i, ((View) stack).stack);
            }
            @Override public int capacity() {
                InventoryHandler handler = BagFaceBinding.bag(inventory.player).orElse(null);
                return BagFaceBinding.capacity(handler);
            }
            @Override public BagFace.ItemStackView bag(int b) {
                InventoryHandler handler = BagFaceBinding.bag(inventory.player).orElse(null);
                return new View(!valid(handler, b) ? ItemStack.EMPTY : handler.getStackInSlot(b));
            }
            @Override public void bagSet(int b, BagFace.ItemStackView stack) {
                InventoryHandler handler = BagFaceBinding.bag(inventory.player).orElse(null);
                if (valid(handler, b)) handler.setStackInSlot(b, ((View) stack).stack);
            }
            @Override public boolean bagMayPlace(int b, BagFace.ItemStackView stack) {
                InventoryHandler handler = BagFaceBinding.bag(inventory.player).orElse(null);
                return valid(handler, b) && handler.isItemValid(b, ((View) stack).stack);
            }
            @Override public int bagLimit(int b) {
                InventoryHandler handler = BagFaceBinding.bag(inventory.player).orElse(null);
                return !valid(handler, b) ? 0 : handler.getSlotLimit(b);
            }
        };
    }

    /** Pickup through the face; mutates the passed stack to the remainder. */
    public static boolean pickup(Inventory inventory, ItemStack stack) {
        if (stack.isEmpty()) return false;
        int before = stack.getCount();
        BagFace.ItemStackView remainder = BagFace.pickup(face(inventory), new View(stack));
        stack.setCount(remainder.count());
        return remainder.count() < before;
    }

    /** Explicit-index add routed to the bag face; hotbar indices fall through to vanilla. */
    public static Boolean addAt(Inventory inventory, int index, ItemStack stack) {
        int bagIndex = BagFace.bagSlotOf(index);
        if (bagIndex < 0) return null;
        if (stack.isEmpty()) return false;
        InventoryHandler handler = BagFaceBinding.bag(inventory.player).orElse(null);
        if (!valid(handler, bagIndex)) return false;
        ItemStack stored = handler.getStackInSlot(bagIndex);
        if (stored.isEmpty()) {
            if (!handler.isItemValid(bagIndex, stack)) return false;
            handler.setStackInSlot(bagIndex, stack.copy());
            stack.setCount(0);
            return true;
        }
        if (ItemStack.isSameItemSameTags(stored, stack)) {
            int moved = Math.min(handler.getSlotLimit(bagIndex) - stored.getCount(), stack.getCount());
            if (moved <= 0) return false;
            stored.grow(moved);
            stack.shrink(moved);
            handler.setStackInSlot(bagIndex, stored);
            return true;
        }
        return false;
    }

    public static ItemStack faceGet(Player player, int index) {
        int bagIndex = BagFace.bagSlotOf(index);
        if (bagIndex < 0) return null;
        InventoryHandler handler = bag(player).orElse(null);
        return !valid(handler, bagIndex) ? ItemStack.EMPTY : handler.getStackInSlot(bagIndex);
    }

    public static Boolean faceSet(Player player, int index, ItemStack stack) {
        int bagIndex = BagFace.bagSlotOf(index);
        if (bagIndex < 0) return null;
        InventoryHandler handler = bag(player).orElse(null);
        if (valid(handler, bagIndex)) handler.setStackInSlot(bagIndex, stack);
        else if (!stack.isEmpty() && !player.level().isClientSide) player.drop(stack, false);
        return true;
    }

    public static ItemStack faceExtract(Player player, int index, int amount) {
        int bagIndex = BagFace.bagSlotOf(index);
        if (bagIndex < 0) return null;
        InventoryHandler handler = bag(player).orElse(null);
        return !valid(handler, bagIndex) ? ItemStack.EMPTY : handler.extractItem(bagIndex, amount, false);
    }

    public static ItemStack faceTake(Player player, int index) {
        int bagIndex = BagFace.bagSlotOf(index);
        if (bagIndex < 0) return null;
        InventoryHandler handler = bag(player).orElse(null);
        if (!valid(handler, bagIndex)) return ItemStack.EMPTY;
        ItemStack stack = handler.getStackInSlot(bagIndex);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        handler.setStackInSlot(bagIndex, ItemStack.EMPTY);
        return stack;
    }

    public static void faceRemoveStack(Player player, ItemStack stack) {
        InventoryHandler handler = bag(player).orElse(null);
        if (handler == null) return;
        for (int i = 0; i < capacity(handler) && !stack.isEmpty(); i++) {
            ItemStack stored = handler.getStackInSlot(i);
            if (!stored.isEmpty() && ItemStack.isSameItemSameTags(stored, stack)) {
                int moved = Math.min(stored.getCount(), stack.getCount());
                stored.shrink(moved);
                stack.shrink(moved);
                handler.setStackInSlot(i, stored);
            }
        }
    }

    public static Boolean faceValid(Player player, int index, ItemStack stack) {
        int bagIndex = BagFace.bagSlotOf(index);
        if (bagIndex < 0) return null;
        InventoryHandler handler = bag(player).orElse(null);
        return valid(handler, bagIndex) && handler.isItemValid(bagIndex, stack);
    }

    /** Recipe-book gather view: hotbar plus the full bag. */
    public static void accountAll(Player player, net.minecraft.world.entity.player.StackedContents contents, Inventory inventory) {
        for (int i = 0; i < BagFace.HOTBAR; i++) contents.accountStack(inventory.items.get(i));
        InventoryHandler handler = bag(player).orElse(null);
        if (handler != null)
            for (int b = 0; b < capacity(handler); b++) contents.accountStack(handler.getStackInSlot(b));
    }

    /** Recipe-book consume view: face or virtual index for any matching bag slot. */
    public static int findMatch(Player player, ItemStack stack, Inventory inventory) {
        if (stack.isEmpty()) return -1;
        for (int i = 0; i < BagFace.HOTBAR; i++) {
            ItemStack slot = inventory.items.get(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameTags(slot, stack)) return i;
        }
        InventoryHandler handler = bag(player).orElse(null);
        if (handler != null)
            for (int b = 0; b < capacity(handler); b++) {
                ItemStack slot = handler.getStackInSlot(b);
                if (!slot.isEmpty() && ItemStack.isSameItemSameTags(slot, stack))
                    return b < BagFace.WINDOW ? BagFace.MAIN_START + b : BagFace.virtualOf(b);
            }
        return -1;
    }

    public static Integer freeSlot(Player player, Inventory inventory) {
        for (int i = 0; i < BagFace.HOTBAR; i++) if (inventory.items.get(i).isEmpty()) return i;
        InventoryHandler handler = bag(player).orElse(null);
        if (handler != null)
            for (int b = 0; b < capacity(handler); b++) if (handler.getStackInSlot(b).isEmpty())
                return b < BagFace.WINDOW ? BagFace.MAIN_START + b : BagFace.virtualOf(b);
        return -1;
    }

    public static Integer mergeSlot(Player player, ItemStack incoming, Inventory inventory) {
        for (int i = 0; i < BagFace.HOTBAR; i++) {
            ItemStack slot = inventory.items.get(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameTags(slot, incoming)
                && slot.getCount() < Math.min(slot.getMaxStackSize(), 64)) return i;
        }
        InventoryHandler handler = bag(player).orElse(null);
        if (handler != null)
            for (int b = 0; b < capacity(handler); b++) {
                ItemStack slot = handler.getStackInSlot(b);
                if (!slot.isEmpty() && ItemStack.isSameItemSameTags(slot, incoming)
                    && slot.getCount() < Math.min(slot.getMaxStackSize(), handler.getSlotLimit(b)))
                    return b < BagFace.WINDOW ? BagFace.MAIN_START + b : BagFace.virtualOf(b);
            }
        return -1;
    }

    /** Legacy drain: anything restored into the main face moves into the bag. */
    public static void drainLegacy(Inventory inventory, Player player) {
        for (int i = BagFace.MAIN_START; i < BagFace.MAIN_END; i++) {
            ItemStack stack = inventory.items.get(i);
            if (stack.isEmpty()) continue;
            inventory.items.set(i, ItemStack.EMPTY);
            if (!pickup(inventory, stack) && !stack.isEmpty()) player.drop(stack, false);
        }
    }
}