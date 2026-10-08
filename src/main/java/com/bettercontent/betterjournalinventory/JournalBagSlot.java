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
    public void setChanged() {
        super.setChanged();
        ((JournalBagContainer) container).markChanged(getSlotIndex());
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
        return ((JournalBagContainer) container).slotLimit(getSlotIndex());
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return ((JournalBagContainer) container).slotLimit(getSlotIndex(), stack);
    }

    @Override
    public ItemStack remove(int amount) {
        // A normal cursor must not inherit an upgraded native bag's oversized stack limit.
        ItemStack present = getItem();
        return super.remove(Math.min(amount, present.getMaxStackSize()));
    }

    @Override
    public boolean mayPickup(Player player) {
        return isActive() && !getItem().isEmpty();
    }
}
