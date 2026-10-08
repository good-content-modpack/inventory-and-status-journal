package com.bettercontent.betterjournalinventory;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.CombinedInvWrapper;
import net.minecraftforge.items.wrapper.PlayerArmorInvWrapper;
import net.minecraftforge.items.wrapper.PlayerOffhandInvWrapper;

/** One stale-safe Forge capability generation: hotbar + entire bag, optionally unchanged gear. */
public final class PortablePlayerItemHandler implements IItemHandler {
    private final Player player;
    private final StorageBinding binding;
    private final boolean includeGear;
    private final IItemHandler gear;
    private boolean active = true;
    public PortablePlayerItemHandler(Player player, StorageBinding binding, boolean includeGear) {
        this.player = player; this.binding = binding; this.includeGear = includeGear;
        gear = new CombinedInvWrapper(new PlayerArmorInvWrapper(player.getInventory()), new PlayerOffhandInvWrapper(player.getInventory()));
    }
    public void invalidate() { active = false; }
    private boolean current() { return active && player.isAlive() && !player.isRemoved() && binding.equals(PortableStorageAccess.binding(player)); }
    private int gearStart() { return 9 + binding.capacity(); }
    private boolean valid(int slot) { return current() && slot >= 0 && slot < getSlots(); }
    @Override public int getSlots() { return current() ? gearStart() + (includeGear ? gear.getSlots() : 0) : 0; }
    @Override public ItemStack getStackInSlot(int slot) {
        if (!valid(slot)) return ItemStack.EMPTY;
        if (slot < 9) return player.getInventory().items.get(slot).copy();
        if (slot >= gearStart()) return gear.getStackInSlot(slot - gearStart()).copy();
        return PortableStorageAccess.resolve(player, binding).map(a -> a.item(slot - 9).copy()).orElse(ItemStack.EMPTY);
    }
    @Override public int getSlotLimit(int slot) {
        if (!valid(slot)) return 0;
        if (slot < 9) return 64;
        if (slot >= gearStart()) return gear.getSlotLimit(slot - gearStart());
        return PortableStorageAccess.resolve(player, binding).flatMap(PortableStorageAccess::handler)
            .map(h -> Math.max(0, h.getSlotLimit(slot - 9))).orElse(0);
    }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
        if (!valid(slot)) return false;
        if (slot < 9) return true;
        if (slot >= gearStart()) return gear.isItemValid(slot - gearStart(), stack);
        return PortableStorageAccess.resolve(player, binding).map(a -> a.mayPlace(slot - 9, stack)).orElse(false);
    }
    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!valid(slot) || stack.isEmpty()) return stack;
        if (slot >= gearStart()) return gear.insertItem(slot - gearStart(), stack, simulate);
        if (slot >= 9) return PortableStorageAccess.resolve(player, binding).map(a -> a.insert(slot - 9, stack, simulate)).orElse(stack);
        ItemStack present = player.getInventory().items.get(slot);
        if (!present.isEmpty() && !ItemStack.isSameItemSameTags(present, stack)) return stack;
        int moved = Math.min(stack.getCount(), Math.max(0, stack.getMaxStackSize() - present.getCount()));
        if (moved <= 0) return stack;
        if (!simulate) {
            ItemStack combined = stack.copy(); combined.setCount(present.getCount() + moved);
            player.getInventory().items.set(slot, combined); player.getInventory().setChanged();
        }
        ItemStack remainder = stack.copy(); remainder.shrink(moved); return remainder;
    }
    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (!valid(slot) || amount <= 0) return ItemStack.EMPTY;
        if (slot >= gearStart()) return gear.extractItem(slot - gearStart(), amount, simulate);
        if (slot >= 9) return PortableStorageAccess.resolve(player, binding).map(a -> a.extract(slot - 9, amount, simulate)).orElse(ItemStack.EMPTY);
        ItemStack present = player.getInventory().items.get(slot);
        int removed = Math.min(amount, Math.min(present.getCount(), present.getMaxStackSize()));
        ItemStack result = present.copy(); result.setCount(removed);
        if (!simulate && removed > 0) { present.shrink(removed); player.getInventory().setChanged(); }
        return result;
    }
}
