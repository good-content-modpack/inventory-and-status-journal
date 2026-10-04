package com.bettercontent.betterjournalinventory;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;

/** Validates the player-slot layout before enabling cross-menu quick transfer. */
final class PortableMenuAdapter {
    enum Kind { PLAYER, STANDARD_CONTAINER, UNSUPPORTED }

    private PortableMenuAdapter() {}

    static Kind classify(AbstractContainerMenu menu, Inventory inventory) {
        if (menu instanceof InventoryMenu) return Kind.PLAYER;
        if (menu instanceof BackpackContainer) return Kind.UNSUPPORTED;
        if (menu.getClass().getName().equals("net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen$ItemPickerMenu"))
            return Kind.PLAYER;
        boolean[] seen = new boolean[36];
        for (Slot slot : menu.slots) {
            if (slot.container != inventory) continue;
            int index = slot.getSlotIndex();
            if (index >= 0 && index < 36) {
                if (seen[index]) return Kind.UNSUPPORTED;
                seen[index] = true;
            }
        }
        for (int i = 0; i < 9; i++) if (!seen[i]) return Kind.UNSUPPORTED;
        boolean mainPresent = seen[9];
        for (int i = 9; i < 36; i++) if (seen[i] != mainPresent) return Kind.UNSUPPORTED;
        return Kind.STANDARD_CONTAINER;
    }

    static boolean canReceive(Kind kind, Inventory inventory, Slot slot) {
        if (kind == Kind.UNSUPPORTED) return false;
        if (slot.container == inventory) return slot.getSlotIndex() >= 0 && slot.getSlotIndex() < 9;
        return kind == Kind.STANDARD_CONTAINER;
    }
}
