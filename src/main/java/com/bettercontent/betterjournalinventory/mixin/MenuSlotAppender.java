package com.bettercontent.betterjournalinventory.mixin;

import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerMenu.class)
public interface MenuSlotAppender {
    @Invoker("clearContainer") void betterjournalinventory$clearContainer(net.minecraft.world.entity.player.Player player,
        net.minecraft.world.Container container);
}
