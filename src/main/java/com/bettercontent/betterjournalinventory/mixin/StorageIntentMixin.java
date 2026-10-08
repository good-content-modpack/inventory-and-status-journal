package com.bettercontent.betterjournalinventory.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class StorageIntentMixin {
    @Inject(method="handlePlaceRecipe",at=@At("HEAD"))
    private void betterjournalinventory$recipeIntent(int menu,net.minecraft.world.item.crafting.Recipe<?> recipe,boolean all,CallbackInfo callback) {
        com.bettercontent.betterjournalinventory.StorageClientNetwork.noteIntent(menu);
    }
    @Inject(method="handleInventoryMouseClick",at=@At("HEAD"))
    private void betterjournalinventory$intent(int menu,int slot,int button,ClickType type,Player player,CallbackInfo callback) {
        com.bettercontent.betterjournalinventory.StorageClientNetwork.noteIntent(menu);
    }
}
