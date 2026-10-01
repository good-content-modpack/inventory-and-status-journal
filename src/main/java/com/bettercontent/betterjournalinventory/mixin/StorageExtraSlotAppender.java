package com.bettercontent.betterjournalinventory.mixin;

import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(StorageContainerMenuBase.class)
public interface StorageExtraSlotAppender {
    @Invoker("addExtraSlot") void betterjournalinventory$addExtraSlot(Slot slot);
}
