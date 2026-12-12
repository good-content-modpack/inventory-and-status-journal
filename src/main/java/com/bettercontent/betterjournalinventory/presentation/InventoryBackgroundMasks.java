package com.bettercontent.betterjournalinventory.presentation;

import com.bettercontent.betterjournalinventory.JournalPalette;

/** Explicit 256px native GUI sheets only. No stitched atlas, icon or arbitrary coloured texture rewrite. */
public final class InventoryBackgroundMasks {
    private InventoryBackgroundMasks() {}
    public static boolean known(String id, int width, int height) {
        if (width != 256 || height != 256) return false;
        return id.equals("minecraft:textures/gui/widgets.png") || id.equals("minecraft:textures/gui/container/inventory.png")
            || id.equals("minecraft:textures/gui/recipe_book.png")
            || id.equals("curios:textures/gui/inventory.png") || id.equals("curios:textures/gui/inventory_revamp.png")
            || id.equals("sophisticatedcore:textures/gui/gui_controls.png")
            || id.equals("sophisticatedcore:textures/gui/slots_background.png")
            || id.matches("sophisticatedcore:textures/gui/storage_background_(9|12)(_wider)?\\.png");
    }
    private static boolean rect(int x,int y,int left,int top,int width,int height) { return x>=left && y>=top && x<left+width && y<top+height; }
    public static boolean background(String id,int x,int y) {
        if (id.equals("minecraft:textures/gui/widgets.png")) return rect(x,y,0,46,200,60);
        if (id.equals("minecraft:textures/gui/container/inventory.png")) return rect(x,y,0,0,176,166) && !rect(x,y,134,24,22,20);
        if (id.equals("minecraft:textures/gui/recipe_book.png")) return rect(x,y,0,0,147,166);
        if (id.equals("curios:textures/gui/inventory.png")) return rect(x,y,0,0,48,156) || rect(x,y,94,0,44,156);
        if (id.equals("curios:textures/gui/inventory_revamp.png")) return rect(x,y,0,0,30,164) || rect(x,y,92,0,30,164);
        if (id.equals("sophisticatedcore:textures/gui/gui_controls.png")) return rect(x,y,128,0,128,256) || rect(x,y,0,0,28,198) || rect(x,y,28,100,99,27) || rect(x,y,28,146,82,56) || rect(x,y,86,25,30,30);
        return id.equals("sophisticatedcore:textures/gui/slots_background.png") || id.matches("sophisticatedcore:textures/gui/storage_background_(9|12)(_wider)?\\.png");
    }
    public static int transform(String id,int width,int height,int x,int y,int abgr) {
        if (!known(id,width,height) || !background(id,x,y) || (abgr>>>24)==0) return abgr;
        int r=abgr&255,g=(abgr>>>8)&255,b=(abgr>>>16)&255;
        if (JournalPalette.isChromeRgb((r << 16) | (g << 8) | b)) return abgr;
        double l=(.2126*r+.7152*g+.0722*b)/255.;
        int rgb=l>.95?JournalPalette.BORDER:l<.12?JournalPalette.BACKGROUND:l<.65?JournalPalette.SURFACE:JournalPalette.BACKGROUND;
        return (abgr&0xff000000)|((rgb&255)<<16)|(rgb&0xff00)|((rgb>>>16)&255);
    }
}
