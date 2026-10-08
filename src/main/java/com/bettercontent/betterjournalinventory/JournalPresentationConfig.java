package com.bettercontent.betterjournalinventory;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** Client preference only: disabling presentation cannot affect inventory behavior. */
public final class JournalPresentationConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.BooleanValue ENABLED = BUILDER
        .comment("Journal decoration, automatic GUI texture theme and character panels. No inventory effects.")
        .define("enabled", true);
    public static final ForgeConfigSpec SPEC = BUILDER.build();
    private JournalPresentationConfig() {}
    public static void register() { ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, SPEC); }
}
