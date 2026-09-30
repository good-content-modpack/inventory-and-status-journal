package com.bettercontent.betterjournalinventory.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Screen.class)
public abstract class JournalDirtBackgroundMixin {
    @Redirect(method = "renderDirtBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;setColor(FFFF)V", ordinal = 0))
    private void betterjournalinventory$paperMenuBackground(GuiGraphics graphics, float red, float green, float blue, float alpha) {
        graphics.setColor(1.0f, 1.0f, 1.0f, alpha);
    }
}
