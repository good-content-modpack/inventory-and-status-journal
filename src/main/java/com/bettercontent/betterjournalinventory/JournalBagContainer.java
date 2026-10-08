package com.bettercontent.betterjournalinventory;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;

import java.util.Optional;

/**
 * The equipped Curios backpack as a plain {@link Container}. The backing handler
 * is resolved live on every access, so equipping, unequipping or swapping the
 * bag mid-menu simply rebinds or blanks the slots — vanilla slot sync reconciles
 * the client, and no custom snapshot protocol is needed. Slots beyond the live
 * bag size read empty and refuse placement.
 */
public final class JournalBagContainer implements Container {
    /** Fixed block size so both peers always append identical slot counts. */
    public static final int MAX_BAG_SLOTS = com.bettercontent.betterjournalinventory.core.BagFace.BAG_SLOTS;

    private final Player player;

    public JournalBagContainer(Player player) {
        this.player = player;
    }

    public static Optional<InventoryHandler> handler(Player player) {
        return PortableBackpack.equipped(player).map(access -> access.slots());
    }

    private InventoryHandler live() {
        return handler(player).orElse(null);
    }

    private boolean valid(int index, InventoryHandler handler) {
        return handler != null && index >= 0 && index < handler.getSlots();
    }

    @Override public int getContainerSize() { return MAX_BAG_SLOTS; }

    @Override
    public boolean isEmpty() {
        InventoryHandler handler = live();
        if (handler == null) return true;
        for (int i = 0; i < handler.getSlots(); i++) if (!handler.getStackInSlot(i).isEmpty()) return false;
        return true;
    }

    @Override
    public ItemStack getItem(int index) {
        InventoryHandler handler = live();
        return valid(index, handler) ? handler.getStackInSlot(index) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int index, int amount) {
        InventoryHandler handler = live();
        return valid(index, handler) ? handler.extractItem(index, amount, false) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        InventoryHandler handler = live();
        if (!valid(index, handler)) return ItemStack.EMPTY;
        ItemStack stack = handler.getStackInSlot(index);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        handler.setStackInSlot(index, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int index, ItemStack stack) {
        InventoryHandler handler = live();
        if (valid(index, handler)) handler.setStackInSlot(index, stack);
    }

    @Override public void setChanged() { }
    @Override public void clearContent() { }
    @Override public boolean stillValid(Player player) { return player.isAlive(); }
    @Override public void startOpen(Player player) { }
    @Override public void stopOpen(Player player) { }

    @Override
    public boolean canPlaceItem(int index, ItemStack stack) {
        InventoryHandler handler = live();
        return valid(index, handler) && handler.isItemValid(index, stack);
    }

    public boolean isValidSlot(int index) {
        return valid(index, live());
    }

    public int slotLimit(int index) {
        InventoryHandler handler = live();
        return valid(index, handler) ? Math.max(0, handler.getSlotLimit(index)) : 0;
    }

    // ---- allocation-free statics for the hot Inventory routing mixin ----

    public static ItemStack read(Player player, int index) {
        InventoryHandler handler = handler(player).orElse(null);
        return handler == null || index < 0 || index >= handler.getSlots()
            ? ItemStack.EMPTY : handler.getStackInSlot(index);
    }

    public static void write(Player player, int index, ItemStack stack) {
        InventoryHandler handler = handler(player).orElse(null);
        if (handler != null && index >= 0 && index < handler.getSlots()) handler.setStackInSlot(index, stack);
    }

    public static ItemStack extract(Player player, int index, int amount) {
        InventoryHandler handler = handler(player).orElse(null);
        return handler == null || index < 0 || index >= handler.getSlots()
            ? ItemStack.EMPTY : handler.extractItem(index, amount, false);
    }

    public static ItemStack take(Player player, int index) {
        InventoryHandler handler = handler(player).orElse(null);
        if (handler == null || index < 0 || index >= handler.getSlots()) return ItemStack.EMPTY;
        ItemStack stack = handler.getStackInSlot(index);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        handler.setStackInSlot(index, ItemStack.EMPTY);
        return stack;
    }

    /** The player inventory slot range used for the inert main grid. */
    public static boolean isInertMainSlot(Inventory inventory, net.minecraft.world.inventory.Slot slot) {
        return slot.container == inventory && slot.getSlotIndex() >= 9 && slot.getSlotIndex() < 36;
    }
}
