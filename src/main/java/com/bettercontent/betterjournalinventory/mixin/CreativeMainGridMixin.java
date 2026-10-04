package com.bettercontent.betterjournalinventory.mixin;

import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Creative packets assign slots directly, bypassing Slot.mayPlace. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class CreativeMainGridMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handleSetCreativeModeSlot", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
        shift = At.Shift.AFTER), cancellable = true)
    private void betterjournalinventory$rejectCreativeMainGrid(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
        if (packet.getSlotNum() >= 9 && packet.getSlotNum() < 36) ci.cancel();
    }
}
