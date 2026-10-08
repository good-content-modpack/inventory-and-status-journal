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
    public boolean mayPlace(ItemStack stack) {
        return container.canPlaceItem(getSlotIndex(), stack);
    }

    @Override
    public boolean isActive() {
        return ((JournalBagContainer) container).isValidSlot(getSlotIndex());
    }

    @Override
    public int getMaxStackSize() {
        return Math.min(super.getMaxStackSize(), ((JournalBagContainer) container).slotLimit(getSlotIndex()));
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return Math.min(getMaxStackSize(), stack.getMaxStackSize());
    }

    @Override
    public boolean mayPickup(Player player) {
        return isActive() && !getItem().isEmpty();
    }
}
