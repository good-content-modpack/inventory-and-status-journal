package com.bettercontent.betterjournalinventory;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import top.theillusivec4.curios.api.CuriosApi;
import java.util.UUID;

/** Read-only view of the backpack equipped in its dedicated Curios slot. */
final class EquippedBackpackView {
    private static Player cachedPlayer;
    private static Snapshot cachedSnapshot;
    private static boolean cacheValid;
    record Snapshot(ItemStack stack, int storageSlots, int upgradeSlots, IBackpackWrapper wrapper, UUID id) {
        ItemStack storageItem(int index) {
            if (id != null && id.equals(PortableClientState.id()) && index >= 0 && index < PortableClientState.size())
                return PortableClientState.get(index);
            return wrapper != null && index >= 0 && index < wrapper.getInventoryHandler().getSlots()
                ? wrapper.getInventoryHandler().getStackInSlot(index) : ItemStack.EMPTY;
        }
    }

    private EquippedBackpackView() {}

    static void invalidate() { cacheValid = false; cachedPlayer = null; cachedSnapshot = null; }

    static Snapshot of(Player player) {
        if (player == null) return null;
        if (cacheValid && cachedPlayer == player) return cachedSnapshot;
        cachedPlayer = player;
        cacheValid = true;
        cachedSnapshot = CuriosApi.getCuriosInventory(player).resolve()
            .flatMap(curios -> curios.getStacksHandler("better_backpack"))
            .map(back -> {
                ItemStack stack = back.getStacks().getSlots() > 0 ? back.getStacks().getStackInSlot(0) : ItemStack.EMPTY;
                if (!(stack.getItem() instanceof BackpackItem)) return null;
                BackpackItem item = (BackpackItem) stack.getItem();
                IBackpackWrapper wrapper = stack.getCapability(CapabilityBackpackWrapper.getCapabilityInstance()).orElse(null);
                return new Snapshot(stack, item.getNumberOfSlots(), item.getNumberOfUpgradeSlots(), wrapper,
                    wrapper == null ? null : wrapper.getContentsUuid().orElse(null));
            }).orElse(null);
        return cachedSnapshot;
    }
}
