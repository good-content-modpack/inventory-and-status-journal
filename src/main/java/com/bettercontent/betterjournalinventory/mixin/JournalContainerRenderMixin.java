package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.presentation.ContainerThemeContext;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.ForgeHooksClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Render-only wrapper; never replaces the screen/menu or native input dispatch. */
@Mixin(GameRenderer.class)
public abstract class JournalContainerRenderMixin {
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraftforge/client/ForgeHooksClient;drawScreen(Lnet/minecraft/client/gui/screens/Screen;Lnet/minecraft/client/gui/GuiGraphics;IIF)V",remap=false))
    private void journal$render(Screen screen,GuiGraphics graphics,int x,int y,float delta){
        ContainerThemeContext.render(screen,()->ForgeHooksClient.drawScreen(screen,graphics,x,y,delta));
    }
}
