package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.mixin.MenuSlotAdder;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.common.inventory.CurioSlot;

import java.util.List;

/**
 * Builds the journal menu's fixed curio block on Curios' own {@link CurioSlot}
 * (equip/unequip callbacks and render toggles stay native). Enumeration is
 * deterministic (slot types sorted by name, then index); block positions beyond
 * the player's curios layout are inert dummies, so both peers always append the
 * same slot count.
 */
public final class JournalCurioSlot {
    private JournalCurioSlot() {}

    public static void addBlock(net.minecraft.world.inventory.AbstractContainerMenu menu, Player player, int count) {
        MenuSlotAdder adder = (MenuSlotAdder) menu;
        List<JournalCurioContainer.Ref> refs = JournalCurioContainer.enumerate(player);
        for (int i = 0; i < count; i++) {
            if (i < refs.size()) {
                JournalCurioContainer.Ref ref = refs.get(i);
                var stacks = CuriosApi.getCuriosInventory(player)
                    .map(handler -> handler.getCurios().get(ref.type()))
                    .map(handler -> handler.getStacks()).orElse(null);
                if (stacks != null && ref.index() < stacks.getSlots()) {
                    adder.betterjournalinventory$addSlot(new CurioSlot(player, stacks, ref.index(), ref.type(), 0, 0,
                        CuriosApi.getCuriosInventory(player)
                            .map(handler -> handler.getCurios().get(ref.type()))
                            .map(handler -> handler.getRenders()).orElse(net.minecraft.core.NonNullList.create()),
                        CuriosApi.getCuriosInventory(player)
                            .map(handler -> handler.getCurios().get(ref.type()))
                            .map(handler -> handler.canToggleRendering()).orElse(false)));
                    continue;
                }
            }
            adder.betterjournalinventory$addSlot(inert());
        }
    }

    private static Slot inert() {
        return new Slot(new SimpleContainer(1), 0, -2000, -2000) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
            @Override public boolean isActive() { return false; }
        };
    }
}
