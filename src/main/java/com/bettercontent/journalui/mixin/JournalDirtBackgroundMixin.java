package com.bettercontent.journalui.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class JournalDirtBackgroundMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "renderDirtBackground", at = @At("HEAD"), cancellable = true)
    private void journalui$paperMenuBackground(GuiGraphics graphics, CallbackInfo callback) {
        graphics.fill(0, 0, width, height, 0xffede0c1);
        for (int y = 24; y < height; y += 38)
            graphics.fill(16, y, width - 16, y + 1, 0x33a48657);
        callback.cancel();
    }
}
