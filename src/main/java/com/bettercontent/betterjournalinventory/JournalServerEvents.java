package com.bettercontent.betterjournalinventory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server-side surplus installation at the deterministic menu-open point. */
@Mod.EventBusSubscriber(modid = JournalUi.ID)
public final class JournalServerEvents {
    private JournalServerEvents() {}

    @SubscribeEvent
    public static void menuOpened(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        SurplusInstaller.install(player.containerMenu, player);
        StorageNetwork.opened(player);
    }

    @SubscribeEvent
    public static void tick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (StorageNetwork.timedOut(player.containerMenu)) {
            if(player.containerMenu!=player.inventoryMenu)player.closeContainer();
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("Backpack storage is not synchronized yet; reopen the container after it becomes ready."),false);
            return;
        }
        StorageBinding old=StorageTransfers.binding(player.containerMenu);
        if (old==null || old.equals(PortableStorageAccess.binding(player))) return;
        boolean journal=player.containerMenu instanceof JournalMenu;
        player.closeContainer(); // Normal cursor/grid ownership handling, never redirect old slots.
        if (journal) JournalUi.openJournal(player);
    }
}
