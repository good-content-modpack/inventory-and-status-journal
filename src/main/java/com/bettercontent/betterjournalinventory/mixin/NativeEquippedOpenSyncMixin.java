package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.NativeEquippedOpenSync;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Send native owner equipment headers before NetworkHooks sends the native open screen. */
@Mixin(value = BackpackContainer.class, remap = false)
public abstract class NativeEquippedOpenSyncMixin {
    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Player;Lnet/p3pp3rf1y/sophisticatedbackpacks/common/gui/BackpackContext;)V",
        at = @At("RETURN"), remap = false)
    private void journalSyncEquippedHeaderBeforeOpen(int id, Player player, BackpackContext context, CallbackInfo ci) {
        NativeEquippedOpenSync.sendBeforeOpen((BackpackContainer) (Object) this, player, context);
    }
}
