package com.bettercontent.betterjournalinventory;

import net.minecraft.world.entity.player.Player;

/** Internal constructor-return bridge into the native Core menu reconstruction. */
public interface NativeCombinedMenuHost extends CombinedMenuAccess {
    void journal$attachCombined(Player player);
    boolean journal$identityValid(Player player);
}
