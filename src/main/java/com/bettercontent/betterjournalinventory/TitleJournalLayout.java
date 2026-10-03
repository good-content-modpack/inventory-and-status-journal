package com.bettercontent.betterjournalinventory;

import de.keksuccino.fancymenu.customization.layer.ScreenCustomizationLayerHandler;
import de.keksuccino.fancymenu.customization.element.elements.button.vanillawidget.VanillaWidgetElement;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** Keeps FancyMenu controls on the right page of its cover-scaled artwork. */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class TitleJournalLayout {
    private TitleJournalLayout() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof TitleScreen screen) placeButtons(screen);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeRender(ScreenEvent.Render.Pre event) {
        if (event.getScreen() instanceof TitleScreen screen) placeButtons(screen);
    }

    private static void placeButtons(TitleScreen screen) {
        if (!ModList.get().isLoaded("fancymenu")) return;
        var layer = ScreenCustomizationLayerHandler.getLayerOfScreen(screen);
        if (layer == null) return;
        double scale = Math.max(screen.width / 1440.0, screen.height / 900.0);
        double originX = (screen.width - 1440 * scale) / 2.0;
        double originY = (screen.height - 900 * scale) / 2.0;
        int iconY = screen.width * 10 > screen.height * 18 ? 690 : 760;
        for (var element : layer.vanillaWidgetElements) {
            switch (element.getInstanceIdentifier()) {
                case "mc_titlescreen_singleplayer_button" -> place(element, originX, originY, scale, 800, 380, 520, 48);
                case "mc_titlescreen_multiplayer_button" -> place(element, originX, originY, scale, 800, 450, 520, 48);
                case "mc_titlescreen_options_button" -> place(element, originX, originY, scale, 800, 520, 520, 48);
                case "forge_titlescreen_mods_button" -> place(element, originX, originY, scale, 800, 590, 520, 48);
                case "mc_titlescreen_quit_button" -> place(element, originX, originY, scale, 800, 660, 520, 48);
                case "mc_titlescreen_language_button" -> placeIcon(element, originX, originY, scale, 770, iconY);
                case "mc_titlescreen_accessibility_button" -> placeIcon(element, originX, originY, scale, 1290, iconY);
                default -> { }
            }
        }
    }

    private static void place(VanillaWidgetElement element, double originX, double originY, double scale,
                              int imageX, int imageY, int imageWidth, int imageHeight) {
        int scaledHeight = (int) Math.round(imageHeight * scale);
        int buttonHeight = Math.max(20, Math.min(32, scaledHeight));
        element.posOffsetX = (int) Math.round(originX + imageX * scale);
        element.posOffsetY = (int) Math.round(originY + imageY * scale + (scaledHeight - buttonHeight) / 2.0);
        element.baseWidth = Math.max(20, (int) Math.round(imageWidth * scale));
        element.baseHeight = buttonHeight;
    }

    private static void placeIcon(VanillaWidgetElement element, double originX, double originY,
                                  double scale, int imageX, int imageY) {
        element.posOffsetX = (int) Math.round(originX + (imageX + 20) * scale - 10);
        element.posOffsetY = (int) Math.round(originY + (imageY + 20) * scale - 10);
        element.baseWidth = 20;
        element.baseHeight = 20;
    }
}
