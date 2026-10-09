package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.NativeCombinedMenuHost;
import com.bettercontent.betterjournalinventory.NativeCombinedScope;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BackpackContainer.class, remap = false)
public abstract class NativeCombinedBackpackMenuMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void journal$attach(int id, Player player, BackpackContext context, CallbackInfo ci) {
        // The native context is assigned only AFTER Core's constructor initializes slots.
        if (NativeCombinedScope.matches(context)) ((NativeCombinedMenuHost) this).journal$attachCombined(player);
    }
    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true, remap = true)
    private void journal$identityValid(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (!((NativeCombinedMenuHost) this).journal$identityValid(player)) cir.setReturnValue(false);
    }
}
