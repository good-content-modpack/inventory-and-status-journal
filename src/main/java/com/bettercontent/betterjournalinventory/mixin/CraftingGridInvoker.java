package com.bettercontent.betterjournalinventory.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes vanilla's own crafting-grid recompute for the journal menu. */
@Mixin(CraftingMenu.class)
public interface CraftingGridInvoker {
    @Invoker("slotChangedCraftingGrid")
    static void betterjournalinventory$recompute(AbstractContainerMenu menu, net.minecraft.world.level.Level level,
                                                 Player player, CraftingContainer craft, ResultContainer result) {
        throw new AssertionError();
    }
}
