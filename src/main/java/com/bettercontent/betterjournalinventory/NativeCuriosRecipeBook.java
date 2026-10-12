package com.bettercontent.betterjournalinventory;

import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import com.bettercontent.betterjournalinventory.mixin.NativeRecipeBookVisibilityAccess;

/** Suppress only native Curios' existing book; vanilla/foreign screens retain pack policy. */
public final class NativeCuriosRecipeBook {
    private NativeCuriosRecipeBook() {}
    public static boolean closeIfVisible(RecipeBookComponent book) {
        if (!book.isVisible()) return false;
        ((NativeRecipeBookVisibilityAccess) book).journal$setVisible(false);
        return true;
    }
    public static void suppressNativeButton(Screen screen) {
        String name = screen.getClass().getName();
        if (!(name.equals("top.theillusivec4.curios.client.gui.CuriosScreen") || name.equals("top.theillusivec4.curios.client.gui.CuriosScreenV2"))
            || !(screen instanceof AbstractContainerScreen<?> nativeScreen)) return;
        // Exact pinned Curios construction; do not hide unrelated images or native controls.
        for (var child : screen.children()) if (child instanceof ImageButton button
            && button.getWidth() == 20 && button.getHeight() == 18
            && button.getX() == nativeScreen.getGuiLeft() + 104 && button.getY() == screen.height / 2 - 22)
        {
            button.visible = false;
            button.active = false;
        }
    }
}
