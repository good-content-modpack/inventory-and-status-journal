package com.bettercontent.betterjournalinventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Toggleable surface conformance overlay (F9 over any container screen): shows
 * the surplus-block install state and menu class so surface reports are
 * diagnostics instead of guesswork.
 */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class JournalConformanceOverlay {
    private static boolean visible;

    private JournalConformanceOverlay() {}

    @SubscribeEvent
    public static void key(ScreenEvent.KeyPressed.Pre event) {
        if (event.getKeyCode() != GLFW.GLFW_KEY_F9) return;
        visible = !visible;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Post event) {
        if (!visible) return;
        Screen screen = event.getScreen();
        GuiGraphics g = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        if (!(screen instanceof AbstractContainerScreen<?> container)) {
            g.drawString(font, "journal surface: not a container screen", 4, 4, 0xffffffff, true);
            return;
        }
        JournalMenus.SurplusAccess access = JournalMenus.surplus(container.getMenu());
        int surplus = access.betterjournalinventory$surplusStart();
        String kind = container instanceof JournalInventoryScreen ? "JOURNAL"
            : surplus >= 0 ? "SURPLUS INSTALLED" : "NATIVE (no surplus)";
        g.drawString(font, "journal surface: " + kind + " (" + container.getMenu().getClass().getSimpleName() + ")",
            4, 4, 0xffffffff, true);
        g.drawString(font, "surplusStart=" + surplus + " slots=" + container.getMenu().slots.size(),
            4, 14, 0xffc4b99e, true);
    }
}
