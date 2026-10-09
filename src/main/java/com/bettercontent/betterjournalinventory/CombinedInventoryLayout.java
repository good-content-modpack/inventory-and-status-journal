package com.bettercontent.betterjournalinventory;

import java.awt.Rectangle;

/** Geometry only. Native bag grid, scrolling and player slot layout are not replaced. */
public final class CombinedInventoryLayout {
    public static final int EQUIPMENT_WIDTH = 320;
    public static final int EQUIPMENT_HEIGHT = 128;
    private CombinedInventoryLayout() { }
    public static int nativeLeft(Rectangle center, int nativeWidth) {
        return center.x + (center.width - nativeWidth) / 2;
    }
    /** Native Curios V2 draws its frame eight pixels left of the first negative slot. */
    public static int nativeDecorationLeft(int guiLeft, int slotX) { return guiLeft + slotX - 8; }
    /** Core's player-position routine assumes its 36 player slots are last, before extra slots. */
    public static int playerLayoutInventorySize(int nativeInventorySize, int equipmentSlots) {
        return nativeInventorySize - equipmentSlots;
    }
    public static int equipmentHeight(int screenHeight) { return EQUIPMENT_HEIGHT; }
    public static int nativeAvailableHeight(int height) { return Math.max(132, height - EQUIPMENT_HEIGHT - 24); }
    public static int equipmentLeft(int nativeLeft, int nativeWidth) { return nativeLeft + (nativeWidth - EQUIPMENT_WIDTH) / 2; }
    public static int equipmentTop(int nativeTop, int nativeHeight) { return nativeTop + nativeHeight + 8; }
    public static java.awt.Point equipmentSlot(int index) {
        if (index < 5) return new java.awt.Point(8, 24 + index * 18);
        int curio = index - 5;
        return new java.awt.Point(104 + (curio % 6) * 18, 24 + (curio / 6) * 18);
    }
    public static java.awt.Point craftingSlot(int index) {
        return index == 4 ? new java.awt.Point(286, 33) : new java.awt.Point(228 + (index % 2) * 18, 24 + (index / 2) * 18);
    }
    public static int nativeTop(int screenHeight, int nativeHeight) {
        return Math.max(8, (screenHeight - nativeHeight - EQUIPMENT_HEIGHT - 8) / 2);
    }
    public static Rectangle equipment(int sectionLeft, int sectionTop) {
        return equipment(sectionLeft, sectionTop, 480);
    }
    public static Rectangle equipment(int sectionLeft, int sectionTop, int screenHeight) {
        return new Rectangle(sectionLeft, sectionTop, EQUIPMENT_WIDTH, EQUIPMENT_HEIGHT);
    }
}
