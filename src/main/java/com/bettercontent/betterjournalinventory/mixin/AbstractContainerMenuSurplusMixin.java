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
    @Unique private int betterjournalinventory$surplusCount;
    @Unique private int betterjournalinventory$surplusBagStart;
    @Unique private com.bettercontent.betterjournalinventory.StorageBinding betterjournalinventory$binding;

    @Override public int betterjournalinventory$surplusStart() { return betterjournalinventory$surplusStart; }
    @Override public void betterjournalinventory$setSurplusStart(int start) { this.betterjournalinventory$surplusStart = start; }
    @Override public int betterjournalinventory$surplusCount() { return betterjournalinventory$surplusCount; }
    @Override public int betterjournalinventory$surplusBagStart() { return betterjournalinventory$surplusBagStart; }
    @Override public com.bettercontent.betterjournalinventory.StorageBinding betterjournalinventory$binding() { return betterjournalinventory$binding; }
    @Override public void betterjournalinventory$setBinding(com.bettercontent.betterjournalinventory.StorageBinding binding, int bagStart, int count) {
        this.betterjournalinventory$binding = binding;
        this.betterjournalinventory$surplusBagStart = bagStart;
        this.betterjournalinventory$surplusCount = count;
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$nativeStorageClick(int slot, int button, net.minecraft.world.inventory.ClickType type, Player player,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo callback) {
        if (com.bettercontent.betterjournalinventory.StorageClicks.handle((AbstractContainerMenu)(Object)this,slot,button,type,player)) callback.cancel();
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "moveItemStackTo", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$nativeStorageMove(ItemStack stack, int start, int end, boolean reverse,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> callback) {
        AbstractContainerMenu menu=(AbstractContainerMenu)(Object)this;
        Player player=com.bettercontent.betterjournalinventory.StorageTransfers.owner(menu);
        if (player!=null && com.bettercontent.betterjournalinventory.StorageTransfers.binding(menu)!=null)
            callback.setReturnValue(com.bettercontent.betterjournalinventory.StorageTransfers.move(menu,player,stack,start,end,reverse));
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = {"broadcastChanges", "broadcastFullState", "sendAllDataToRemote"}, at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$beginWire(org.spongepowered.asm.mixin.injection.callback.CallbackInfo callback) {
        AbstractContainerMenu menu=(AbstractContainerMenu)(Object)this;
        if (com.bettercontent.betterjournalinventory.StorageNetwork.defer(menu)) { callback.cancel(); return; }
        com.bettercontent.betterjournalinventory.StorageNetwork.beginWire(menu);
    }
    @org.spongepowered.asm.mixin.injection.Inject(method = "sendAllDataToRemote", at = @At("TAIL"))
    private void betterjournalinventory$endInitialWire(org.spongepowered.asm.mixin.injection.callback.CallbackInfo callback) {
        com.bettercontent.betterjournalinventory.StorageNetwork.endWire();
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = {"broadcastChanges", "broadcastFullState"}, at = @At("TAIL"))
    private void betterjournalinventory$fullNativeCounts(org.spongepowered.asm.mixin.injection.callback.CallbackInfo callback) {
        com.bettercontent.betterjournalinventory.StorageNetwork.endWire();
        com.bettercontent.betterjournalinventory.StorageNetwork.sendCounts((AbstractContainerMenu)(Object)this);
    }

    @Redirect(method = "doClick",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack betterjournalinventory$surplusQuickMove(AbstractContainerMenu self, Player player, int slotId) {
        return SurplusQuickMove.handle(self, player, slotId);
    }
}
