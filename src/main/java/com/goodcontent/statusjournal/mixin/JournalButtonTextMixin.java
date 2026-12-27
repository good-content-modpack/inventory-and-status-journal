package com.goodcontent.statusjournal.mixin;

import com.goodcontent.statusjournal.MenuJournalChrome;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Screens that restyle buttons after native rendering must draw each label only once. */
@Mixin(AbstractButton.class)
public abstract class JournalButtonTextMixin {
    @Inject(method = "renderString", at = @At("HEAD"), cancellable = true)
    private void statusjournal$skipNativePauseLabel(GuiGraphics graphics, Font font, int color,
                                                               CallbackInfo ci) {
        if ((Object)this instanceof Button button && MenuJournalChrome.replacesPauseLabel(Minecraft.getInstance().screen, button))
            ci.cancel();
    }
}
