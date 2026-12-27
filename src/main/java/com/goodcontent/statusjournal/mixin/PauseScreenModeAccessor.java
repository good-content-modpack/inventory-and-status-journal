package com.goodcontent.statusjournal.mixin;

import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Distinguishes the menu from the small pause indicator shown on focus loss. */
@Mixin(PauseScreen.class)
public interface PauseScreenModeAccessor {
    @Accessor("showPauseMenu") boolean statusjournal$showPauseMenu();
}
