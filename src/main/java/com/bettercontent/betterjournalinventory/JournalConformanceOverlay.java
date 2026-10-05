package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.SurfacePlan;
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
 * the procedural classification, journal slot ranges and denylist reason, so
 * "surface X misbehaves" reports are diagnostics instead of guesswork.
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
        JournalMenuAccess access = (JournalMenuAccess) container.getMenu();
        SurfacePlan plan = access.betterjournalinventory$plan();
        int y = 4;
        g.drawString(font, "journal surface: " + (plan == null ? "NOT INSTALLED" : plan.kind().toString())
            + " (" + container.getMenu().getClass().getSimpleName() + ")", 4, y, 0xffffffff, true);
        y += 10;
        if (plan == null) return;
        g.drawString(font, "reason: " + plan.reason(), 4, y, 0xffc4b99e, true);
        y += 10;
        g.drawString(font, "bag " + access.betterjournalinventory$bagStart() + "+" + access.betterjournalinventory$bagCount()
            + "  curios " + access.betterjournalinventory$curiosStart() + "+" + access.betterjournalinventory$curiosCount()
            + "  extras " + access.betterjournalinventory$extrasStart(), 4, y, 0xffc4b99e, true);
        y += 10;
        StringBuilder roles = new StringBuilder("roles:");
        for (var role : plan.roles().values().stream().distinct().toList())
            roles.append(' ').append(role).append('=').append(plan.count(role));
        g.drawString(font, roles.toString(), 4, y, 0xffc4b99e, true);
    }
}
