package com.bettercontent.betterjournalinventory;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** Compatibility preference for optional decoration; essential inventory panels and dark surfaces are unconditional. */
public final class JournalPresentationConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.BooleanValue ENABLED = BUILDER
        .comment("Optional journal decoration/effects. Essential player-inventory panels and dark surfaces remain enabled. No inventory effects.")
        .define("enabled", true);
    public static final ForgeConfigSpec SPEC = BUILDER.build();
    private JournalPresentationConfig() {}
    public static void register() { ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, SPEC); }
}
