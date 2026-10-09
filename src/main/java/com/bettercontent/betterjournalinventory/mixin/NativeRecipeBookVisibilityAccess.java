package com.bettercontent.betterjournalinventory.mixin;

import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Native visibility operation, including vanilla book settings and its existing settings packet. */
@Mixin(RecipeBookComponent.class)
public interface NativeRecipeBookVisibilityAccess {
    @Invoker("setVisible") void journal$setVisible(boolean visible);
}
