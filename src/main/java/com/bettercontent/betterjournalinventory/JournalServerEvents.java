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
    }
}
