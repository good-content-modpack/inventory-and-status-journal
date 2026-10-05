package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.JournalMenuAugmenter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client counterpart of the server install hooks: menus are augmented at the
 * exact points the vanilla protocol creates them, before any content sync is
 * applied, so client and server slot ids always match.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientInstallMixin {
    @Inject(method = "handleLogin", at = @At("TAIL"))
    private void betterjournalinventory$installInventoryMenu(ClientboundLoginPacket packet, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player != null) JournalMenuAugmenter.install(player.inventoryMenu, player);
    }

    @Inject(method = "handleOpenScreen", at = @At("TAIL"))
    private void betterjournalinventory$installOpenedMenu(ClientboundOpenScreenPacket packet, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player != null) JournalMenuAugmenter.install(player.containerMenu, player);
    }
}
