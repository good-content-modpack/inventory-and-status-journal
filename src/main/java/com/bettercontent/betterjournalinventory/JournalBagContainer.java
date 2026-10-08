package com.bettercontent.betterjournalinventory;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import java.util.Optional;

/** Native bag container captured to one identity/revision; stale menus cannot touch replacement bags. */
public final class JournalBagContainer implements Container {
    private final Player player;
    private final StorageBinding binding;
    public JournalBagContainer(Player player) { this(player, PortableStorageAccess.binding(player)); }
    public JournalBagContainer(Player player, StorageBinding binding) { this.player = player; this.binding = binding; }
    public StorageBinding binding() { return binding; }
    private Optional<PortableStorageAccess> access() { return PortableStorageAccess.resolve(player, binding); }
    public int capacity() { return access().map(PortableStorageAccess::capacity).orElse(0); }
    /** Compatibility read access only; all production mutations go through the facade. */
    public static Optional<InventoryHandler> handler(Player player) {
        return PortableStorageAccess.resolve(player, PortableStorageAccess.binding(player)).flatMap(PortableStorageAccess::handler);
    }
    @Override public int getContainerSize() { return binding.capacity(); }
    @Override public boolean isEmpty() {
        var access = access().orElse(null);
        if (access != null) for (int i = 0; i < access.capacity(); i++) if (!access.item(i).isEmpty()) return false;
        return true;
    }
    @Override public ItemStack getItem(int index) { return access().map(a -> a.item(index)).orElse(ItemStack.EMPTY); }
    @Override public ItemStack removeItem(int index, int amount) { return access().map(a -> a.extract(index, amount, false)).orElse(ItemStack.EMPTY); }
    @Override public ItemStack removeItemNoUpdate(int index) {
        return access().map(a -> a.extract(index, a.item(index).getCount(), false)).orElse(ItemStack.EMPTY);
    }
    @Override public void setItem(int index, ItemStack stack) { access().ifPresent(a -> a.replace(index, stack)); }
    @Override public void setChanged() { /* Slot.setChanged supplies the exact backing index. */ }
    public void markChanged(int index) { access().ifPresent(a -> a.markChanged(index)); }
    @Override public void clearContent() {
        access().ifPresent(a -> { for (int i = 0; i < a.capacity(); i++)
            if (!a.item(i).isEmpty() && a.replace(i, ItemStack.EMPTY)) a.markChanged(i); });
    }
    @Override public boolean stillValid(Player player) {
        return this.player == player && player.isAlive() && !player.isRemoved()
            && binding.equals(PortableStorageAccess.binding(player)) && (binding.capacity() == 0 || access().isPresent());
    }
    @Override public void startOpen(Player player) { }
    @Override public void stopOpen(Player player) { }
    @Override public boolean canPlaceItem(int index, ItemStack stack) { return access().map(a -> a.mayPlace(index, stack)).orElse(false); }
    public boolean isValidSlot(int index) { return index >= 0 && index < capacity(); }
    public int slotLimit(int index) {
        return access().flatMap(PortableStorageAccess::handler).filter(h -> index >= 0 && index < h.getSlots())
            .map(h -> Math.max(0, h.getSlotLimit(index))).orElse(0);
    }
    public int slotLimit(int index, ItemStack stack) { return access().map(a -> a.limit(index, stack)).orElse(0); }

    /** Current-generation alias notification; bound journal slots use the instance method instead. */
    public static void markChanged(Player player, int index) {
        PortableStorageAccess.resolve(player, PortableStorageAccess.binding(player)).ifPresent(a -> a.markChanged(index));
    }
    public static ItemStack read(Player player, int index) {
        return PortableStorageAccess.resolve(player, PortableStorageAccess.binding(player)).map(a -> a.item(index)).orElse(ItemStack.EMPTY);
    }
    public static void write(Player player, int index, ItemStack stack) {
        PortableStorageAccess.resolve(player, PortableStorageAccess.binding(player)).ifPresent(a -> a.replace(index, stack));
    }
    public static ItemStack extract(Player player, int index, int amount) {
        return PortableStorageAccess.resolve(player, PortableStorageAccess.binding(player)).map(a -> a.extract(index, amount, false)).orElse(ItemStack.EMPTY);
    }
    public static ItemStack take(Player player, int index) {
        return PortableStorageAccess.resolve(player, PortableStorageAccess.binding(player))
            .map(a -> a.extract(index, a.item(index).getCount(), false)).orElse(ItemStack.EMPTY);
    }
    public static boolean isInertMainSlot(Inventory inventory, net.minecraft.world.inventory.Slot slot) {
        return slot.container == inventory && slot.getSlotIndex() >= 9 && slot.getSlotIndex() < 36;
    }
}
