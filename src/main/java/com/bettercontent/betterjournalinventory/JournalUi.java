package com.bettercontent.betterjournalinventory;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Presentation identity only. Native mods own every inventory, action and packet. */
@Mod(JournalUi.ID)
public final class JournalUi {
    public static final String ID = "better_journal_inventory";
    public JournalUi() {
        JournalSounds.SOUNDS.register(FMLJavaModLoadingContext.get().getModEventBus());
        JournalPresentationConfig.register();
    }
}
