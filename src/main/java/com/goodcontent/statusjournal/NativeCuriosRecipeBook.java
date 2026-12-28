package com.goodcontent.statusjournal;

import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import com.goodcontent.statusjournal.mixin.NativeRecipeBookVisibilityAccess;

/** Deactivate only Curios' own book instance and button, never the shared native recipe-book preference. */
public final class NativeCuriosRecipeBook {
    private NativeCuriosRecipeBook() {}

    public static void hideLocally(RecipeBookComponent book) {
        ((NativeRecipeBookVisibilityAccess) book).journal$setLocalVisible(false);
    }

    public static ImageButton hideNativeButton(ImageButton button) {
        button.visible = false;
        button.active = false;
        return button;
    }
}
