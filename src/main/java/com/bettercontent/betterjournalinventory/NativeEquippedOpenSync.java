package com.bettercontent.betterjournalinventory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.PacketDistributor;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.common.network.NetworkHandler;
import top.theillusivec4.curios.common.network.server.sync.SPacketSyncCurios;

/** Native equipment-header ordering, not an inventory repair or alternate contents transport. */
public final class NativeEquippedOpenSync {
    private NativeEquippedOpenSync() {}

    /**
     * NetworkHooks constructs the server provider BEFORE sending its open-screen packet.
     * A fresh Curios equip in that tick must reach the owner before the native client
     * constructor captures its final wrapper. Use Curios' own complete owner sync: its
     * getSyncTag serializes equipped item tags/capabilities, not BackpackStorage contents.
     */
    public static boolean sendBeforeOpen(BackpackContainer menu, Player player, BackpackContext context) {
        if (!(player instanceof ServerPlayer owner) || owner.level().isClientSide
            || !(context instanceof BackpackContext.Item)
            || context.getType() != BackpackContext.ContextType.ITEM_BACKPACK) return false;
        StorageBinding binding = PortableStorageAccess.binding(owner);
        if (binding.bagId() == null || binding.capacity() <= 0) return false;
        var equipped = PortableBackpack.equipped(owner);
        var live = PortableStorageAccess.resolve(owner, binding).flatMap(PortableStorageAccess::handler);
        if (equipped.isEmpty() || live.isEmpty()
            || !equipped.get().id().equals(binding.bagId())
            || menu.getStorageWrapper() != equipped.get().wrapper()
            || menu.getStorageWrapper().getContentsUuid().filter(binding.bagId()::equals).isEmpty()
            || menu.getStorageWrapper().getInventoryHandler() != live.get()
            || context.getBackpackWrapper(owner) != menu.getStorageWrapper()) return false;
        var curios = CuriosApi.getCuriosInventory(owner).resolve();
        if (curios.isEmpty()) return false;
        // All native Curios entries are necessary: SPacketSyncCurios replaces the whole map.
        // No UUID creation, native contents-root serialization or bespoke client mutation.
        var packet = new SPacketSyncCurios(owner.getId(), curios.get().getCurios());
        NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> owner), packet);
        return true;
    }
}
