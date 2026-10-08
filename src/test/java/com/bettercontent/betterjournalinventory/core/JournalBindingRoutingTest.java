package com.bettercontent.betterjournalinventory.core;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Source ownership regressions complement the real rebind/equipment/count fixtures. */
class JournalBindingRoutingTest {
    private static String source(String name) throws Exception {
        return Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/" + name + ".java"));
    }
    @Test void armorUsesVanillaArmorIndicesWithoutMainAliases() throws Exception {
        String s = source("JournalMenu");
        assertTrue(s.contains("36 + equipment.getIndex()"));
        assertFalse(s.contains("equipment.getIndex() - 2"));
        for (int armorIndex = 0; armorIndex < 4; armorIndex++) {
            int inventoryIndex = 36 + armorIndex;
            assertFalse(BagFace.isMainFace(inventoryIndex));
            assertFalse(BagFace.isVirtual(inventoryIndex));
        }
    }
    @Test void serverLifecycleNotVanillaValidityOwnsReopenAndPlacementRejectsStaleBinding() throws Exception {
        String menu = source("JournalMenu");
        String valid = menu.substring(menu.indexOf("public boolean stillValid"));
        valid = valid.substring(0, valid.indexOf("\n    }"));
        assertTrue(valid.contains("player==owner && player.isAlive() && !player.isRemoved()"));
        assertFalse(valid.contains("binding.equals("), "vanilla close would lose journal reopen intent");
        assertTrue(menu.contains("stillValid(player) && binding.equals(PortableStorageAccess.binding(player))"));
        assertTrue(source("StorageClicks").contains("PortableStorageAccess.binding(player)"));
        String events = source("JournalServerEvents");
        assertTrue(events.contains("closeContainer()"));
        assertTrue(events.contains("JournalUi.open"));
    }
    @Test void nativeSameBagTransfersRejectSelfInsertionAndCountAliasesAgreeBeforeWrites() throws Exception {
        String transfers=source("StorageTransfers");
        assertTrue(transfers.contains("storage.get().item(i)==input"));
        assertTrue(transfers.contains("storage.isEmpty() || sourceInBag"));
        String counts=source("StorageClientNetwork");
        assertTrue(counts.contains("!ids.add(entry.slot())"));
        assertTrue(counts.contains("physical.putIfAbsent(b,entry)"));
        assertTrue(counts.contains("alias.quantity()!=entry.quantity()"));
        assertTrue(counts.indexOf("physical.putIfAbsent") < counts.indexOf("menu.slots.get(entry.slot()).set(item)"));
    }
    @Test void nativeEquippedQuickMoveUsesOrdinaryHotbarNotAliasedBagCells() throws Exception {
        String s=source("SurplusQuickMove");
        assertTrue(s.contains("getContentsUuid().filter(binding.bagId()::equals)"));
        assertTrue(s.contains("!player.isCreative() && !player.isSpectator()"));
        assertTrue(s.contains("target.getSlotIndex()<BagFace.HOTBAR"));
        assertTrue(s.contains("return move(menu,player,source,ordinaryHotbar)"));
        assertTrue(s.contains("Math.min(live.getMaxStackSize(),target.getMaxStackSize(live))"));
    }
    @Test void containerDefaultsParticipateInReobfuscationHierarchy() throws Exception {
        String mixin = source("mixin/InventoryFaceMixin");
        assertTrue(mixin.contains("implements net.minecraft.world.Container"));
        for (String method : new String[]{"int countItem", "boolean hasAnyOf", "boolean hasAnyMatching", "boolean canPlaceItem"})
            assertTrue(mixin.contains("@Override public " + method));
        String build = Files.readString(Path.of("build.gradle.kts"));
        assertTrue(build.contains("verifyRuntimeMappings"));
        assertTrue(build.contains("Missing mapped full-storage Container overrides"));
    }
}
