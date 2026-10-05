package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.JournalRole;
import com.bettercontent.betterjournalinventory.core.SurfacePlan;
import com.bettercontent.betterjournalinventory.core.TransferPlanner;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Journal quick-move execution. The pure rule table lives in
 * {@link TransferPlanner}; this class performs the moves with the exact
 * bookkeeping of vanilla {@code InventoryMenu.quickMoveStack}, so result-slot
 * crafting consumption, achievements and remainder handling behave natively.
 */
public final class JournalQuickMove {
    private JournalQuickMove() {}

    /** Invoked in place of {@code menu.quickMoveStack} from the vanilla click path. */
    public static ItemStack handle(AbstractContainerMenu menu, Player player, int slotId) {
        JournalMenuAccess access = (JournalMenuAccess) menu;
        SurfacePlan plan = access.betterjournalinventory$plan();
        if (plan == null || !plan.augmented() || slotId < 0
            || TransferPlanner.delegatesToHost(plan, slotId)) {
            return menu.quickMoveStack(player, slotId);
        }
        List<Integer> destinations = TransferPlanner.destinations(plan, slotId);
        if (destinations == null || destinations.isEmpty()) return ItemStack.EMPTY;
        Slot source = menu.getSlot(slotId);
        if (!source.mayPickup(player)) return ItemStack.EMPTY;
        return move(menu, player, source, destinations, plan.role(slotId) == JournalRole.CRAFT_RESULT);
    }

    private static ItemStack move(AbstractContainerMenu menu, Player player, Slot source,
                                  List<Integer> destinations, boolean craftResult) {
        ItemStack live = source.getItem();
        if (live.isEmpty()) return ItemStack.EMPTY;
        ItemStack original = live.copy();
        for (int pass = 0; pass < 2 && !live.isEmpty(); pass++) {
            for (int index : destinations) {
                if (live.isEmpty()) break;
                Slot target = menu.getSlot(index);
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
        if (craftResult) source.onQuickCraft(live, original);
        if (live.isEmpty()) source.setByPlayer(ItemStack.EMPTY);
        else source.setChanged();
        source.onTake(player, live);
        if (craftResult && !live.isEmpty()) player.drop(live, false);
        return original;
    }
}
