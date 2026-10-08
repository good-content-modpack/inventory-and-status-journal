package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

/** Exact configuration-only ownership guards; native client execution remains a fixture proof. */
class NativeStorageConfigurationTest {
    private String source() throws Exception {
        return Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/NativeStorageConfiguration.java"));
    }
    @Test void captureIsReadOnlyAndCopiesBothNativeConfigurationSubtrees() throws Exception {
        String s = source();
        String capture = s.substring(s.indexOf("public static Config capture"), s.indexOf("public static boolean applyClient"));
        assertTrue(capture.contains("getUpgradeHandler().serializeNBT()"));
        assertTrue(capture.contains("getSettingsHandler().getNbt()"));
        assertTrue(capture.contains("binding.equals(PortableStorageAccess.binding(player))"));
        for (String mutation : new String[]{".put(", ".deserializeNBT(", ".saveInventory(", ".reloadFrom(", ".setContentsUuid(", ".ensureInitialized("})
            assertFalse(capture.contains(mutation), mutation);
        String record = s.substring(s.indexOf("public record Config"), s.indexOf("private static Optional"));
        assertTrue(record.contains("requireNonNull(upgrades, \"upgrades\").copy()"));
        assertTrue(record.contains("requireNonNull(settings, \"settings\").copy()"));
        assertTrue(record.contains("CompoundTag upgrades() { return upgrades.copy(); }"));
        assertTrue(record.contains("CompoundTag settings() { return settings.copy(); }"));
    }
    @Test void applyIsClientOnlyAndValidatesOwnerCapacityAndServerRevisionBeforeNativeMutation() throws Exception {
        String s = source(); String apply = s.substring(s.indexOf("public static boolean applyClient"));
        int root = apply.indexOf("BackpackStorage.get()");
        assertTrue(apply.indexOf("!player.level().isClientSide") < root);
        assertTrue(apply.indexOf("Thread.currentThread().getThreadGroup() == SidedThreadGroups.SERVER") < root,
            "native SavedData selects server ownership by thread group, so a client Player alone is insufficient");
        assertTrue(apply.indexOf("PortableStorageAccess.acceptClientBinding(player, binding)") < root);
        assertTrue(apply.indexOf("matching(player, binding)") < root);
        assertTrue(s.contains("a.id().equals(binding.bagId())"));
        assertTrue(s.contains("a.slots().getSlots() == binding.capacity()"));
        assertFalse(s.contains(".setContentsUuid(")); assertFalse(s.contains("randomUUID("));
    }
    @Test void nativeBackingRootWritesOnlySettingsChildAndReloadReceivesTheContentsRoot() throws Exception {
        String s = source();
        assertTrue(s.contains("getOrCreateBackpackContents(bag.id())"));
        String write = "nativeRoot.put(IStorageWrapper.SETTINGS_TAG, expected.settings())";
        assertEquals(1, s.split(Pattern.quote(write), -1).length - 1);
        assertEquals(1, s.split(Pattern.quote("nativeRoot.put("), -1).length - 1);
        assertTrue(s.contains("settingsHandler.reloadFrom(nativeRoot)"));
        assertFalse(s.contains(".setBackpackContents("));
        assertFalse(s.contains("settingsHandler.reloadFrom(expected.settings())"));
        assertTrue(s.indexOf(write) < s.indexOf("settingsHandler.reloadFrom(nativeRoot)"));
    }
    @Test void nativeUpgradeCallbacksOwnRefreshAndNoIndexedItemWritesOrCachesExist() throws Exception {
        String s = source();
        assertTrue(s.indexOf("upgradeHandler.deserializeNBT(expected.upgrades())") < s.indexOf("upgradeHandler.saveInventory()"));
        assertTrue(s.indexOf("upgradeHandler.saveInventory()") < s.indexOf("upgradeHandler.refreshUpgradeWrappers()"));
        assertTrue(s.contains("getInventoryHandler().onFilterItemsChanged()"));
        assertEquals(1, s.split(Pattern.quote(".deserializeNBT("), -1).length - 1, "only the native upgrade handler may deserialize");
        for (String forbidden : new String[]{".setStackInSlot(", ".setSlotStack(", ".getStackInSlot(", ".onContentsChanged(", ".clearListeners(", "getDeclaredField", "ItemStack[]", "List<ItemStack>", "Map<"})
            assertFalse(s.contains(forbidden), forbidden);
    }
    @Test void noBagRequiresEmptyConfigurationAndReadinessChecksAppliedNativeState() throws Exception {
        String s = source();
        assertTrue(s.contains("return new Config(new CompoundTag(), new CompoundTag())"));
        assertTrue(s.contains("binding.capacity() == 0 && (!upgrades.isEmpty() || !settings.isEmpty())"));
        assertTrue(s.contains("if (binding.capacity() == 0) return true"));
        assertTrue(s.contains("expected.upgrades().equals(current.wrapper().getUpgradeHandler().serializeNBT())"));
        assertTrue(s.contains("expected.settings().equals(current.wrapper().getSettingsHandler().getNbt())"));
    }
}
