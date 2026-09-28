package com.bettercontent.journalui.mixin;

import com.relyon.configui.client.ConfigurableMainScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the world visible between the three journal pages. */
@Mixin(Screen.class)
public abstract class JournalWorldBackgroundMixin {
    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void journal$worldBetweenPages(GuiGraphics graphics, CallbackInfo ci) {
        if ((Object) this instanceof ConfigurableMainScreen) ci.cancel();
    }
}
