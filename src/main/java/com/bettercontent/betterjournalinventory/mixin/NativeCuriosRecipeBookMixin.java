package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.NativeCuriosRecipeBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Curios-only suppression, before native placement and without changing EMI's global action. */
@Mixin(value = {top.theillusivec4.curios.client.gui.CuriosScreen.class, top.theillusivec4.curios.client.gui.CuriosScreenV2.class}, remap = false)
public abstract class NativeCuriosRecipeBookMixin {
    @Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;init(IILnet/minecraft/client/Minecraft;ZLnet/minecraft/world/inventory/RecipeBookMenu;)V", shift = At.Shift.AFTER, remap = true), remap = true, require = 1, allow = 1)
    private void journal$closeBeforePlacement(CallbackInfo ci) {
        NativeCuriosRecipeBook.closeIfVisible(((RecipeUpdateListener) this).getRecipeBookComponent());
    }

    @Inject(method = "init", at = @At("RETURN"), remap = true, require = 1)
    private void journal$hideBookButton(CallbackInfo ci) {
        NativeCuriosRecipeBook.suppressNativeButton((Screen) (Object) this);
    }

    @Redirect(method = {"lambda$init$0", "lambda$init$1"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;toggleVisibility()V", remap = true), require = 1)
    private void journal$blockBookOpening(RecipeBookComponent book) {
        NativeCuriosRecipeBook.closeIfVisible(book);
    }

    @Inject(method = "containerTick", at = @At("RETURN"), remap = true, require = 1, allow = 1)
    private void journal$keepBookClosedAfterTick(CallbackInfo ci) {
        journal$refreshIfReopened();
    }

    @Inject(method = "render", at = @At("HEAD"), remap = true, require = 1, allow = 1)
    private void journal$keepBookClosedBeforeRender(CallbackInfo ci) {
        journal$refreshIfReopened();
    }

    @Unique
    private void journal$refreshIfReopened() {
        Screen screen = (Screen) (Object) this;
        if (NativeCuriosRecipeBook.closeIfVisible(((RecipeUpdateListener) this).getRecipeBookComponent())) {
            // The public native init path clears/rebuilds widgets and emits normal Init events.
            // Closing first prevents recursion and lets Curios own all placement calculations.
            screen.init(Minecraft.getInstance(), screen.width, screen.height);
        }
        NativeCuriosRecipeBook.suppressNativeButton(screen);
    }
}
