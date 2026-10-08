package com.bettercontent.betterjournalinventory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.Optional;
import java.util.UUID;

/** The equipped Curios backpack is the sole source of portable storage. */
final class PortableBackpack {
    record Access(ItemStack stack, IBackpackWrapper wrapper, InventoryHandler slots, UUID id) {}

    private PortableBackpack() {}

    static Optional<Access> equipped(Player player) {
        if (player == null) return Optional.empty();
        return CuriosApi.getCuriosInventory(player).resolve()
            .flatMap(curios -> curios.getStacksHandler("better_backpack"))
            .flatMap(slot -> {
                if (slot.getStacks().getSlots() == 0) return Optional.empty();
                ItemStack stack = slot.getStacks().getStackInSlot(0);
                if (!(stack.getItem() instanceof BackpackItem)) return Optional.empty();
                IBackpackWrapper wrapper = stack.getCapability(CapabilityBackpackWrapper.getCapabilityInstance()).orElse(null);
                if (wrapper == null) return Optional.empty();
                UUID id = wrapper.getContentsUuid().orElse(null);
                return id == null ? Optional.empty() : Optional.of(new Access(stack, wrapper, wrapper.getInventoryHandler(), id));
            });
    }

    /** Called only by the explicit server lifecycle after Curios has finished loading. */
    static void ensureInitialized(Player player) {
        if (!(player instanceof ServerPlayer)) return;
        CuriosApi.getCuriosInventory(player).resolve().flatMap(curios -> curios.getStacksHandler("better_backpack"))
            .ifPresent(slot -> {
                if (slot.getStacks().getSlots() == 0) return;
                ItemStack stack = slot.getStacks().getStackInSlot(0);
                if (!(stack.getItem() instanceof BackpackItem)) return;
                IBackpackWrapper wrapper = stack.getCapability(CapabilityBackpackWrapper.getCapabilityInstance()).orElse(null);
                if (wrapper != null && wrapper.getContentsUuid().isEmpty()) {
                    wrapper.setContentsUuid(UUID.randomUUID());
                    slot.getStacks().setStackInSlot(0, stack);
                }
            });
    }

    static ItemStack insert(ServerPlayer player, ItemStack input) {
        ItemStack remainder = input.copy();
        var access = PortableStorageAccess.resolve(player, PortableStorageAccess.binding(player));
        if (access.isPresent()) for (int i = 0; i < access.get().capacity() && !remainder.isEmpty(); i++)
            remainder = access.get().insert(i, remainder, false);
        return remainder;
    }
}
