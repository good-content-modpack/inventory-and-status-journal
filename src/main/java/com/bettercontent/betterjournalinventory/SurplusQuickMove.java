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
 * Quick-move delegation for the full native surplus block and native menus
 * exposing the equipped handler twice through storage and player aliases. Everything else
 * defers to the host menu's vanilla implementation.
 */
public final class SurplusQuickMove {
    private SurplusQuickMove() {}

    public static ItemStack handle(AbstractContainerMenu menu, Player player, int slotId) {
        JournalMenus.SurplusAccess access = JournalMenus.surplus(menu);
        int start = access.betterjournalinventory$surplusStart();
        int count = access.betterjournalinventory$surplusCount();
        StorageBinding binding=StorageTransfers.binding(menu);
        if(menu instanceof net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase<?> nativeMenu
            && binding!=null && binding.bagId()!=null
            && nativeMenu.getStorageWrapper().getContentsUuid().filter(binding.bagId()::equals).isPresent()
            && !player.isCreative() && !player.isSpectator() && StorageTransfers.bagIndex(menu,player,slotId)>=0) {
            Slot source=menu.getSlot(slotId);
            if(!source.mayPickup(player))return ItemStack.EMPTY;
            List<Integer> ordinaryHotbar=new ArrayList<>();
            for(int i=0;i<menu.slots.size();i++) {
                Slot target=menu.slots.get(i);
                if(target.container==player.getInventory() && target.getSlotIndex()>=0 && target.getSlotIndex()<BagFace.HOTBAR)
                    ordinaryHotbar.add(i);
            }
            // Native player-main cells alias this very same bag: never self-insert there.
            return move(menu,player,source,ordinaryHotbar);
        }
        if (nativeCraftingInput(menu, player, slotId, access, binding)) {
            return returnCraftingInput(menu, player, slotId, start, count);
        }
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

    /** Only the known native crafting input return route may spill past its original player range. */
    private static boolean nativeCraftingInput(AbstractContainerMenu menu, Player player, int slotId,
            JournalMenus.SurplusAccess access, StorageBinding binding) {
        if (menu.getClass() != net.minecraft.world.inventory.CraftingMenu.class
                || menu.getType() != net.minecraft.world.inventory.MenuType.CRAFTING
                || slotId < 1 || slotId > 9 || player.isCreative() || player.isSpectator()
                || player.containerMenu != menu || StorageTransfers.owner(menu) != player
                || binding == null || binding.bagId() == null || binding.capacity() <= 27
                || access.betterjournalinventory$surplusStart() != 46
                || access.betterjournalinventory$surplusBagStart() != 27
                || access.betterjournalinventory$surplusCount() != binding.capacity() - 27
                || (long) 46 + access.betterjournalinventory$surplusCount() != menu.slots.size()
                || PortableStorageAccess.resolve(player, binding).isEmpty()) return false;
        Slot input = menu.slots.get(slotId);
        if (input.index != slotId || input.getSlotIndex() != slotId - 1
                || !(input.container instanceof net.minecraft.world.inventory.CraftingContainer grid)
                || grid.getContainerSize() != 9) return false;
        for (int id = 10; id < 46; id++) {
            Slot slot = menu.slots.get(id);
            int expected = id < 37 ? id - 1 : id - 37;
            if (slot.index != id || slot.container != player.getInventory()
                    || slot.getSlotIndex() != expected) return false;
        }
        for (int offset = 0; offset < access.betterjournalinventory$surplusCount(); offset++) {
            Slot slot = menu.slots.get(46 + offset);
            if (!(slot instanceof JournalBagSlot)
                    || !(slot.container instanceof JournalBagContainer bag)
                    || slot.index != 46 + offset || slot.getSlotIndex() != 27 + offset
                    || !binding.equals(bag.binding()) || !bag.stillValid(player)) return false;
        }
        return true;
    }

    private static ItemStack returnCraftingInput(AbstractContainerMenu menu, Player player, int slotId,
            int start, int count) {
        Slot source = menu.slots.get(slotId);
        if (!source.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack live = source.getItem();
        if (live.isEmpty()) return ItemStack.EMPTY;
        ItemStack original = live.copy();
        // Keep vanilla's main/hotbar order and bounds before considering actual appended cells.
        StorageTransfers.move(menu, player, live, 10, 46, false);
        if (!live.isEmpty()) StorageTransfers.move(menu, player, live, start, start + count, false);
        if (live.getCount() == original.getCount()) return ItemStack.EMPTY;
        if (live.isEmpty()) source.setByPlayer(ItemStack.EMPTY);
        else source.setChanged();
        source.onTake(player, live);
        return original;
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
                    int moved = Math.min(Math.min(live.getMaxStackSize(),target.getMaxStackSize(live)), live.getCount());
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
