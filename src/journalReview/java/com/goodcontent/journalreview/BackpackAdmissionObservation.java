package com.goodcontent.journalreview;

import net.minecraft.core.registries.BuiltInRegistries;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.common.inventory.DynamicStackHandler;

/** Bounded read/simulated-insert observation of transformed production APIs on a network player. */
final class BackpackAdmissionObservation {
    public static final class CompetingAllowListener {
        @net.minecraftforge.eventbus.api.SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
        public void equip(top.theillusivec4.curios.api.event.CurioEquipEvent event) {
            event.setResult(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
        }
    }
    static void observe(ServerPlayer player) throws java.io.IOException {
        var bags = BuiltInRegistries.ITEM.stream().filter(BackpackItem.class::isInstance).toList();
        var chestplate = new ItemStack(Items.IRON_CHESTPLATE);
        if (!player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() || !player.canTakeItem(chestplate)
                || !new EntitySelector.MobCanWearArmorEntitySelector(chestplate).test(player))
            throw new IllegalStateException("Backpack admission needs an empty chest slot and a passing native dispenser control");
        var zombie = EntityType.ZOMBIE.create(player.serverLevel());
        if (zombie == null) throw new IllegalStateException("Native mob fixture absent");
        zombie.setCanPickUpLoot(true);
        int failures = bags.size() == 6 ? 0 : 1;
        var rows = new StringBuilder();
        var baseline = new StringBuilder();
        for (var bag : bags) {
            var stack = new ItemStack(bag);
            var handler = new DynamicStackHandler(1, i -> new SlotContext("better_backpack", player, i, false, true));
            boolean admitted = handler.isItemValid(0, stack) && handler.insertItem(0, stack.copy(), true).isEmpty();
            if (!admitted) failures++;
            if (!baseline.isEmpty()) baseline.append(',');
            baseline.append("{\"item\":\"").append(BuiltInRegistries.ITEM.getKey(bag))
                    .append("\",\"admitted\":").append(admitted).append('}');
        }
        var competitor = new CompetingAllowListener();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(competitor);
        try {
            for (var bag : bags) {
                var stack = new ItemStack(bag);
                boolean armor = false, armorSlot = false;
                for (var slot : EquipmentSlot.values()) if (slot.getType() == EquipmentSlot.Type.ARMOR)
                    armor |= stack.canEquip(slot, player);
                for (int slot = 5; slot <= 8; slot++) armorSlot |= player.inventoryMenu.getSlot(slot).mayPlace(stack);
                boolean dispenser = player.canTakeItem(stack);
                boolean selector = new EntitySelector.MobCanWearArmorEntitySelector(stack).test(player);
                boolean mobArmor = stack.canEquip(EquipmentSlot.CHEST, zombie);
                boolean mobSelector = new EntitySelector.MobCanWearArmorEntitySelector(stack).test(zombie);
                if (armor || armorSlot || dispenser || selector || !mobArmor || !mobSelector) failures++;
                if (!rows.isEmpty()) rows.append(',');
                rows.append("{\"item\":\"").append(BuiltInRegistries.ITEM.getKey(bag))
                    .append("\",\"any_player_armor\":").append(armor)
                    .append(",\"any_native_armor_slot\":").append(armorSlot)
                    .append(",\"player_can_take\":").append(dispenser)
                    .append(",\"player_dispenser_selector\":").append(selector)
                    .append(",\"mob_chest\":").append(mobArmor)
                    .append(",\"mob_dispenser_selector\":").append(mobSelector).append(",\"curios\":[");
                boolean first = true;
                for (String identifier : new String[]{"better_backpack", "back", "body", "curio", "charm", "unknown"})
                    for (boolean cosmetic : new boolean[]{false, true}) for (int index = 0; index < 2; index++) {
                        var handler = new DynamicStackHandler(2, i -> new SlotContext(identifier, player, i, cosmetic, true));
                        var context = new SlotContext(identifier, player, index, cosmetic, true);
                        boolean valid = handler.isItemValid(index, stack);
                        boolean api = CuriosApi.isStackValid(context, stack);
                        int remainder = handler.insertItem(index, stack.copy(), true).getCount();
                        boolean expected = identifier.equals("better_backpack") && index == 0 && !cosmetic;
                        if (valid != expected || api != expected || (remainder == 0) != expected) failures++;
                        if (!first) rows.append(','); first = false;
                        rows.append("{\"slot\":\"").append(identifier).append("\",\"index\":").append(index)
                            .append(",\"cosmetic\":").append(cosmetic).append(",\"handler\":").append(valid)
                            .append(",\"api\":").append(api).append(",\"simulated_remainder\":").append(remainder).append('}');
                    }
                rows.append("]}");
            }
            var nonBackpackRows = new StringBuilder();
            for (var item : new net.minecraft.world.item.Item[]{Items.STICK, Items.IRON_CHESTPLATE}) {
                var stack = new ItemStack(item);
                var handler = new DynamicStackHandler(1, i -> new SlotContext("better_backpack", player, i, false, true));
                var context = new SlotContext("better_backpack", player, 0, false, true);
                boolean valid = handler.isItemValid(0, stack), api = CuriosApi.isStackValid(context, stack);
                int remainder = handler.insertItem(0, stack.copy(), true).getCount();
                if (valid || api || remainder != 1) failures++;
                if (!nonBackpackRows.isEmpty()) nonBackpackRows.append(',');
                nonBackpackRows.append("{\"item\":\"").append(BuiltInRegistries.ITEM.getKey(item))
                    .append("\",\"handler\":").append(valid).append(",\"api\":").append(api)
                    .append(",\"simulated_remainder\":").append(remainder).append('}');
            }
            boolean unrelated = chestplate.canEquip(EquipmentSlot.CHEST, player) && player.inventoryMenu.getSlot(6).mayPlace(chestplate);
            if (!unrelated) failures++;
            boolean unrelatedCurios = new DynamicStackHandler(1, i -> new SlotContext("back", player, i, false, true))
                .isItemValid(0, new ItemStack(Items.STICK));
            if (!unrelatedCurios) failures++;
            ReviewCommands.write(JournalReview.root(), "backpack-admission.json",
                "{\"network_player\":\"" + player.getUUID() + "\",\"tier_count\":" + bags.size()
                + ",\"failures\":" + failures + ",\"unrelated_chestplate\":" + unrelated
                + ",\"unrelated_curios_allow_preserved\":" + unrelatedCurios
                + ",\"competing_listener\":\"ALLOW\",\"pointer_input\":false,\"baseline_functional\":[" + baseline
                + "],\"nonbackpack_functional\":[" + nonBackpackRows + "],\"rows\":[" + rows + "]}");
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(competitor);
            zombie.invalidateCaps();
        }
    }
    private BackpackAdmissionObservation() {}
}
