package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.JournalQuickMove;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sophisticated Core replaces vanilla's {@code doClick} body for its storage
 * menus. Its quick-move calls go through the same journal rule table so the
 * backpack behaves like a regular inventory everywhere; upgrade-slot transfers
 * delegate back to the host menu's own rules.
 */
@Mixin(StorageContainerMenuBase.class)
public abstract class StorageMenuJournalMixin {
    @Redirect(method = "doClick",
        at = @At(value = "INVOKE",
            target = "Lnet/p3pp3rf1y/sophisticatedcore/common/gui/StorageContainerMenuBase;quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack betterjournalinventory$journalQuickMove(AbstractContainerMenu self, Player player, int slotId) {
        return JournalQuickMove.handle(self, player, slotId);
    }
}
