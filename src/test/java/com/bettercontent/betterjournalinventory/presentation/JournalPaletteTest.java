package com.bettercontent.betterjournalinventory.presentation;

import com.bettercontent.betterjournalinventory.JournalPalette;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JournalPaletteTest {
    @Test void exactRequestedPalette() {
        assertArrayEquals(new int[]{0xff0d1513,0xff1d2a24,0xffe9f4eb,
            0xff38d996,0xffa9df6b,0xffff9748,0xffefc36a,0xffab8aff,0xff739dff,0xffea7ccb},
            new int[]{JournalPalette.BACKGROUND,JournalPalette.SURFACE,JournalPalette.TEXT,
            JournalPalette.EMERALD,JournalPalette.LIME,JournalPalette.TANGERINE,JournalPalette.AMBER,
            JournalPalette.ULTRAVIOLET,JournalPalette.SAPPHIRE,JournalPalette.ORCHID});
        assertEquals(JournalPalette.SAPPHIRE,JournalPalette.BORDER);
        assertEquals(JournalPalette.ORCHID,JournalPalette.HEADING);
        assertEquals(JournalPalette.ULTRAVIOLET,JournalPalette.SELECTION);
    }
    @Test void bakedButtonAndSlotColorsSurviveBothTextureTransforms() {
        for (int rgb : new int[]{JournalPalette.BACKGROUND, JournalPalette.SURFACE, JournalPalette.BORDER,
                JournalPalette.TEXT, JournalPalette.SELECTION, JournalPalette.HOVER_SURFACE, JournalPalette.SELECTED_SURFACE}) {
            int abgr = 0x80000000 | ((rgb & 255) << 16) | (rgb & 0xff00) | ((rgb >>> 16) & 255);
            assertEquals(abgr, InventoryBackgroundMasks.transform("minecraft:textures/gui/widgets.png", 256, 256, 5, 66, abgr));
            assertEquals(abgr, NeutralGuiTheme.transform(abgr));
        }
    }
    @Test void maskedNativeBackgroundsUseSharedPaletteAndPreserveAlpha() {
        String id="minecraft:textures/gui/container/inventory.png";
        int[] greys={0,100,200,255};
        int[] colors={JournalPalette.BACKGROUND,JournalPalette.SURFACE,JournalPalette.BACKGROUND,JournalPalette.BORDER};
        for(int alpha=1;alpha<=255;alpha++) for(int i=0;i<greys.length;i++) {
            int grey=greys[i], rgb=colors[i];
            int input=(alpha<<24)|(grey<<16)|(grey<<8)|grey;
            int expected=(alpha<<24)|((rgb&255)<<16)|(rgb&0xff00)|((rgb>>>16)&255);
            assertEquals(expected,InventoryBackgroundMasks.transform(id,256,256,40,40,input));
        }
        assertEquals(0x00123456,InventoryBackgroundMasks.transform(id,256,256,40,40,0x00123456));
    }
    @Test void normalAndMutedTextRemainLegibleOnPanelAndControlSurfaces() {
        for(int background:new int[]{JournalPalette.BACKGROUND,JournalPalette.SURFACE,
                JournalPalette.SELECTED_SURFACE,JournalPalette.HOVER_SURFACE}) {
            assertTrue(contrast(JournalPalette.TEXT,background)>=4.5);
            assertTrue(contrast(JournalPalette.MUTED_TEXT,background)>=4.5);
        }
        assertTrue(contrast(JournalPalette.HEADING,JournalPalette.BACKGROUND)>=4.5);
    }
    @Test void overlayAlphaDoesNotChangePaletteRgb() {
        for(int alpha=0;alpha<=255;alpha++) {
            int color=JournalPalette.withAlpha(JournalPalette.SURFACE,alpha);
            assertEquals(alpha,color>>>24);
            assertEquals(JournalPalette.SURFACE&0xffffff,color&0xffffff);
        }
    }
    private static double contrast(int a,int b) {
        double x=luminance(a),y=luminance(b);
        return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);
    }
    private static double luminance(int color) {
        return .2126*linear((color>>>16)&255)+.7152*linear((color>>>8)&255)+.0722*linear(color&255);
    }
    private static double linear(int channel) {
        double c=channel/255.;
        return c<=.04045?c/12.92:Math.pow((c+.055)/1.055,2.4);
    }
}
