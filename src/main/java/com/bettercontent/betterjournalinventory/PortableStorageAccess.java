package com.bettercontent.betterjournalinventory;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.api.ISlotChangeResponseUpgrade;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Live native storage, bound to one generation. Stores identity metadata only, never contents. */
public final class PortableStorageAccess {
    private static final Map<UUID, StorageBinding> SERVER_BINDINGS = new HashMap<>();
    private static final Map<Player, StorageBinding> CLIENT_BINDINGS = new java.util.WeakHashMap<>();
    private static final java.util.Set<Player> CLIENT_AUTHORED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private final Player player;
    private final StorageBinding expected;
    private PortableStorageAccess(Player player, StorageBinding expected) { this.player = player; this.expected = expected; }

    private static boolean matches(Optional<PortableBackpack.Access> bag, StorageBinding binding) {
        return bag.map(a -> a.id().equals(binding.bagId()) && a.slots().getSlots() == binding.capacity())
            .orElse(binding.bagId() == null && binding.capacity() == 0);
    }
    private static synchronized StorageBinding observe(Player player, Optional<PortableBackpack.Access> bag) {
        StorageBinding previous = player.level().isClientSide ? CLIENT_BINDINGS.get(player) : SERVER_BINDINGS.get(player.getUUID());
        UUID id = bag.map(PortableBackpack.Access::id).orElse(null);
        int capacity = bag.map(a -> a.slots().getSlots()).orElse(0);
        // The client revision belongs to the server descriptor; native sync races fail closed in live().
        if (player.level().isClientSide && previous != null && CLIENT_AUTHORED.contains(player)) return previous;
        long revision = previous == null ? 0 : previous.revision();
        if (previous != null && (!java.util.Objects.equals(previous.bagId(), id) || previous.capacity() != capacity))
            revision = Math.incrementExact(revision);
        StorageBinding current = new StorageBinding(StorageBinding.SCHEMA, id, revision, capacity);
        if (player.level().isClientSide) CLIENT_BINDINGS.put(player, current);
        else SERVER_BINDINGS.put(player.getUUID(), current);
        return current;
    }
    public static StorageBinding binding(Player player) { return observe(player, PortableBackpack.equipped(player)); }
    public static void ensureInitialized(Player player) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer)) return;
        PortableBackpack.ensureInitialized(player); binding(player);
    }

    public static synchronized boolean acceptClientBinding(Player player, StorageBinding descriptor) {
        if (descriptor == null || !player.level().isClientSide || !matches(PortableBackpack.equipped(player), descriptor)) return false;
        StorageBinding previous = CLIENT_BINDINGS.get(player);
        if (CLIENT_AUTHORED.contains(player) && previous != null && (descriptor.revision() < previous.revision()
            || (descriptor.revision() == previous.revision() && !descriptor.equals(previous)))) return false;
        CLIENT_BINDINGS.put(player, descriptor);
        CLIENT_AUTHORED.add(player);
        if (player instanceof PortableCapabilityBridge bridge) bridge.journalRefreshItemCapability();
        return true;
    }
    public static Optional<PortableStorageAccess> resolve(Player player, StorageBinding descriptor) {
        if (descriptor == null) return Optional.empty();
        var bag = PortableBackpack.equipped(player);
        return descriptor.equals(observe(player, bag)) && matches(bag, descriptor) && bag.isPresent()
            ? Optional.of(new PortableStorageAccess(player, descriptor)) : Optional.empty();
    }
    private Optional<PortableBackpack.Access> live() {
        var bag = PortableBackpack.equipped(player);
        return expected.equals(observe(player, bag)) && matches(bag, expected) ? bag : Optional.empty();
    }
    private boolean valid(PortableBackpack.Access access, int index) { return index >= 0 && index < access.slots().getSlots(); }
    public StorageBinding binding() { return expected; }
    public int capacity() { return live().map(a -> a.slots().getSlots()).orElse(0); }
    /** Read compatibility only; consumers must route mutations through this facade. */
    public Optional<InventoryHandler> handler() { return live().map(PortableBackpack.Access::slots); }
    public ItemStack item(int index) { return live().filter(a -> valid(a, index)).map(a -> a.slots().getStackInSlot(index)).orElse(ItemStack.EMPTY); }
    public int limit(int index, ItemStack stack) {
        return live().filter(a -> valid(a, index)).map(a -> Math.max(0, a.slots().getStackLimit(index, stack))).orElse(0);
    }
    public boolean mayPlace(int index, ItemStack stack) {
        return live().filter(a -> valid(a, index)).map(a -> a.slots().isItemValid(index, stack, player)).orElse(false);
    }
    private void respond(PortableBackpack.Access access, int index) {
        if (!player.level().isClientSide) for (ISlotChangeResponseUpgrade upgrade : access.wrapper().getUpgradeHandler()
            .getWrappersThatImplementFromMainStorage(ISlotChangeResponseUpgrade.class)) upgrade.onSlotChange(access.slots(), index);
    }
    public ItemStack insert(int index, ItemStack stack, boolean simulate) {
        var access = live().orElse(null);
        if (access == null || !valid(access, index) || stack.isEmpty() || !access.slots().isItemValid(index, stack, player)) return stack;
        ItemStack remainder = access.slots().insertItemOnlyToSlot(index, stack, simulate);
        if (!simulate && remainder.getCount() < stack.getCount()) respond(access, index);
        return remainder;
    }
    public ItemStack extract(int index, int amount, boolean simulate) {
        var access = live().orElse(null);
        if (access == null || !valid(access, index) || amount <= 0) return ItemStack.EMPTY;
        ItemStack extracted = access.slots().extractItem(index, amount, simulate);
        if (!simulate && !extracted.isEmpty()) respond(access, index);
        return extracted;
    }
    /** Bound native setter: validate server writes; client restores authoritative counts into native storage. */
    public boolean replace(int index, ItemStack stack) {
        var access = live().orElse(null);
        if (access == null || !valid(access, index)) return false;
        if (!player.level().isClientSide && !stack.isEmpty() && (!access.slots().isItemValid(index, stack, player)
            || stack.getCount() > access.slots().getStackLimit(index, stack))) return false;
        access.slots().setStackInSlot(index, stack);
        // Native setter persists NBT; Slot.setChanged owns the one GUI upgrade response.
        // Direct insert/extract operations own their response themselves.
        return true;
    }
    public void markChanged(int index) {
        var access = live().orElse(null);
        if (access == null || !valid(access, index)) return;
        access.slots().onContentsChanged(index);
        respond(access, index);
    }
}
