package com.bettercontent.betterjournalinventory.presentation;

import com.bettercontent.betterjournalinventory.JournalPalette;

/** Pure, deterministic ABGR transform. Alpha and semantic colour survive byte-for-byte. */
public final class NeutralGuiTheme {
    private static final double[] STOPS={0,.25,.50,.78,1};
    private static final int[] COLORS={JournalPalette.BACKGROUND,JournalPalette.BORDER,JournalPalette.SURFACE,JournalPalette.BACKGROUND,JournalPalette.TEXT};
    private NeutralGuiTheme(){}
    public static int transform(int abgr){
        int r=abgr&255,g=(abgr>>>8)&255,b=(abgr>>>16)&255;
        if((abgr>>>24)==0 || Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))>255*.08)return abgr;
        if (JournalPalette.isChromeRgb((r << 16) | (g << 8) | b)) return abgr;
        double l=(.2126*r+.7152*g+.0722*b)/255.;
        int rgb=lookup(l);
        return (abgr&0xff000000)|((rgb&255)<<16)|(rgb&0xff00)|((rgb>>>16)&255);
    }
    public static int lookup(double luminance){
        double l=Math.max(0,Math.min(1,luminance));int i=0;
        while(i<STOPS.length-2 && l>STOPS[i+1])i++;
        double t=(l-STOPS[i])/(STOPS[i+1]-STOPS[i]);int c=0;
        for(int shift:new int[]{16,8,0})c|=((int)Math.round(((COLORS[i]>>>shift)&255)*(1-t)+((COLORS[i+1]>>>shift)&255)*t))<<shift;
        return c;
    }
    public static boolean eligible(String path){
        return path.startsWith("textures/gui/") && path.endsWith(".png")
            && !path.contains("/font/") && !path.contains("/atlas/");
    }
}
