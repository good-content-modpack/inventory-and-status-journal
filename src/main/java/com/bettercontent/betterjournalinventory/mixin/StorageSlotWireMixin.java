package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.WireStacks;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientboundContainerSetSlotPacket.class)
public abstract class StorageSlotWireMixin {
    @Shadow @Final @Mutable private ItemStack itemStack;
    @Inject(method="<init>(IIILnet/minecraft/world/item/ItemStack;)V",at=@At("TAIL"))
    private void betterjournalinventory$safeIdentity(int menu,int state,int slot,ItemStack item,CallbackInfo callback) {
        itemStack=com.bettercontent.betterjournalinventory.StorageNetwork.wireItem(slot,itemStack);
    }
}
