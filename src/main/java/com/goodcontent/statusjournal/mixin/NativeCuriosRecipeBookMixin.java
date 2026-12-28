package com.goodcontent.statusjournal.mixin;

import com.goodcontent.statusjournal.NativeCuriosRecipeBook;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Curios-only suppression, before native placement and without changing EMI's global action. */
@Mixin(value = {top.theillusivec4.curios.client.gui.CuriosScreen.class, top.theillusivec4.curios.client.gui.CuriosScreenV2.class}, remap = false)
public abstract class NativeCuriosRecipeBookMixin {
    @Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;init(IILnet/minecraft/client/Minecraft;ZLnet/minecraft/world/inventory/RecipeBookMenu;)V", shift = At.Shift.AFTER, remap = true), remap = true, require = 1, allow = 1)
    private void journal$closeBeforePlacement(CallbackInfo ci) {
        NativeCuriosRecipeBook.hideLocally(((RecipeUpdateListener) this).getRecipeBookComponent());
    }

    // The pinned Curios init methods each construct exactly one ImageButton: the native recipe-book toggle.
    @Redirect(method = "init", at = @At(value = "NEW", target = "(IIIIIIILnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/gui/components/Button$OnPress;)Lnet/minecraft/client/gui/components/ImageButton;", remap = true), remap = true, require = 1, allow = 1)
    private ImageButton journal$hideBookButton(int x, int y, int width, int height, int u, int v, int hoverOffset,
                                               ResourceLocation texture, Button.OnPress action) {
        return NativeCuriosRecipeBook.hideNativeButton(new ImageButton(x, y, width, height, u, v, hoverOffset, texture, action));
    }

    @Redirect(method = {"lambda$init$0", "lambda$init$1"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;toggleVisibility()V", remap = true), require = 1)
    private void journal$blockBookOpening(RecipeBookComponent book) {
        NativeCuriosRecipeBook.hideLocally(book);
    }

    @Redirect(method = "containerTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;tick()V", remap = true), remap = true, require = 1, allow = 1)
    private void journal$keepBookClosedDuringTick(RecipeBookComponent book) {
        // Vanilla tick would mirror the global preference and use setVisible (including a packet).
        NativeCuriosRecipeBook.hideLocally(book);
    }

    @Inject(method = "render", at = @At("HEAD"), remap = true, require = 1, allow = 1)
    private void journal$keepBookClosedBeforeRender(CallbackInfo ci) {
        NativeCuriosRecipeBook.hideLocally(((RecipeUpdateListener) this).getRecipeBookComponent());
    }
}
