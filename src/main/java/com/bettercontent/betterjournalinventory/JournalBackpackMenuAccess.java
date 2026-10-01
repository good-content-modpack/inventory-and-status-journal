package com.bettercontent.betterjournalinventory;

import net.minecraft.world.Container;

/** Extra inventory controls attached to an equipped Sophisticated Backpack menu. */
public interface JournalBackpackMenuAccess {
    boolean betterjournalinventory$isUnified();
    int betterjournalinventory$craftResultSlot();
    int betterjournalinventory$craftInputStart();
    int betterjournalinventory$armorStart();
    int betterjournalinventory$offhandSlot();
    boolean betterjournalinventory$craftingChanged(Container container);
}
