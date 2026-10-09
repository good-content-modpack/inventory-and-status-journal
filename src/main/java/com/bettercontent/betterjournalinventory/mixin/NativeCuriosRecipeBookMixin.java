package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.NativeCuriosRecipeBook;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keep the two native Curios book buttons genuine without changing EMI's global action. */
@Mixin(value = {top.theillusivec4.curios.client.gui.CuriosScreen.class, top.theillusivec4.curios.client.gui.CuriosScreenV2.class}, remap = false)
public abstract class NativeCuriosRecipeBookMixin {
    @Redirect(method = {"lambda$init$0", "lambda$init$1"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;toggleVisibility()V", remap = true), require = 1)
    private void journal$nativeBookToggle(RecipeBookComponent book) {
        if (NativeCuriosRecipeBook.personalScope()) ((NativeRecipeBookVisibilityAccess) book).journal$setVisible(!book.isVisible());
        else book.toggleVisibility();
    }
}
