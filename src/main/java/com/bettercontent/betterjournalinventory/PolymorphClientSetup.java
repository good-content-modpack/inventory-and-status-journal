package com.bettercontent.betterjournalinventory;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Keep optional Polymorph client classes unlinked on dedicated servers and without the provider. */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PolymorphClientSetup {
    private PolymorphClientSetup() { }
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            if (ModList.get().isLoaded("polymorph")) PolymorphJournalClient.register();
        });
    }
}
