package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.WireStacks;
import net.minecraft.core.NonNullList;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

@Mixin(ClientboundContainerSetContentPacket.class)
public abstract class StorageContentWireMixin {
    @Shadow @Final @Mutable private List<ItemStack> items;
    @Inject(method="<init>(IILnet/minecraft/core/NonNullList;Lnet/minecraft/world/item/ItemStack;)V",at=@At("TAIL"))
    private void betterjournalinventory$safeIdentities(int menu,int state,NonNullList<ItemStack> input,ItemStack carried,CallbackInfo callback) {
        items=com.bettercontent.betterjournalinventory.StorageNetwork.wireItems(items);
    }
}
