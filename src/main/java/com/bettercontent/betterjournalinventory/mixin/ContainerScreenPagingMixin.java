package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.ContainerScreenPagingAccess;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import java.util.Set;

@Mixin(AbstractContainerScreen.class)
public abstract class ContainerScreenPagingMixin implements ContainerScreenPagingAccess {
    @Shadow protected Set<Slot> quickCraftSlots;
    @Shadow protected boolean isQuickCrafting;
    @Shadow protected Slot hoveredSlot;
    @Override public void betterjournalinventory$clearPageInput() {
        quickCraftSlots.clear(); isQuickCrafting=false; hoveredSlot=null;
    }
}
