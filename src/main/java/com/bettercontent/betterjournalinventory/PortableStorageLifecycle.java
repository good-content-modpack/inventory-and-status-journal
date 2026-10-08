package com.bettercontent.betterjournalinventory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.CuriosApi;

/** UUID initialization and legacy migration occur only after the server player's Curios is ready. */
@Mod.EventBusSubscriber(modid = JournalUi.ID)
public final class PortableStorageLifecycle {
    private PortableStorageLifecycle() {}
    @SubscribeEvent public static void playerReady(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.isRemoved()) return;
        boolean ready = CuriosApi.getCuriosInventory(player).resolve().flatMap(c -> c.getStacksHandler("better_backpack"))
            .map(h -> h.getStacks().getSlots() > 0).orElse(false);
        if (!ready) return;
        PortableStorageAccess.ensureInitialized(player);
        // Scan the small raw legacy window, not the native bag; empty cells cause no writes.
        // Also absorbs foreign raw-main-array writes instead of letting them become a second store.
        BagFaceBinding.drainLegacy(player.getInventory(), player);
        if (player instanceof PortableCapabilityBridge bridge) bridge.journalRefreshItemCapability();
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof PortableCapabilityBridge bridge) bridge.journalInvalidateItemCapability();
    }
    @SubscribeEvent public static void cloned(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof PortableCapabilityBridge bridge) bridge.journalInvalidateItemCapability();
    }
}
