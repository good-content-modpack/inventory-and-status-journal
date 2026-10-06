package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.BagFace;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * The executable inventory-behavior parity contract. {@code /journalparity}
 * drives the journal menu through the REAL vanilla interaction paths
 * ({@code AbstractContainerMenu.clicked}, {@code Inventory.add}, gather and
 * consume) and reports every expected behavior as a machine-readable row, so
 * the pack harness can assert the whole matrix on every run. The probe
 * snapshots the player's storage first and restores it afterwards.
 */
@Mod.EventBusSubscriber(modid = JournalUi.ID)
public final class JournalParityProbe {
    private static final Logger LOGGER = LoggerFactory.getLogger("better_journal_inventory/parity");

    private JournalParityProbe() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("journalparity")
            .requires(source -> source.hasPermission(2))
            .executes(context -> run(context.getSource())));
    }

    private record Row(String name, boolean passed, String detail) {}

    private static int run(CommandSourceStack source) {
        ServerPlayer player = source.getServer().getPlayerList().getPlayers().stream().findFirst().orElse(null);
        if (player == null) {
            LOGGER.info("journal-parity-summary status=failed detail=no-player");
            return 0;
        }
        Inventory inventory = player.getInventory();
        List<ItemStack> snapshot = new ArrayList<>();
        for (int i = 0; i < inventory.items.size(); i++) snapshot.add(inventory.getItem(i).copy());
        List<ItemStack> bagSnapshot = new ArrayList<>();
        JournalBagContainer.handler(player).ifPresent(handler -> {
            for (int i = 0; i < handler.getSlots(); i++) bagSnapshot.add(handler.getStackInSlot(i).copy());
        });

        List<Row> rows = new ArrayList<>();
        boolean addedBag = false;
        top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler bagSlot = null;
        try {
            if (JournalBagContainer.handler(player).isEmpty()) {
                var curios = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player).resolve().orElse(null);
                if (curios != null) {
                    bagSlot = curios.getStacksHandler("better_backpack").orElse(null);
                    if (bagSlot != null && bagSlot.getStacks().getSlots() > 0) {
                        bagSlot.getStacks().setStackInSlot(0, new ItemStack(
                            BuiltInRegistries.ITEM.get(new ResourceLocation("sophisticatedbackpacks", "diamond_backpack"))));
                        addedBag = true;
                    }
                }
            }
            rows.add(new Row("backpack_equipped_precondition",
                JournalBagContainer.handler(player).isPresent(), "addedByProbe=" + addedBag));
            player.closeContainer();
            player.openMenu(new SimpleMenuProvider((id, inv, owner) -> new JournalMenu(id, inv),
                net.minecraft.network.chat.Component.literal("parity")));
            AbstractContainerMenu menu = player.containerMenu;
            if (!(menu instanceof JournalMenu journal)) {
                rows.add(new Row("journal_menu_opens", false, "menu=" + menu.getClass().getName()));
                report(rows);
                return 0;
            }
            rows.add(new Row("journal_menu_opens", true, ""));

            int bagStart = JournalMenu.BAG_START;
            int hotbarStart = JournalMenu.HOTBAR_START;
            int resultSlot = JournalMenu.RESULT;
            int craftSlot = JournalMenu.CRAFT_START;

            // 1. main face maps the bag window
            inventory.setItem(9, new ItemStack(Items.COBBLESTONE, 3));
            boolean mapped = menu.getSlot(bagStart).getItem().is(Items.COBBLESTONE)
                && menu.getSlot(bagStart).getItem().getCount() == 3
                && inventory.getItem(9).getCount() == 3;
            rows.add(new Row("main_face_maps_bag_window", mapped,
                "face=" + inventory.getItem(9) + " window=" + menu.getSlot(bagStart).getItem()));
            inventory.setItem(9, ItemStack.EMPTY);

            // 2. pickup fills hotbar first, then bag (documented order)
            clear(inventory, menu);
            ItemStack overflow = new ItemStack(Items.OAK_LOG, 70);
            boolean added = inventory.add(overflow);
            boolean pickup = added && inventory.getItem(0).getCount() == 64
                && inventory.getItem(1).getCount() == 6;
            rows.add(new Row("pickup_fills_hotbar_then_bag", pickup,
                "hotbar0=" + inventory.getItem(0) + " hotbar1=" + inventory.getItem(1)));

            // 3. pickup overflow returns to the caller (the world)
            clear(inventory, menu);
            fillAll(inventory, menu, Items.STONE);
            ItemStack leftover = new ItemStack(Items.APPLE, 5);
            boolean returned = !inventory.add(leftover) && leftover.getCount() == 5;
            rows.add(new Row("pickup_overflow_returns_to_world", returned, "leftover=" + leftover.getCount()));
            clear(inventory, menu);

            // 4. shift-click bag -> hotbar
            menu.getSlot(bagStart + 5).set(new ItemStack(Items.TORCH, 12));
            menu.setCarried(ItemStack.EMPTY);
            var beforeShift = ledger(menu, inventory);
            menu.clicked(bagStart + 5, 0, ClickType.QUICK_MOVE, player);
            boolean toHotbar = menu.getSlot(bagStart + 5).getItem().isEmpty()
                && inventory.getItem(0).getCount() == 12 && ledger(menu, inventory).equals(beforeShift);
            rows.add(new Row("bag_shift_moves_to_hotbar", toHotbar, "hotbar0=" + inventory.getItem(0)
                + " conserved=" + ledger(menu, inventory).equals(beforeShift)));

            // 5. shift-click hotbar -> bag lands in the nearest free cell
            var beforeBack = ledger(menu, inventory);
            menu.clicked(hotbarStart, 0, ClickType.QUICK_MOVE, player);
            boolean toBag = inventory.getItem(0).isEmpty()
                && menu.getSlot(bagStart).getItem().is(Items.TORCH)
                && ledger(menu, inventory).equals(beforeBack);
            rows.add(new Row("hotbar_shift_moves_to_bag", toBag, "bag0=" + menu.getSlot(bagStart).getItem()));
            clear(inventory, menu);

            // 6. craft result computes (the flagship row)
            menu.setCarried(new ItemStack(Items.OAK_LOG, 1));
            menu.clicked(craftSlot, 0, ClickType.PICKUP, player);
            boolean computes = menu.getSlot(resultSlot).getItem().is(Items.OAK_PLANKS);
            rows.add(new Row("craft_result_computes", computes,
                "result=" + menu.getSlot(resultSlot).getItem()));

            // 7. taking the result consumes the grid
            menu.setCarried(ItemStack.EMPTY);
            menu.clicked(resultSlot, 0, ClickType.PICKUP, player);
            boolean consumed = menu.getCarried().is(Items.OAK_PLANKS)
                && menu.getSlot(craftSlot).getItem().isEmpty();
            rows.add(new Row("craft_take_consumes_grid", consumed,
                "carried=" + menu.getCarried() + " grid=" + menu.getSlot(craftSlot).getItem()));
            menu.setCarried(ItemStack.EMPTY);

            // 8. shift-click on the result lands in the nearest free cell (canvas bug)
            menu.setCarried(new ItemStack(Items.OAK_LOG, 1));
            menu.clicked(craftSlot, 0, ClickType.PICKUP, player);
            menu.setCarried(ItemStack.EMPTY);
            clearStorage(inventory, menu);
            var beforeResult = ledger(menu, inventory);
            menu.clicked(resultSlot, 0, ClickType.QUICK_MOVE, player);
            boolean moved = menu.getSlot(resultSlot).getItem().isEmpty()
                && menu.getSlot(bagStart).getItem().is(Items.OAK_PLANKS)
                && menu.getSlot(bagStart).getItem().getCount() == 4;
            rows.add(new Row("craft_result_shift_moves_output", moved,
                "nearestCell=" + menu.getSlot(bagStart).getItem()
                + " conserved=" + ledger(menu, inventory).equals(beforeResult)));
            clear(inventory, menu);

            // 8b. grid ingredients shift out to the nearest free cell and conserve
            menu.getSlot(craftSlot).set(new ItemStack(Items.TORCH, 6));
            var beforeGrid = ledger(menu, inventory);
            menu.clicked(craftSlot, 0, ClickType.QUICK_MOVE, player);
            boolean nearest = menu.getSlot(bagStart).getItem().is(Items.TORCH)
                && menu.getSlot(bagStart).getItem().getCount() == 6
                && ledger(menu, inventory).equals(beforeGrid);
            rows.add(new Row("grid_shift_lands_in_nearest_cell", nearest,
                "bag0=" + menu.getSlot(bagStart).getItem()));
            clear(inventory, menu);

            // 9. number-key swap with a bag cell
            menu.getSlot(bagStart + 2).set(new ItemStack(Items.TORCH, 7));
            var beforeSwap = ledger(menu, inventory);
            menu.clicked(bagStart + 2, 3, ClickType.SWAP, player);
            boolean swap = inventory.getItem(3).is(Items.TORCH) && menu.getSlot(bagStart + 2).getItem().isEmpty()
                && ledger(menu, inventory).equals(beforeSwap);
            rows.add(new Row("number_key_swaps_with_bag", swap, "hotbar3=" + inventory.getItem(3)));
            clear(inventory, menu);

            // 10. throw drops exactly one item from a bag cell
            menu.getSlot(bagStart + 1).set(new ItemStack(Items.TORCH, 7));
            var beforeThrow = ledger(menu, inventory);
            menu.clicked(bagStart + 1, 0, ClickType.THROW, player);
            var afterThrow = ledger(menu, inventory);
            int lost = beforeThrow.getOrDefault("minecraft:torch", 0) - afterThrow.getOrDefault("minecraft:torch", 0);
            boolean thrown = menu.getSlot(bagStart + 1).getItem().getCount() == 6 && lost == 1;
            rows.add(new Row("throw_drops_from_bag", thrown, "bag1=" + menu.getSlot(bagStart + 1).getItem()
                + " dropped=" + lost));
            clear(inventory, menu);

            // 11. left drag distributes evenly across bag cells
            menu.setCarried(new ItemStack(Items.OAK_LOG, 12));
            var beforeDrag = ledger(menu, inventory);
            int maskStart = AbstractContainerMenu.getQuickcraftMask(0, 0);
            int maskAdd = AbstractContainerMenu.getQuickcraftMask(1, 0);
            int maskEnd = AbstractContainerMenu.getQuickcraftMask(2, 0);
            menu.clicked(bagStart, maskStart, ClickType.QUICK_CRAFT, player);
            menu.clicked(bagStart, maskAdd, ClickType.QUICK_CRAFT, player);
            menu.clicked(bagStart + 1, maskAdd, ClickType.QUICK_CRAFT, player);
            menu.clicked(bagStart + 2, maskAdd, ClickType.QUICK_CRAFT, player);
            menu.clicked(-999, maskEnd, ClickType.QUICK_CRAFT, player);
            boolean dragged = menu.getSlot(bagStart).getItem().getCount() == 4
                && menu.getSlot(bagStart + 1).getItem().getCount() == 4
                && menu.getSlot(bagStart + 2).getItem().getCount() == 4
                && ledger(menu, inventory).equals(beforeDrag);
            rows.add(new Row("drag_distributes_across_bag", dragged,
                "cells=" + menu.getSlot(bagStart).getItem().getCount() + ","
                    + menu.getSlot(bagStart + 1).getItem().getCount() + ","
                    + menu.getSlot(bagStart + 2).getItem().getCount()));

            // 12. double-click collects matching stacks to the cursor
            menu.setCarried(new ItemStack(Items.OAK_LOG, 4));
            var beforeCollect = ledger(menu, inventory);
            menu.clicked(bagStart + 3, 0, ClickType.PICKUP_ALL, player);
            boolean collected = menu.getCarried().getCount() == 16
                && ledger(menu, inventory).equals(beforeCollect);
            rows.add(new Row("double_click_collects", collected, "carried=" + menu.getCarried()));
            menu.setCarried(ItemStack.EMPTY);
            clear(inventory, menu);

            // 13. recipe-book gather and consume reach beyond the 27-slot face
            int capacity = JournalBagContainer.handler(player)
                .map(handler -> Math.min(handler.getSlots(), JournalMenu.BAG_COUNT)).orElse(0);
            int probeSlot = Math.min(40, capacity - 1);
            boolean slotUsable = probeSlot >= BagFace.WINDOW;
            if (slotUsable) menu.getSlot(bagStart + probeSlot).set(new ItemStack(Items.OAK_LOG, 2));
            int found = inventory.findSlotMatchingUnusedItem(new ItemStack(Items.OAK_LOG));
            ItemStack removed = found < 0 ? ItemStack.EMPTY : inventory.removeItem(found, 1);
            boolean gather = slotUsable && found >= BagFace.VIRTUAL_BASE && !removed.isEmpty()
                && menu.getSlot(bagStart + probeSlot).getItem().getCount() == 1;
            rows.add(new Row("recipe_gather_reaches_full_bag", gather,
                "capacity=" + capacity + " probeSlot=" + probeSlot + " found=" + found));

            // 14. closing returns the craft grid (last: it closes the menu)
            clearStorage(inventory, menu);
            menu.setCarried(new ItemStack(Items.OAK_LOG, 1));
            menu.clicked(craftSlot, 0, ClickType.PICKUP, player);
            menu.setCarried(ItemStack.EMPTY);
            menu.removed(player);
            boolean returnedToStorage = menu.getSlot(craftSlot).getItem().isEmpty()
                && (inventory.getItem(0).is(Items.OAK_LOG) || menu.getSlot(bagStart).getItem().is(Items.OAK_LOG));
            rows.add(new Row("close_returns_craft_grid", returnedToStorage, "hotbar0=" + inventory.getItem(0)));
        } catch (Exception e) {
            rows.add(new Row("probe_completed", false, e.toString()));
        } finally {
            restore(inventory, snapshot);
            JournalBagContainer.handler(player).ifPresent(handler -> {
                for (int i = 0; i < handler.getSlots() && i < bagSnapshot.size(); i++)
                    handler.setStackInSlot(i, bagSnapshot.get(i));
            });
            if (addedBag && bagSlot != null && bagSlot.getStacks().getSlots() > 0)
                bagSlot.getStacks().setStackInSlot(0, ItemStack.EMPTY);
        }
        report(rows);
        return rows.stream().allMatch(Row::passed) ? 1 : 0;
    }

    private static void clearStorage(Inventory inventory, AbstractContainerMenu menu) {
        for (int i = 0; i < 9; i++) inventory.setItem(i, ItemStack.EMPTY);
        for (int i = JournalMenu.BAG_START; i < JournalMenu.BAG_START + JournalMenu.BAG_COUNT; i++)
            menu.getSlot(i).set(ItemStack.EMPTY);
        menu.setCarried(ItemStack.EMPTY);
    }

    /** Per-item totals across every visible storage face - nothing may be created or destroyed. */
    private static java.util.Map<String, Integer> ledger(AbstractContainerMenu menu, Inventory inventory) {
        java.util.Map<String, Integer> totals = new java.util.HashMap<>();
        for (int i = 0; i < 9; i++) add(totals, inventory.getItem(i));
        for (int i = JournalMenu.BAG_START; i < JournalMenu.BAG_START + JournalMenu.BAG_COUNT; i++)
            add(totals, menu.getSlot(i).getItem());
        for (int i = JournalMenu.CRAFT_START; i < JournalMenu.HOTBAR_START; i++) add(totals, menu.getSlot(i).getItem());
        add(totals, menu.getCarried());
        return totals;
    }

    private static void add(java.util.Map<String, Integer> totals, ItemStack stack) {
        if (!stack.isEmpty())
            totals.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
    }

    private static void clear(Inventory inventory, AbstractContainerMenu menu) {
        clearStorage(inventory, menu);
        for (int i = JournalMenu.CRAFT_START; i < JournalMenu.HOTBAR_START; i++) menu.getSlot(i).set(ItemStack.EMPTY);
    }

    private static void fillAll(Inventory inventory, AbstractContainerMenu menu, net.minecraft.world.item.Item item) {
        for (int i = 0; i < 9; i++) inventory.setItem(i, new ItemStack(item, 64));
        for (int i = JournalMenu.BAG_START; i < JournalMenu.BAG_START + JournalMenu.BAG_COUNT; i++) {
            Slot slot = menu.getSlot(i);
            if (slot.isActive()) slot.set(new ItemStack(item, 64));
        }
    }

    private static void restore(Inventory inventory, List<ItemStack> snapshot) {
        for (int i = 0; i < snapshot.size() && i < inventory.items.size(); i++) inventory.setItem(i, snapshot.get(i));
    }

    private static void report(List<Row> rows) {
        int passed = 0;
        for (Row row : rows) {
            if (row.passed()) passed++;
            JsonObject line = new JsonObject();
            line.addProperty("row", row.name());
            line.addProperty("status", row.passed() ? "pass" : "fail");
            line.addProperty("detail", row.detail());
            LOGGER.info("journal-parity row {}", line);
        }
        JsonObject summary = new JsonObject();
        summary.addProperty("status", passed == rows.size() ? "passed" : "failed");
        summary.addProperty("passed", passed);
        summary.addProperty("total", rows.size());
        LOGGER.info("journal-parity-summary {}", summary);
    }
}
