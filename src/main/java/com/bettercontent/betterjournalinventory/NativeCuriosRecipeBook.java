package com.bettercontent.betterjournalinventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import top.theillusivec4.curios.api.CuriosApi;

/** Only restores the existing personal Curios button; other screens retain pack policy. */
public final class NativeCuriosRecipeBook {
    private NativeCuriosRecipeBook() {}
    public static boolean personalScope() {
        var player = Minecraft.getInstance().player;
        if (player == null || player.isCreative() || player.isSpectator()) return false;
        return CuriosApi.getCuriosInventory(player).resolve().map(handler -> NativeEquipmentSchema.TYPES.stream()
            .allMatch(type -> handler.getStacksHandler(type).map(slots -> slots.getSlots() == 1).orElse(false))).orElse(false);
    }
    public static void restoreNativeButton(Screen screen) {
        String name = screen.getClass().getName();
        if (!(name.equals("top.theillusivec4.curios.client.gui.CuriosScreen") || name.equals("top.theillusivec4.curios.client.gui.CuriosScreenV2"))
            || !personalScope() || !(screen instanceof AbstractContainerScreen<?> nativeScreen)) return;
        // Native Curios constructs exactly this ImageButton at this position. FastBench hides it
        // in its normal-priority Init.Post listener; restore only its visibility afterward.
        for (var child : screen.children()) if (child instanceof ImageButton button
            && button.getWidth() == 20 && button.getHeight() == 18
            && button.getX() == nativeScreen.getGuiLeft() + 104 && button.getY() == screen.height / 2 - 22)
            button.visible = true;
    }
}
