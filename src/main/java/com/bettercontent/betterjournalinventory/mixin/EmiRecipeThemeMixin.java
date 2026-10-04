package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.gameplaynotices.BetterUiTheme;
import dev.emi.emi.runtime.EmiDrawContext;
import dev.emi.emi.screen.RecipeScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Color the recipe view itself while EMI retains its recipe widgets and navigation. */
@Mixin(RecipeScreen.class)
public abstract class EmiRecipeThemeMixin {
    @Redirect(method = "render", at = @At(value = "INVOKE",
        target = "Ldev/emi/emi/EmiRenderHelper;drawNinePatch(Ldev/emi/emi/runtime/EmiDrawContext;Lnet/minecraft/resources/ResourceLocation;IIIIIIII)V", remap = false))
    private void betterjournalinventory$recipePaper(EmiDrawContext context, ResourceLocation texture,
                                                     int x, int y, int width, int height,
                                                     int u, int v, int patch, int scale) {
        int paper = BetterUiTheme.color(0xffefe3c4, 0xff182b26);
        int field = BetterUiTheme.color(0xfff9efd7, 0xff263a30);
        int rule = BetterUiTheme.color(0xffa48657, 0xff987750);
        int fill = u == 0 && v == 0 ? paper : field;
        context.fill(x,y,x+width,y+height,rule);
        if (width > 2 && height > 2) context.fill(x+1,y+1,x+width-1,y+height-1,fill);
    }
}
