package com.goodcontent.statusjournal;

import com.goodcontent.statusjournal.mixin.PauseScreenModeAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The title and pause menus wear the journal's dark chrome. The journal UI is dark mode only. */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class MenuJournalChrome {
    private MenuJournalChrome() {}

    private static boolean supported(Screen screen) {
        return screen instanceof TitleScreen || isFullPauseMenu(screen);
    }

    private static boolean isFullPauseMenu(Screen screen) {
        return screen instanceof PauseScreen && screen instanceof PauseScreenModeAccessor menu && menu.statusjournal$showPauseMenu();
    }

    private static boolean paintsButton(Button button) {
        return button.getClass() == Button.class && button.visible && button.getWidth() > 4 && button.getHeight() > 0;
    }

    public static boolean replacesPauseLabel(Screen screen, Button button) {
        return isFullPauseMenu(screen) && paintsButton(button)
                && screen.children().stream().anyMatch(child -> child == button);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void darkenArtwork(ScreenEvent.Render.Post event) {
        if (supported(event.getScreen()))
            event.getGuiGraphics().fill(0, 0, event.getScreen().width, event.getScreen().height, JournalPalette.ARTWORK_OVERLAY);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!supported(screen)) return;
        var graphics = event.getGuiGraphics();
        if (isFullPauseMenu(screen)) {
            for (var child : screen.children()) {
                if (!(child instanceof Button button) || !paintsButton(button)) continue;
                int bx = button.getX(), by = button.getY(), bw = button.getWidth(), bh = button.getHeight();
                graphics.fill(bx, by, bx + bw, by + bh, JournalClient.GREEN);
                graphics.fill(bx, by, bx + bw, by + 2, JournalClient.RULE);
                var font = Minecraft.getInstance().font;
                graphics.enableScissor(bx + 2, by, bx + bw - 2, by + bh);
                try {
                    graphics.drawString(font, button.getMessage(), bx + Math.max(2, (bw - font.width(button.getMessage())) / 2),
                        by + (bh - font.lineHeight) / 2, button.active ? JournalPalette.TEXT : JournalPalette.MUTED_TEXT, false);
                } finally { graphics.disableScissor(); }
            }
            int headingX = screen.width / 2 - 60, headingY = 32;
            graphics.fill(headingX, headingY, headingX + 120, headingY + 20, JournalClient.RULE);
            graphics.fill(headingX + 2, headingY + 2, headingX + 118, headingY + 18, JournalClient.PAPER);
            var font = Minecraft.getInstance().font;
            graphics.drawString(font, screen.getTitle(), screen.width / 2 - font.width(screen.getTitle()) / 2,
                headingY + 6, JournalPalette.HEADING, false);
        }
    }
}
