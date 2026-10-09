package com.bettercontent.nativeinventorytestsupport;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import top.theillusivec4.curios.api.CuriosApi;
import java.util.Optional;
import java.util.UUID;

/** Read-only fixture observation, not a replacement inventory implementation. Never creates a bag UUID. */
public final class FixtureBackpack {
    public record Access(ItemStack stack, IBackpackWrapper wrapper, InventoryHandler slots, UUID id) {}
    public static Optional<Access> equipped(Player player) {
        return CuriosApi.getCuriosInventory(player).resolve()
            .flatMap(curios -> curios.getStacksHandler("better_backpack"))
            .flatMap(slot -> {
                if(slot.getStacks().getSlots()==0)return Optional.empty();
                ItemStack stack=slot.getStacks().getStackInSlot(0);
                IBackpackWrapper wrapper=stack.getCapability(CapabilityBackpackWrapper.getCapabilityInstance()).orElse(null);
                if(wrapper==null)return Optional.empty();
                return wrapper.getContentsUuid().map(id -> new Access(stack,wrapper,wrapper.getInventoryHandler(),id));
            });
    }
}
