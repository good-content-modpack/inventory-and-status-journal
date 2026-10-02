package com.bettercontent.betterjournalinventory;

import com.bettercontent.gameplaynotices.BetterUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** The title and pause menus share the journal's persistent light/dark switch. */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class MenuThemeToggle {
    private MenuThemeToggle() {}

    private static boolean supported(Screen screen) {
        return screen instanceof TitleScreen || screen instanceof PauseScreen;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void darkenArtwork(ScreenEvent.Render.Post event) {
        if (supported(event.getScreen()) && BetterUiTheme.dark())
            event.getGuiGraphics().fill(0, 0, event.getScreen().width, event.getScreen().height, 0x5907110b);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!supported(screen)) return;
        JournalClient.refreshTheme();
        int x = screen.width - 106, y = 8;
        var graphics = event.getGuiGraphics();
        if (screen instanceof PauseScreen) {
            for (var child : screen.children()) {
                if (!(child instanceof Button button) || button.getClass() != Button.class || !button.visible) continue;
                int bx = button.getX(), by = button.getY(), bw = button.getWidth(), bh = button.getHeight();
                graphics.fill(bx, by, bx + bw, by + bh, JournalClient.GREEN);
                graphics.fill(bx, by, bx + bw, by + 2, JournalClient.RULE);
                var font = Minecraft.getInstance().font;
                graphics.drawString(font, button.getMessage(), bx + (bw - font.width(button.getMessage())) / 2,
                    by + (bh - font.lineHeight) / 2, 0xfff9efd7, false);
            }
            int headingX = screen.width / 2 - 60, headingY = 32;
            graphics.fill(headingX, headingY, headingX + 120, headingY + 20, JournalClient.RULE);
            graphics.fill(headingX + 2, headingY + 2, headingX + 118, headingY + 18, JournalClient.PAPER);
            var font = Minecraft.getInstance().font;
            graphics.drawString(font, screen.getTitle(), screen.width / 2 - font.width(screen.getTitle()) / 2,
                headingY + 6, JournalClient.INK, false);
        }
        graphics.fill(x, y, x + 98, y + 21, JournalClient.RULE);
        graphics.fill(x + 2, y + 2, x + 96, y + 19, JournalClient.PAPER);
        String label = BetterUiTheme.dark() ? "LIGHT MODE" : "DARK MODE";
        graphics.drawString(Minecraft.getInstance().font, label,
            x + (98 - Minecraft.getInstance().font.width(label)) / 2, y + 6, JournalClient.INK, false);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        if (!supported(screen) || event.getButton() != 0) return;
        double x = event.getMouseX(), y = event.getMouseY();
        if (x < screen.width - 106 || x >= screen.width - 8 || y < 8 || y >= 29) return;
        BetterUiTheme.toggle();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.9f, 0.26f));
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void key(ScreenEvent.KeyPressed.Pre event) {
        Screen screen = event.getScreen();
        if (event.getKeyCode() != GLFW.GLFW_KEY_F8 || !(supported(screen) || screen instanceof JournalInventoryScreen
                || screen instanceof JournalBackpackScreen)) return;
        BetterUiTheme.toggle();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.9f, 0.26f));
        event.setCanceled(true);
    }
}
