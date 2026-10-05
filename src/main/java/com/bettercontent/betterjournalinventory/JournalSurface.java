package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.SlotRef;
import com.bettercontent.betterjournalinventory.core.SurfacePlan;
import com.bettercontent.betterjournalinventory.core.SurfacePlanner;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Procedural surface classification for real menus: extracts one
 * {@link SlotRef} per slot and delegates the decision to the pure planner.
 * Both logical sides derive the same plan because the extraction reads only
 * structural slot facts.
 */
public final class JournalSurface {
    /**
     * Menu class name fragments that never receive journal slots. Extend here
     * when a modded menu shows ghost-slot or exotic behavior that the
     * classification cannot detect structurally.
     */
    private static final Set<String> DENYLIST = Set.of();

    private JournalSurface() {}

    public static SurfacePlan classify(AbstractContainerMenu menu, Inventory inventory) {
        return SurfacePlanner.plan(menu.getClass().getName(), isJournalSurface(menu),
            extract(menu, inventory), DENYLIST);
    }

    static boolean isJournalSurface(AbstractContainerMenu menu) {
        return menu instanceof net.minecraft.world.inventory.InventoryMenu
            || menu instanceof BackpackContainer;
    }

    static List<SlotRef> extract(AbstractContainerMenu menu, Inventory inventory) {
        List<SlotRef> refs = new ArrayList<>(menu.slots.size());
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            JournalRoleHint hint = hint(menu, i, slot);
            boolean result = slot instanceof ResultSlot || slot.container instanceof ResultContainer;
            if (hint != null) {
                refs.add(SlotRef.of(hint.role(), i));
            } else if (slot.container == inventory) {
                refs.add(new SlotRef(true, slot.getSlotIndex(), i, result, null));
            } else {
                refs.add(new SlotRef(false, -1, i, result, null));
            }
        }
        return refs;
    }

    private record JournalRoleHint(com.bettercontent.betterjournalinventory.core.JournalRole role) {}

    private static JournalRoleHint hint(AbstractContainerMenu menu, int index, Slot slot) {
        if (slot instanceof JournalBagSlot)
            return new JournalRoleHint(com.bettercontent.betterjournalinventory.core.JournalRole.BAG);
        if (slot.container instanceof JournalCurioContainer)
            return new JournalRoleHint(com.bettercontent.betterjournalinventory.core.JournalRole.CURIOS);
        if (menu instanceof BackpackContainer backpack && backpack.isStorageInventorySlot(index))
            return new JournalRoleHint(com.bettercontent.betterjournalinventory.core.JournalRole.BAG);
        if (slot.container instanceof CraftingContainer)
            return new JournalRoleHint(com.bettercontent.betterjournalinventory.core.JournalRole.CRAFT_INPUT);
        return null;
    }
}
