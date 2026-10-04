package com.bettercontent.betterjournalinventory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;

/** Server-only transfers between a live menu and the equipped backpack. */
final class PortableTransfer {
    private PortableTransfer() {}

    static boolean fromMenu(ServerPlayer player, int sourceIndex, InventoryHandler bag) {
        AbstractContainerMenu menu = player.containerMenu;
        if (sourceIndex < 0 || sourceIndex >= menu.slots.size() || !menu.getCarried().isEmpty()) return false;
        if (PortableMenuAdapter.classify(menu,player.getInventory()) == PortableMenuAdapter.Kind.UNSUPPORTED) return false;
        Slot source = menu.slots.get(sourceIndex);
        if (!source.isActive() || !source.mayPickup(player) || !source.hasItem()) return false;
        ItemStack sourceStack = source.getItem();
        ItemStack possible = bag.insertItem(sourceStack.copy(), true);
        int amount = sourceStack.getCount() - possible.getCount();
        if (amount <= 0) return false;
        ItemStack taken = source.safeTake(amount, amount, player);
        if (taken.isEmpty()) return false;
        ItemStack leftover = bag.insertItem(taken, false);
        if (!leftover.isEmpty()) menu.setCarried(leftover);
        menu.broadcastChanges();
        return true;
    }

    static boolean intoMenu(ServerPlayer player, int bagSlot, InventoryHandler bag) {
        AbstractContainerMenu menu = player.containerMenu;
        if (bagSlot < 0 || bagSlot >= bag.getSlots() || !menu.getCarried().isEmpty()) return false;
        var kind = PortableMenuAdapter.classify(menu,player.getInventory());
        if (kind == PortableMenuAdapter.Kind.UNSUPPORTED) return false;
        ItemStack stored = bag.getStackInSlot(bagSlot);
        if (stored.isEmpty()) return false;
        boolean canReceive = menu.slots.stream().anyMatch(slot -> destination(player, kind, slot, stored));
        if (!canReceive) return false;
        ItemStack moving = bag.extractItem(bagSlot, stored.getCount(), false);
        if (moving.isEmpty()) return false;
        int before = moving.getCount();
        for (int pass = 0; pass < 2 && !moving.isEmpty(); pass++) {
            for (Slot target : menu.slots) {
                if (!destination(player, kind, target, moving) || (pass == 0) != target.hasItem()) continue;
                moving = target.safeInsert(moving);
                if (moving.isEmpty()) break;
            }
        }
        if (!moving.isEmpty()) {
            moving = bag.insertItem(bagSlot, moving, false);
            if (!moving.isEmpty()) moving = bag.insertItem(moving, false);
            if (!moving.isEmpty()) menu.setCarried(moving);
        }
        menu.broadcastChanges();
        return before != moving.getCount();
    }

    private static boolean destination(ServerPlayer player, PortableMenuAdapter.Kind kind, Slot slot, ItemStack moving) {
        if (!slot.isActive() || !PortableMenuAdapter.canReceive(kind,player.getInventory(),slot)) return false;
        return slot.mayPlace(moving) && (slot.getItem().isEmpty() || ItemStack.isSameItemSameTags(slot.getItem(), moving));
    }
}
