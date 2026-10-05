package com.bettercontent.betterjournalinventory;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;

/** One equipped-backpack cell backed by the live bag handler. */
public final class JournalBagSlot extends Slot {
    private final Player player;

    public JournalBagSlot(JournalBagContainer container, Player player, int bagIndex, int x, int y) {
        super(container, bagIndex, x, y);
        this.player = player;
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        int limit = ((JournalBagContainer) container).slotLimit(getSlotIndex());
        return Math.min(super.getMaxStackSize(stack), limit);
    }

    @Override
    public boolean mayPickup(Player player) {
        return !getItem().isEmpty() && JournalBagContainer.handler(player).isPresent();
    }
}
