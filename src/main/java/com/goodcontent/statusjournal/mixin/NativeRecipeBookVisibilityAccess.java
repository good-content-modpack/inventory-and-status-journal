package com.goodcontent.statusjournal.mixin;

import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Instance-local visibility and placement, without writing the player's recipe-book settings. */
@Mixin(RecipeBookComponent.class)
public interface NativeRecipeBookVisibilityAccess {
    @Accessor("visible") void journal$setLocalVisible(boolean visible);
    @Accessor("width") int journal$width();
    @Accessor("xOffset") int journal$xOffset();
}
