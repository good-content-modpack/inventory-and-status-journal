package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.JournalMenus;
import com.bettercontent.betterjournalinventory.SurplusQuickMove;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Carries the surplus-block marker on every menu and routes the vanilla click
 * path's quick-move through the tiny surplus delegation. All other click
 * semantics stay entirely vanilla.
 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuSurplusMixin implements JournalMenus.SurplusAccess {
    @Unique private int betterjournalinventory$surplusStart = -1;

    @Override public int betterjournalinventory$surplusStart() { return betterjournalinventory$surplusStart; }
    @Override public void betterjournalinventory$setSurplusStart(int start) { this.betterjournalinventory$surplusStart = start; }

    @Redirect(method = "doClick",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack betterjournalinventory$surplusQuickMove(AbstractContainerMenu self, Player player, int slotId) {
        return SurplusQuickMove.handle(self, player, slotId);
    }
}
