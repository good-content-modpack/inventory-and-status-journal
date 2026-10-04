package com.bettercontent.betterjournalinventory;

import com.bettercontent.gameplaynotices.BetterUiTheme;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;

/** Theme EMI's own nine-patch atlas without modifying its recipe screen or widgets. */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class EmiRecipeTextureTheme {
    private static final ResourceLocation ATLAS = new ResourceLocation("emi", "textures/gui/background.png");
    private static Boolean installedDark;
    private static boolean dirty = true;

    private EmiRecipeTextureTheme() {}

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        if (recipe(event.getNewScreen())) dirty = true;
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Pre event) {
        if (!recipe(event.getScreen())) return;
        boolean dark = BetterUiTheme.dark();
        if (!dirty && installedDark != null && installedDark == dark) return;
        dirty = false;
        var mc = Minecraft.getInstance();
        var original = mc.getResourceManager().getResource(ATLAS);
        if (original.isEmpty()) return;
        try (var stream = original.get().open(); var source = NativeImage.read(stream)) {
            var recolored = new NativeImage(source.getWidth(),source.getHeight(),true);
            int paper = dark ? 0xff263a30 : 0xffefe3c4;
            int border = dark ? 0xff987750 : 0xffa48657;
            for (int y = 0; y < source.getHeight(); y++) for (int x = 0; x < source.getWidth(); x++) {
                int pixel = source.getPixelRGBA(x,y);
                int alpha = pixel >>> 24;
                if (alpha == 0) { recolored.setPixelRGBA(x,y,0); continue; }
                int luminance = ((pixel & 255) + ((pixel >>> 8) & 255) + ((pixel >>> 16) & 255)) / 3;
                float blend = Math.max(0f,Math.min(1f,(luminance - 45f) / 175f));
                int red = interpolate((border >>> 16) & 255,(paper >>> 16) & 255,blend);
                int green = interpolate((border >>> 8) & 255,(paper >>> 8) & 255,blend);
                int blue = interpolate(border & 255,paper & 255,blend);
                recolored.setPixelRGBA(x,y,alpha << 24 | blue << 16 | green << 8 | red);
            }
            mc.getTextureManager().register(ATLAS,new DynamicTexture(recolored));
            installedDark = dark;
        } catch (IOException error) {
            // The original EMI atlas remains available when a resource pack cannot be read.
        }
    }

    private static boolean recipe(net.minecraft.client.gui.screens.Screen screen) {
        return screen != null && screen.getClass().getName().equals("dev.emi.emi.screen.RecipeScreen");
    }

    private static int interpolate(int start, int end, float ratio) {
        return Math.round(start + (end - start) * ratio);
    }
}
