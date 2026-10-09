package com.bettercontent.nativeinventorytestsupport.diagnostics;

import com.bettercontent.nativeinventorytestsupport.NativeContract;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fixture-only observation of the real inbound vanilla packets; never cancels or changes them. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class NativeClientPacketMixin {
    @Shadow public ServerPlayer player;
    @Inject(method="handleContainerClick",at=@At("HEAD"),require=1)
    private void nativefixtures$click(ServerboundContainerClickPacket packet,CallbackInfo callback){
        try { NativeContract.observePacket(player,"container_click",packet.getContainerId(),packet.getSlotNum(),packet.getClickType().name()); } catch(Throwable ignored) { /* Native behavior remains untouched; absent evidence fails the fixture. */ }
    }
    @Inject(method="handleUseItem",at=@At("HEAD"),require=1)
    private void nativefixtures$use(ServerboundUseItemPacket packet,CallbackInfo callback){
        try { NativeContract.observePacket(player,"use_item",player.containerMenu.containerId,-1,packet.getHand().name()); } catch(Throwable ignored) { /* Preserve native behavior. */ }
    }
    @Inject(method="handlePlaceRecipe",at=@At("HEAD"),require=1)
    private void nativefixtures$recipe(ServerboundPlaceRecipePacket packet,CallbackInfo callback){
        try { NativeContract.observePacket(player,"place_recipe",packet.getContainerId(),-1,packet.getRecipe().toString()); } catch(Throwable ignored) { /* Preserve native behavior. */ }
    }
}
