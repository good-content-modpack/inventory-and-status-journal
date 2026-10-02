package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.gameplaynotices.BetterUiTheme;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Give Create World's tab header the same paper and ink as the journal pages. */
@Mixin(TabNavigationBar.class)
public abstract class CreateWorldTabBarMixin {
    @Shadow private int width;
    @Shadow @Final private ImmutableList<TabButton> tabButtons;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$renderPaperHeader(GuiGraphics graphics, int mouseX, int mouseY,
                                                           float partialTick, CallbackInfo ci) {
        if (!(Minecraft.getInstance().screen instanceof CreateWorldScreen)) return;
        graphics.fill(0, 0, width, 24, BetterUiTheme.color(0xffede0c1, 0xff182b26));
        graphics.fill(0, 22, width, 24, BetterUiTheme.color(0xff9b8155, 0xffa08055));
        for (TabButton button : tabButtons) button.render(graphics, mouseX, mouseY, partialTick);
        ci.cancel();
    }
}
