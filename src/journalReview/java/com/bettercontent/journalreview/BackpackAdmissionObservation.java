package com.bettercontent.journalreview;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.common.inventory.DynamicStackHandler;
import java.nio.file.Files;

/** Bounded read/simulated-insert observation of transformed production APIs on a network player. */
final class BackpackAdmissionObservation {
    static void observe(ServerPlayer player) throws Exception {
        Class<?> backpack = Class.forName("net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem");
        var bags = BuiltInRegistries.ITEM.stream().filter(backpack::isInstance).toList();
        var zombie = EntityType.ZOMBIE.create(player.serverLevel());
        if (zombie == null) throw new IllegalStateException("Native mob fixture absent");
        zombie.setCanPickUpLoot(true);
        int failures = bags.size() == 6 ? 0 : 1;
        var rows = new StringBuilder();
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
            var chestplate = new ItemStack(Items.IRON_CHESTPLATE);
            boolean unrelated = chestplate.canEquip(EquipmentSlot.CHEST, player) && player.inventoryMenu.getSlot(6).mayPlace(chestplate);
            if (!unrelated) failures++;
            Files.writeString(JournalReview.root().resolve("backpack-admission.json"),
                "{\"network_player\":\"" + player.getUUID() + "\",\"tier_count\":" + bags.size()
                + ",\"failures\":" + failures + ",\"unrelated_chestplate\":" + unrelated
                + ",\"pointer_input\":false,\"rows\":[" + rows + "]}");
        } finally { zombie.invalidateCaps(); }
    }
    private BackpackAdmissionObservation() {}
}
