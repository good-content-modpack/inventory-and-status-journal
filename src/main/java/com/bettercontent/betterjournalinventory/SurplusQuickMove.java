package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.BagFace;
import com.bettercontent.betterjournalinventory.core.SurplusRules;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The tiny quick-move delegation for the surplus block (bag slots 27-71),
 * which the host menu's own quick-move does not know about. Everything else
 * defers to the host menu's vanilla implementation.
 */
public final class SurplusQuickMove {
    private SurplusQuickMove() {}

    public static ItemStack handle(AbstractContainerMenu menu, Player player, int slotId) {
        JournalMenus.SurplusAccess access = JournalMenus.surplus(menu);
        int start = access.betterjournalinventory$surplusStart();
        int count = access.betterjournalinventory$surplusCount();
        if (!SurplusRules.isSurplus(slotId, start, count)) return menu.quickMoveStack(player, slotId);
        Slot source = menu.getSlot(slotId);
        if (!source.mayPickup(player)) return ItemStack.EMPTY;
        Inventory inventory = player.getInventory();
        List<Integer> hotbar = new ArrayList<>(), window = new ArrayList<>();
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (slot.container != inventory) continue;
            if (slot.getSlotIndex() >= 0 && slot.getSlotIndex() < BagFace.HOTBAR) hotbar.add(i);
            else if (slot.getSlotIndex() >= BagFace.MAIN_START && slot.getSlotIndex() < BagFace.MAIN_END) window.add(i);
        }
        return move(menu, player, source, SurplusRules.destinations(hotbar, window));
    }

    private static ItemStack move(AbstractContainerMenu menu, Player player, Slot source, List<Integer> targets) {
        ItemStack live = source.getItem();
        if (live.isEmpty()) return ItemStack.EMPTY;
        ItemStack original = live.copy();
        for (int pass = 0; pass < 2 && !live.isEmpty(); pass++) {
            for (int id : targets) {
                if (live.isEmpty()) break;
                Slot target = menu.getSlot(id);
                if (!target.isActive() || !target.mayPlace(live)) continue;
                ItemStack stored = target.getItem();
                if (pass == 0) {
                    if (stored.isEmpty() || !ItemStack.isSameItemSameTags(stored, live)) continue;
                    int limit = Math.min(target.getMaxStackSize(live), stored.getMaxStackSize());
                    int moved = Math.min(limit - stored.getCount(), live.getCount());
                    if (moved <= 0) continue;
                    stored.grow(moved);
                    live.shrink(moved);
                    target.setChanged();
                } else {
                    if (!stored.isEmpty()) continue;
                    int moved = Math.min(target.getMaxStackSize(live), live.getCount());
                    if (moved <= 0) continue;
                    ItemStack placed = live.copy();
                    placed.setCount(moved);
                    target.set(placed);
                    live.shrink(moved);
                }
            }
        }
        if (live.getCount() == original.getCount()) return ItemStack.EMPTY;
        if (live.isEmpty()) source.setByPlayer(ItemStack.EMPTY);
        else source.setChanged();
        source.onTake(player, live);
        return original;
    }
}
