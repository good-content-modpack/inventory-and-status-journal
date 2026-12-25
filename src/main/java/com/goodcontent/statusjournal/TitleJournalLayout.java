package com.goodcontent.statusjournal;

import de.keksuccino.fancymenu.customization.background.backgrounds.image.ImageMenuBackground;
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
        if (layer == null || layer.layoutBase == null) return;
        var cover = layer.getMenuBackgroundByInstanceIdentifier("good_content_journal_cover");
        var frame = TitleCoverFrame.at(screen.width, screen.height, cover instanceof ImageMenuBackground);
        if (cover instanceof ImageMenuBackground image) {
            var texture = image.textureSupplier.get();
            String path = frame.wide() ? "[source:local]/config/fancymenu/assets/journal-title-wide.png"
                    : frame.narrow() ? "[source:local]/config/fancymenu/assets/journal-title-narrow.png"
                    : "[source:local]/config/fancymenu/assets/journal-title.png";
            if (!path.equals(texture.getSourceWithPrefix())) texture.setSource(path);
        }
        for (var element : layer.vanillaWidgetElements) {
            switch (element.getInstanceIdentifier()) {
                case "mc_titlescreen_singleplayer_button" -> place(element, frame, 0);
                case "mc_titlescreen_multiplayer_button" -> place(element, frame, 1);
                case "mc_titlescreen_options_button" -> place(element, frame, 2);
                case "titlescreen_mods_button" -> place(element, frame, 3);
                case "mc_titlescreen_quit_button" -> place(element, frame, 4);
                case "mc_titlescreen_language_button" -> placeIcon(element, frame.left(), frame.iconTop());
                case "mc_titlescreen_accessibility_button" ->
                        placeIcon(element, frame.left() + frame.buttonWidth() - 20, frame.iconTop());
                default -> { }
            }
        }
    }

    private static void place(VanillaWidgetElement element, TitleCoverFrame frame, int row) {
        element.posOffsetX = frame.left();
        element.posOffsetY = frame.rowTop(row);
        element.baseWidth = frame.buttonWidth();
        element.baseHeight = frame.buttonHeight();
    }

    private static void placeIcon(VanillaWidgetElement element, int x, int y) {
        element.posOffsetX = x;
        element.posOffsetY = y;
        element.baseWidth = 20;
        element.baseHeight = 20;
    }
}
