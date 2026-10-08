package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Source guards only; native connection ordering still requires real-client acceptance. */
class NativeEquippedOpenSyncTest {
    private String source(String name) throws Exception {
        return Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/" + name + ".java"));
    }
    @Test void exactNativeConstructorReturnOrdersEquipmentBeforeOpenWithoutFixtureHooks() throws Exception {
        String s=source("mixin/NativeEquippedOpenSyncMixin");
        assertTrue(s.contains("@Mixin(value = BackpackContainer.class, remap = false)"));
        assertTrue(s.contains("<init>(ILnet/minecraft/world/entity/player/Player;Lnet/p3pp3rf1y/sophisticatedbackpacks/common/gui/BackpackContext;)V"));
        assertTrue(s.contains("at = @At(\"RETURN\"), remap = false"));
        assertTrue(s.contains("NativeEquippedOpenSync.sendBeforeOpen((BackpackContainer) (Object) this, player, context)"));
        assertFalse(s.contains("JournalContract"));
        assertFalse(s.contains("openScreen("));
    }
    @Test void onlySameEquippedServerOwnerWithLiveNativeHandlerCanSend() throws Exception {
        String s=source("NativeEquippedOpenSync");
        for(String guard:new String[]{"player instanceof ServerPlayer owner", "owner.level().isClientSide", "context instanceof BackpackContext.Item",
            "context.getType() != BackpackContext.ContextType.ITEM_BACKPACK", "binding.bagId() == null", "binding.capacity() <= 0",
            "PortableStorageAccess.resolve(owner, binding).flatMap(PortableStorageAccess::handler)",
            "menu.getStorageWrapper() != equipped.get().wrapper()", "getContentsUuid().filter(binding.bagId()::equals).isEmpty()",
            "menu.getStorageWrapper().getInventoryHandler() != live.get()", "context.getBackpackWrapper(owner) != menu.getStorageWrapper()"})
            assertTrue(s.contains(guard),guard);
        assertTrue(s.indexOf("return false;")<s.indexOf("new SPacketSyncCurios"));
    }
    @Test void physicalHotbarHeaderUsesExactNativeOwnerAndOrdinaryVanillaUpdateBeforeOpen() throws Exception {
        String s=source("NativeEquippedOpenSync");
        assertTrue(s.contains("physicalIndex>=0 && physicalIndex<9"));
        assertTrue(s.contains("owner.getInventory().getItem(physicalIndex)"));
        assertTrue(s.contains("wrapper==menu.getStorageWrapper() && wrapper.getContentsUuid().isPresent()"));
        assertTrue(s.contains("context.getBackpackWrapper(owner)==wrapper"));
        assertTrue(s.contains("ClientboundContainerSetSlotPacket(-2,0,physicalIndex,physical)"));
        assertFalse(s.contains("broadcastChanges()"));
    }
    @Test void nativeWholeMapOwnerPacketDoesNotTransportOrRepairBackpackContents() throws Exception {
        String s=source("NativeEquippedOpenSync");
        assertTrue(s.contains("new SPacketSyncCurios(owner.getId(), curios.get().getCurios())"));
        assertTrue(s.contains("NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> owner), packet)"));
        for(String forbidden:new String[]{"getBackpackContentsNbt(", "setBackpackContents(", "getOrCreateBackpackContents(", "setContentsUuid(",
            "ensureInitialized(", "setStackInSlot(", "deserializeNBT(", "serializeNBT(", "UUID.randomUUID(", "TRACKING_ENTITY", "Map.of(",
            "Thread.sleep(", "getDeclaredField(", "openScreen("}) assertFalse(s.contains(forbidden),forbidden);
    }
}
