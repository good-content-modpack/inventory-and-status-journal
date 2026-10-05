package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.SurfacePlan;
import com.bettercontent.betterjournalinventory.mixin.MenuSlotAdder;
import com.bettercontent.betterjournalinventory.mixin.StorageExtraSlotAppender;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;

import java.util.List;

/**
 * The single journal-slot installer. Every augmented menu receives its journal
 * slots through this class in a fixed deterministic order, on both logical
 * sides, so the vanilla menu protocol (slot ids) always matches. Interactions
 * then run through vanilla {@code AbstractContainerMenu} click semantics.
 */
public final class JournalMenuAugmenter {
    private JournalMenuAugmenter() {}

    /** Idempotent per menu instance; the plan being set marks the menu as installed. */
    public static void install(AbstractContainerMenu menu, Player player) {
        JournalMenuAccess access = (JournalMenuAccess) menu;
        if (access.betterjournalinventory$plan() != null || player == null) return;
        Inventory inventory = player.getInventory();
        SurfacePlan plan = JournalSurface.classify(menu, inventory);
        if (!plan.augmented()) {
            access.betterjournalinventory$initJournal(plan, -1, 0, -1, 0, -1);
            return;
        }

        int bagStart = -1, bagCount = 0, curiosStart = -1, curiosCount = 0, extrasStart = -1;
        if (menu instanceof BackpackContainer) {
            extrasStart = installBackpackExtras(menu, player);
        } else {
            JournalBagContainer bag = new JournalBagContainer(player);
            bagStart = menu.slots.size();
            bagCount = JournalBagContainer.MAX_BAG_SLOTS;
            for (int i = 0; i < bagCount; i++) {
                Slot slot = new JournalBagSlot(bag, player, i, -2000, -2000);
                ((MenuSlotAdder) menu).betterjournalinventory$addSlot(slot);
            }
            if (menu instanceof InventoryMenu) {
                List<JournalCurioContainer.Ref> refs = JournalCurioContainer.enumerate(player);
                JournalCurioContainer curios = new JournalCurioContainer(player, refs);
                curiosStart = menu.slots.size();
                curiosCount = JournalCurioContainer.MAX_CURIO_SLOTS;
                for (int i = 0; i < curiosCount; i++)
                    ((MenuSlotAdder) menu).betterjournalinventory$addSlot(new Slot(curios, i, -2000, -2000));
            }
        }
        access.betterjournalinventory$initJournal(plan, bagStart, bagCount, curiosStart, curiosCount, extrasStart);
    }

    /**
     * The backpack menu's storage grid is its own; the journal adds the unified
     * craft, armor and offhand controls as real extra slots and renumbers the
     * native upgrade slot ids so the whole slot id space stays consistent
     * (real slots first, upgrades after).
     */
    private static int installBackpackExtras(AbstractContainerMenu menu, Player player) {
        int firstAdded = menu.slots.size();
        StorageExtraSlotAppender appender = (StorageExtraSlotAppender) menu;
        CraftingContainer crafting = new TransientCraftingContainer(menu, 2, 2);
        ResultContainer result = new ResultContainer();
        appender.betterjournalinventory$addExtraSlot(new ResultSlot(player, crafting, result, 0, -2000, -2000));
        for (int i = 0; i < 4; i++)
            appender.betterjournalinventory$addExtraSlot(new Slot(crafting, i, -2000, -2000));
        net.minecraft.world.entity.EquipmentSlot[] armor = {
            net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
            net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
        for (int i = 0; i < armor.length; i++) {
            net.minecraft.world.entity.EquipmentSlot equipment = armor[i];
            appender.betterjournalinventory$addExtraSlot(new Slot(player.getInventory(), 39 - i, -2000, -2000) {
                @Override public boolean mayPlace(ItemStack stack) { return stack.canEquip(equipment, player); }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        appender.betterjournalinventory$addExtraSlot(new Slot(player.getInventory(), 40, -2000, -2000));

        BackpackContainer backpack = (BackpackContainer) menu;
        List<Slot> upgrades = backpack.upgradeSlots;
        for (int i = 0; i < upgrades.size(); i++) upgrades.get(i).index = menu.slots.size() + i;

        ((JournalMenuAccess) menu).betterjournalinventory$initCraft(player, crafting, result, firstAdded);
        return firstAdded;
    }

    /** One-time recovery of items stranded in the inert main grid. */
    public static void drainMainGrid(ServerPlayer player) {
        if (player == null || player.level().isClientSide) return;
        Inventory inventory = player.getInventory();
        for (int i = 9; i < 36; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            ItemStack remainder = PortableBackpack.insert(player, stack.copy());
            if (remainder.getCount() == stack.getCount()) {
                for (int hotbar = 0; hotbar < 9 && !remainder.isEmpty(); hotbar++) {
                    ItemStack slot = inventory.getItem(hotbar);
                    if (slot.isEmpty()) {
                        inventory.setItem(hotbar, remainder);
                        remainder = ItemStack.EMPTY;
                    } else if (ItemStack.isSameItemSameTags(slot, remainder)) {
                        int moved = Math.min(slot.getMaxStackSize() - slot.getCount(), remainder.getCount());
                        slot.grow(moved);
                        remainder.shrink(moved);
                    }
                }
            }
            inventory.setItem(i, remainder);
        }
        inventory.setChanged();
    }
}
