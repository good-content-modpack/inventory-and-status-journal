package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.SurplusInstaller;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client counterpart of the server install hook: foreign menus receive their
 * fixed surplus block at the protocol-visible open moment, so client and
 * server slot ids always match.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientInstallMixin {
    @Inject(method = "handleOpenScreen", at = @At("TAIL"))
    private void betterjournalinventory$installSurplus(ClientboundOpenScreenPacket packet, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player != null) SurplusInstaller.install(player.containerMenu, player);
    }
}
