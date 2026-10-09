package com.bettercontent.betterjournalinventory;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.common.inventory.CurioSlot;
import java.util.ArrayList;
import java.util.List;

/** Fixed common-side slot order, constructed afresh without borrowing another menu's slots. */
public final class NativeEquipmentSchema {
    public static final List<String> TYPES = List.of("head", "necklace", "body", "hands", "belt", "feet", "ring", "charm", "back", "hook", "water", "better_backpack");
    private NativeEquipmentSchema() { }
    public static List<Slot> create(Player player) {
        var curios = CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if (curios == null || TYPES.stream().anyMatch(type -> curios.getStacksHandler(type).map(h -> h.getSlots() != 1).orElse(true))) return List.of();
        List<Slot> slots = new ArrayList<>();
        // Never opened or assigned to player.containerMenu: only a factory for the actual
        // vanilla/Forge anonymous armor/offhand implementations, not a second live menu.
        InventoryMenu factory = new InventoryMenu(player.getInventory(), !player.level().isClientSide, player);
        slots.addAll(List.copyOf(factory.slots.subList(5, 9)));
        slots.add(factory.slots.get(45));
        factory.slots.clear(); // detach before native Core registers/reindexes these slots
        for (String type : TYPES) {
            var handler = curios.getStacksHandler(type).orElseThrow();
            if (type.equals("better_backpack")) {
                slots.add(new CurioSlot(player, handler.getStacks(), 0, type, -100, -100, handler.getRenders(), handler.canToggleRendering()) {
                    @Override public boolean mayPickup(Player owner) { return false; }
                    @Override public boolean mayPlace(ItemStack stack) { return false; }
                    @Override public boolean allowModification(Player owner) { return false; }
                });
            } else slots.add(new CurioSlot(player, handler.getStacks(), 0, type, -100, -100, handler.getRenders(), handler.canToggleRendering()));
        }
        return List.copyOf(slots);
    }
}
