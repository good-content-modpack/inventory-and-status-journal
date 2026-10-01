package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.JournalBackpackMenuAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Route journal controls through Minecraft's ordinary slot behavior. */
@Mixin(StorageContainerMenuBase.class)
public abstract class JournalBackpackClickMixin {
    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void betterjournalinventory$clickUnifiedSlot(int slotId, int button, ClickType type, Player player, CallbackInfo ci) {
        if (!((Object) this instanceof BackpackContainer bag) ||
            !((JournalBackpackMenuAccess) bag).betterjournalinventory$isUnified()) return;
        if (slotId < 0 || slotId >= bag.slots.size() || bag.upgradeSlots.contains(bag.slots.get(slotId))) return;
        if (type != ClickType.PICKUP || button != 0 && button != 1) return;
        Slot slot = bag.slots.get(slotId);
        ItemStack held = bag.getCarried();
        ItemStack stored = slot.getItem();
        if (held.isEmpty()) {
            if (!stored.isEmpty()) bag.setCarried(slot.safeTake(button == 0 ? stored.getCount() : (stored.getCount() + 1) / 2,
                Integer.MAX_VALUE, player));
        } else if (slot.mayPlace(held)) {
            if (stored.isEmpty() || ItemStack.isSameItemSameTags(stored, held)) {
                bag.setCarried(slot.safeInsert(held, button == 0 ? held.getCount() : 1));
            } else if (slot.mayPickup(player) && held.getCount() <= slot.getMaxStackSize(held)) {
                slot.setByPlayer(held);
                bag.setCarried(stored);
            }
        }
        slot.setChanged();
        ci.cancel();
    }
}
