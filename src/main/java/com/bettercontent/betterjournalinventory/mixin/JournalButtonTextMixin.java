package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.bettercompatfixes.compat.epicfight.StyleScreen;
import com.bettercontent.betterrpgprogression.client.ui.AutoAllocationScreen;
import com.bettercontent.betterrpgprogression.client.ui.StatsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Screens that restyle buttons after native rendering must draw each label only once. */
@Mixin(AbstractButton.class)
public abstract class JournalButtonTextMixin {
    @Inject(method = "renderString", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$skipNativePauseLabel(GuiGraphics graphics, Font font, int color,
                                                               CallbackInfo ci) {
        if (((Object) this).getClass() != Button.class) return;
        var screen = Minecraft.getInstance().screen;
        if (screen instanceof PauseScreen || screen instanceof DeathScreen || screen instanceof StatsScreen
            || screen instanceof AutoAllocationScreen || screen instanceof StyleScreen) ci.cancel();
    }
}
