package com.bettercontent.betterjournalinventory;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackStorage;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.minecraftforge.fml.util.thread.SidedThreadGroups;
import java.util.Optional;

/**
 * Native configuration metadata only, never an indexed-item mirror or an independent storage format.
 * Pinned native SettingsHandler.getNbt returns the settings child; reloadFrom expects the contents root.
 * Client application uses the same BackpackStorage root API as BackpackWrapper and replaces only
 * its settings child. UpgradeHandler owns serialization, wrapper invalidation, and limit callbacks.
 */
public final class NativeStorageConfiguration {
    private NativeStorageConfiguration() {}

    /** Detached configuration snapshots. Both construction and access protect the live native tags. */
    public record Config(CompoundTag upgrades, CompoundTag settings) {
        public Config {
            upgrades = java.util.Objects.requireNonNull(upgrades, "upgrades").copy();
            settings = java.util.Objects.requireNonNull(settings, "settings").copy();
        }
        @Override public CompoundTag upgrades() { return upgrades.copy(); }
        @Override public CompoundTag settings() { return settings.copy(); }
    }
    private static Optional<PortableBackpack.Access> matching(Player player, StorageBinding binding) {
        return PortableBackpack.equipped(player).filter(a -> a.id().equals(binding.bagId())
            && a.slots().getSlots() == binding.capacity());
    }

    /** Read-only capture of an exact current generation; a stale descriptor is not an empty bag. */
    public static Config capture(Player player, StorageBinding binding) {
        if (binding == null || !binding.equals(PortableStorageAccess.binding(player)))
            throw new IllegalStateException("native configuration capture has a stale binding");
        if (binding.capacity() == 0) {
            if (PortableBackpack.equipped(player).isPresent()) throw new IllegalStateException("NoBag native configuration mismatch");
            return new Config(new CompoundTag(), new CompoundTag());
        }
        var bag = matching(player, binding).orElseThrow(() -> new IllegalStateException("native configuration owner/capacity mismatch"));
        Config config = new Config(bag.wrapper().getUpgradeHandler().serializeNBT(), bag.wrapper().getSettingsHandler().getNbt());
        if (!binding.equals(PortableStorageAccess.binding(player))) throw new IllegalStateException("native configuration generation changed during capture");
        return config;
    }

    /**
     * S2C configuration application only. The caller must withhold Ready/count application until true.
     * Metadata adoption enforces the server revision (not a provisional client-generated revision).
     * This method never initializes a UUID, replaces the contents root, or writes indexed bag items.
     */
    public static boolean applyClient(Player player, StorageBinding binding, CompoundTag upgrades, CompoundTag settings) {
        if (!player.level().isClientSide || binding == null || upgrades == null || settings == null) return false;
        // BackpackStorage.get routes by this same native thread group, not solely by Level side.
        if (Thread.currentThread().getThreadGroup() == SidedThreadGroups.SERVER) return false;
        if (binding.capacity() == 0 && (!upgrades.isEmpty() || !settings.isEmpty())) return false;
        if (!PortableStorageAccess.acceptClientBinding(player, binding)) return false;
        if (binding.capacity() == 0) return true;
        var bag = matching(player, binding).orElse(null);
        if (bag == null) return false;
        Config expected = new Config(upgrades, settings);
        var settingsHandler = bag.wrapper().getSettingsHandler();
        // Native public owner-root API, identical to BackpackWrapper's getBackpackContentsNbt.
        // Do not call setBackpackContents: replacing a root would strand its live inventory cache.
        CompoundTag nativeRoot = BackpackStorage.get().getOrCreateBackpackContents(bag.id());
        nativeRoot.put(IStorageWrapper.SETTINGS_TAG, expected.settings());
        settingsHandler.reloadFrom(nativeRoot);
        var upgradeHandler = bag.wrapper().getUpgradeHandler();
        upgradeHandler.deserializeNBT(expected.upgrades());
        upgradeHandler.saveInventory();
        upgradeHandler.refreshUpgradeWrappers();
        // Reload does not emit individual memory-filter edits; refresh native derived filter indexes.
        // This native metadata callback does not set, deserialize, or repair any bag-item stack.
        bag.wrapper().getInventoryHandler().onFilterItemsChanged();
        var current = matching(player, binding).orElse(null);
        return current != null && binding.equals(PortableStorageAccess.binding(player))
            && expected.upgrades().equals(current.wrapper().getUpgradeHandler().serializeNBT())
            && expected.settings().equals(current.wrapper().getSettingsHandler().getNbt());
    }
}
