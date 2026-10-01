package com.bettercontent.betterjournalinventory.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replace Create World's dirt tab sprites with journal-colored tabs. */
@Mixin(TabButton.class)
public abstract class CreateWorldTabButtonMixin {
    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$renderPaperTab(GuiGraphics graphics, int mouseX, int mouseY,
                                                        float partialTick, CallbackInfo ci) {
        if (!(Minecraft.getInstance().screen instanceof CreateWorldScreen)) return;
        TabButton tab = (TabButton) (Object) this;
        int x = tab.getX(), y = tab.getY(), right = x + tab.getWidth(), bottom = y + tab.getHeight();
        boolean selected = tab.isSelected();
        int paper = selected ? 0xff3f5b4a : tab.isHoveredOrFocused() ? 0xfff3e8ce : 0xffe4d1a9;
        graphics.fill(x, y, right, bottom, 0xff9b8155);
        graphics.fill(x + 2, y + 2, right - 2, bottom - (selected ? 0 : 2), paper);
        int textY = y + (tab.getHeight() - Minecraft.getInstance().font.lineHeight) / 2;
        graphics.drawCenteredString(Minecraft.getInstance().font, tab.getMessage(), x + tab.getWidth() / 2,
            textY, selected ? 0xffefe3c4 : 0xff254637);
        ci.cancel();
    }
}
