package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.PortableCapabilityBridge;
import com.bettercontent.betterjournalinventory.PortablePlayerItemHandler;
import com.bettercontent.betterjournalinventory.PortableStorageAccess;
import com.bettercontent.betterjournalinventory.StorageBinding;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Replaces the existing Forge Player override, not a duplicate AttachCapabilities provider. */
@Mixin(Player.class)
public abstract class PlayerForgeCapabilityMixin implements PortableCapabilityBridge {
    @Unique private StorageBinding journalCapabilityBinding;
    @Unique private LazyOptional<IItemHandler> journalMainCapability;
    @Unique private LazyOptional<IItemHandler> journalJoinedCapability;
    @Unique private PortablePlayerItemHandler journalMainView;
    @Unique private PortablePlayerItemHandler journalJoinedView;

    @Override public void journalInvalidateItemCapability() {
        if (journalMainView != null) journalMainView.invalidate();
        if (journalJoinedView != null) journalJoinedView.invalidate();
        journalMainView = null; journalJoinedView = null;
        if (journalMainCapability != null) journalMainCapability.invalidate();
        if (journalJoinedCapability != null) journalJoinedCapability.invalidate();
        journalMainCapability = null; journalJoinedCapability = null; journalCapabilityBinding = null;
    }
    @Override public void journalRefreshItemCapability() {
        Player player = (Player)(Object)this;
        if (!player.isAlive()) { journalInvalidateItemCapability(); return; }
        StorageBinding current = PortableStorageAccess.binding(player);
        if (current.equals(journalCapabilityBinding)) return;
        journalInvalidateItemCapability();
        journalCapabilityBinding = current;
        PortablePlayerItemHandler main = new PortablePlayerItemHandler(player, current, false);
        PortablePlayerItemHandler joined = new PortablePlayerItemHandler(player, current, true);
        journalMainView = main; journalJoinedView = joined;
        journalMainCapability = LazyOptional.of(() -> main);
        journalJoinedCapability = LazyOptional.of(() -> joined);
    }
    @Inject(method = "getCapability", at = @At("HEAD"), cancellable = true, remap = false)
    private <T> void journalItemCapability(Capability<T> capability, Direction facing, CallbackInfoReturnable<LazyOptional<T>> callback) {
        Player player = (Player)(Object)this;
        if (capability != ForgeCapabilities.ITEM_HANDLER || !player.isAlive()) return;
        // Exact native Forge direction split: null=joined, horizontal=main, vertical=gear unchanged.
        if (facing != null && facing.getAxis().isVertical()) return;
        journalRefreshItemCapability();
        callback.setReturnValue((facing == null ? journalJoinedCapability : journalMainCapability).cast());
    }
}
