package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.StorageTransfers;
import com.bettercontent.betterjournalinventory.WireStacks;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Non-authoritative vanilla prediction identity must also fit the vanilla byte-count wire. */
@Mixin(ServerboundContainerClickPacket.class)
public abstract class StoragePredictionWireMixin {
    @Shadow @Final @Mutable private Int2ObjectMap<ItemStack> changedSlots;
    @Inject(method="<init>(IIIILnet/minecraft/world/inventory/ClickType;Lnet/minecraft/world/item/ItemStack;Lit/unimi/dsi/fastutil/ints/Int2ObjectMap;)V",at=@At("TAIL"))
    private void betterjournalinventory$safePrediction(int id,int state,int slot,int button,ClickType type,ItemStack carried,
            Int2ObjectMap<ItemStack> input,CallbackInfo callback) {
        var player=Minecraft.getInstance().player;
        if(player==null || player.containerMenu.containerId!=id || StorageTransfers.binding(player.containerMenu)==null)return;
        var copy=new Int2ObjectOpenHashMap<ItemStack>();
        input.int2ObjectEntrySet().forEach(entry->copy.put(entry.getIntKey(),
            StorageTransfers.bagIndex(player.containerMenu,player,entry.getIntKey())>=0 ? WireStacks.normalized(entry.getValue()) : entry.getValue()));
        changedSlots=copy;
    }
}
