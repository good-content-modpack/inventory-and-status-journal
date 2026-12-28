package com.goodcontent.statusjournal.mixin;

import com.goodcontent.statusjournal.JournalPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replace Create World's dirt tab sprites with journal-colored tabs. */
@Mixin(TabButton.class)
public abstract class CreateWorldTabButtonMixin extends AbstractWidget {
    protected CreateWorldTabButtonMixin(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }
    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void statusjournal$renderPaperTab(GuiGraphics graphics, int mouseX, int mouseY,
                                                        float partialTick, CallbackInfo ci) {
        if (!(Minecraft.getInstance().screen instanceof CreateWorldScreen)) return;
        TabButton tab = (TabButton) (Object) this;
        int x = tab.getX(), y = tab.getY(), right = x + tab.getWidth(), bottom = y + tab.getHeight();
        boolean selected = tab.isSelected();
        int paper = selected ? JournalPalette.SELECTED_SURFACE : tab.isHoveredOrFocused() ? JournalPalette.HOVER_SURFACE : JournalPalette.SURFACE;
        graphics.fill(x, y, right, bottom, selected ? JournalPalette.SELECTION : JournalPalette.BORDER);
        graphics.fill(x + 2, y + 2, right - 2, bottom - (selected ? 0 : 2), paper);
        if (selected && tab.isFocused()) graphics.fill(x + 2, y + 2, right - 2, y + 3, JournalPalette.TEXT);
        if (right - x > 4) renderScrollingString(graphics, Minecraft.getInstance().font, 2, JournalPalette.TEXT);
        ci.cancel();
    }
}
