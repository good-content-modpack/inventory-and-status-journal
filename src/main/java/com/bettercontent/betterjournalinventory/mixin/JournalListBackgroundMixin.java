package com.bettercontent.betterjournalinventory.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AbstractSelectionList.class)
public abstract class JournalListBackgroundMixin {
    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;setColor(FFFF)V", ordinal = 0))
    private void betterjournalinventory$readableListBody(GuiGraphics graphics, float red, float green, float blue, float alpha) {
        graphics.setColor(0.65f, 0.65f, 0.65f, alpha);
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;setColor(FFFF)V", ordinal = 2))
    private void betterjournalinventory$readableListBands(GuiGraphics graphics, float red, float green, float blue, float alpha) {
        graphics.setColor(0.75f, 0.75f, 0.75f, alpha);
    }
}
