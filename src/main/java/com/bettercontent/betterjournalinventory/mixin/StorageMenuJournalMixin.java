package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.SurplusQuickMove;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sophisticated Core replaces vanilla's {@code doClick} body for its storage
 * menus; its quick-move calls go through the same tiny surplus delegation so
 * the appended bag block behaves like normal storage there too. Everything
 * else defers to the host menu's own vanilla-equivalent rules.
 */
@Mixin(StorageContainerMenuBase.class)
public abstract class StorageMenuJournalMixin {
    @Redirect(method = "doClick",
        at = @At(value = "INVOKE",
            target = "Lnet/p3pp3rf1y/sophisticatedcore/common/gui/StorageContainerMenuBase;quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack betterjournalinventory$surplusQuickMove(StorageContainerMenuBase<?> self, Player player, int slotId) {
        return SurplusQuickMove.handle(self, player, slotId);
    }
}
