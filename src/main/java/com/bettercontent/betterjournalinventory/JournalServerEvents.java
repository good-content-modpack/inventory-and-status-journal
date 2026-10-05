package com.bettercontent.betterjournalinventory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server-side journal slot installation at the deterministic menu lifecycle points. */
@Mod.EventBusSubscriber(modid = JournalUi.ID)
public final class JournalServerEvents {
    private JournalServerEvents() {}

    /** Every opened menu receives its journal slots before its contents are synchronized. */
    @SubscribeEvent
    public static void menuOpened(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        JournalMenuAugmenter.install(player.containerMenu, player);
        JournalMenuAugmenter.drainMainGrid(player);
        player.containerMenu.sendAllDataToRemote();
    }

    /** The persistent player inventory menu is augmented at login on both peers. */
    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        JournalMenuAugmenter.install(player.inventoryMenu, player);
        player.inventoryMenu.sendAllDataToRemote();
    }
}
