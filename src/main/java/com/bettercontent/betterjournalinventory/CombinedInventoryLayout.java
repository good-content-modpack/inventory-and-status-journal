package com.bettercontent.betterjournalinventory;

import java.awt.Rectangle;

/** Geometry only. Native bag grid, scrolling and player slot layout are not replaced. */
public final class CombinedInventoryLayout {
    public static final int EQUIPMENT_WIDTH = 138;
    public static final int EQUIPMENT_HEIGHT = 282;
    public static final int UPGRADE_RESERVE = 140;
    public static final int EQUIPMENT_GUTTER = 20;
    private CombinedInventoryLayout() { }
    public static int nativeLeft(Rectangle center, int nativeWidth) {
        int total = EQUIPMENT_WIDTH + nativeWidth + UPGRADE_RESERVE;
        return center.x + Math.max(0, (center.width - total) / 2) + EQUIPMENT_WIDTH;
    }
    /** Native Curios V2 draws its frame eight pixels left of the first negative slot. */
    public static int nativeDecorationLeft(int guiLeft, int slotX) { return guiLeft + slotX - 8; }
    /** Core's player-position routine assumes its 36 player slots are last, before extra slots. */
    public static int playerLayoutInventorySize(int nativeInventorySize, int equipmentSlots) {
        return nativeInventorySize - equipmentSlots;
    }
    public static int equipmentHeight(int screenHeight) { return screenHeight < 360 ? 220 : EQUIPMENT_HEIGHT; }
    public static int nativeTop(int screenHeight, int nativeHeight) {
        return Math.max(0, (screenHeight - Math.max(equipmentHeight(screenHeight), nativeHeight)) / 2);
    }
    public static Rectangle equipment(int nativeLeft, int nativeTop) {
        return equipment(nativeLeft, nativeTop, 480);
    }
    public static Rectangle equipment(int nativeLeft, int nativeTop, int screenHeight) {
        return new Rectangle(nativeLeft - EQUIPMENT_WIDTH, nativeTop, EQUIPMENT_WIDTH - EQUIPMENT_GUTTER, equipmentHeight(screenHeight));
    }
}
