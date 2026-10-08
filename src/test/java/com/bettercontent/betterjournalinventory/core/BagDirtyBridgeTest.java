package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

/** Pure cached-serialization model plus source wiring checks; runtime restart remains the actual gate. */
class BagDirtyBridgeTest {
    private static final class LiveStack {
        int count;
        final Map<String, String> nbt = new HashMap<>();
        LiveStack(int count, String label) { this.count = count; nbt.put("label", label); }
    }
    private record SerializedStack(int count, Map<String, String> nbt) {}
    private static final class CachedHandler {
        final LiveStack[] live;
        final Map<Integer, SerializedStack> serialized = new HashMap<>();
        final List<Integer> notifications = new ArrayList<>();
        int saves;
        CachedHandler(int capacity) {
            live = new LiveStack[capacity];
            for (int i = 0; i < capacity; i++) {
                live[i] = new LiveStack(60, "slot-" + i);
                serialized.put(i, snapshot(i));
            }
        }
        SerializedStack snapshot(int index) { return new SerializedStack(live[index].count, Map.copyOf(live[index].nbt)); }
        void onContentsChanged(int index) {
            notifications.add(index);
            SerializedStack actual = snapshot(index);
            if (!actual.equals(serialized.put(index, actual))) saves++;
        }
    }
    /** Models the bounds-guarded direct public callback required by the source checks below. */
    private static void markChanged(CachedHandler handler, int index) {
        if (handler != null && index >= 0 && index < handler.live.length)
            handler.onContentsChanged(index);
    }
    private static void aliasChanged(CachedHandler handler, int index) {
        if (BagFace.isMainFace(index)) markChanged(handler, index - BagFace.MAIN_START);
    }

    @Test void inPlaceMergeNeedsAnExactSlotDirtyCallbackToPersistSixtyToSixtyFour() {
        CachedHandler handler = new CachedHandler(72);
        handler.live[0].count += 4;
        assertEquals(60, handler.serialized.get(0).count(), "in-place grow alone leaves stale serialized NBT");
        markChanged(handler, 0);
        assertEquals(64, handler.serialized.get(0).count());
        assertEquals(60, handler.serialized.get(1).count(), "unrelated slot must not be rewritten");
        assertEquals(List.of(0), handler.notifications);
        assertEquals(1, handler.saves);
        markChanged(handler, 0);
        assertEquals(1, handler.saves, "unchanged per-slot notification does not force another save");
    }
    @Test void dirtyCallbackSerializesFullNbtNotOnlyTheCount() {
        CachedHandler handler = new CachedHandler(3);
        handler.live[1].nbt.put("ForgeCaps", "fixture-full-capability-data");
        handler.live[1].nbt.put("label", "changed-after-merge");
        assertFalse(handler.serialized.get(1).nbt().containsKey("ForgeCaps"));
        markChanged(handler, 1);
        assertEquals("fixture-full-capability-data", handler.serialized.get(1).nbt().get("ForgeCaps"));
        assertEquals("changed-after-merge", handler.serialized.get(1).nbt().get("label"));
        assertEquals(List.of(1), handler.notifications);
        assertEquals("slot-0", handler.serialized.get(0).nbt().get("label"));
    }
    @Test void invalidMissingAndBeyondNativeCapacityTargetsNeverNotify() {
        assertDoesNotThrow(() -> markChanged(null, 0));
        CachedHandler small = new CachedHandler(3);
        markChanged(small, -1); markChanged(small, 3); markChanged(small, Integer.MAX_VALUE);
        assertTrue(small.notifications.isEmpty());
        CachedHandler large = new CachedHandler(BagFace.BAG_SLOTS + 36);
        markChanged(large, large.live.length); markChanged(large, Integer.MAX_VALUE);
        assertTrue(large.notifications.isEmpty());
        markChanged(large, large.live.length - 1);
        assertEquals(List.of(large.live.length - 1), large.notifications);
    }
    @Test void vanillaAliasesMapOneDirtyCellAndIgnoreHotbarArmorAndOffhand() {
        CachedHandler handler = new CachedHandler(72);
        aliasChanged(handler, 9); aliasChanged(handler, 35);
        for (int index : new int[]{-1, 0, 8, 36, 37, 40, 1000}) aliasChanged(handler, index);
        assertEquals(List.of(0, 26), handler.notifications);
        assertEquals(0, handler.saves);
    }
    @Test void productionBridgeUsesExactPublicCallbackWithoutWholeBagRefresh() throws Exception {
        Path root = Path.of("src/main/java/com/bettercontent/betterjournalinventory");
        String container = Files.readString(root.resolve("JournalBagContainer.java"));
        String dirty = container.substring(container.indexOf("public static void markChanged("), container.indexOf("public static ItemStack read("));
        assertTrue(dirty.contains("PortableStorageAccess.resolve(player, PortableStorageAccess.binding(player))"));
        assertTrue(dirty.contains("a.markChanged(index)"));
        String facade = Files.readString(root.resolve("PortableStorageAccess.java"));
        String callback = facade.substring(facade.indexOf("public void markChanged(int index)"));
        assertTrue(callback.contains("!valid(access, index)"));
        assertTrue(callback.contains("access.slots().onContentsChanged(index)"));
        assertTrue(facade.contains("index >= 0 && index < access.slots().getSlots()"));
        for (String forbidden : new String[]{"for (", "while (", "saveInventory(", "setStackInSlot(", "reflect", "refresh"})
            assertFalse(dirty.contains(forbidden), "dirty bridge must not add " + forbidden);
        String slot = Files.readString(root.resolve("JournalBagSlot.java"));
        String changed = slot.substring(slot.indexOf("public void setChanged()"), slot.indexOf("public boolean mayPlace("));
        assertTrue(changed.contains("super.setChanged()"));
        assertTrue(changed.contains("((JournalBagContainer) container).markChanged(getSlotIndex())"));
        String mixin = Files.readString(root.resolve("mixin/InventoryFaceSlotMixin.java"));
        assertTrue(mixin.contains("BagFace.isMainFace(getSlotIndex())"));
        assertTrue(mixin.contains("@Inject(method = \"setChanged\", at = @At(\"HEAD\"))"));
        String alias = mixin.substring(mixin.indexOf("private void journalFaceChanged("), mixin.indexOf("@Inject(method = \"mayPlace\""));
        assertTrue(alias.contains("Inventory inventory = journalFaceInventory()"));
        assertTrue(alias.contains("JournalBagContainer.markChanged(inventory.player, getSlotIndex() - BagFace.MAIN_START)"));
        assertFalse(alias.contains("cancel()"));
    }
}
