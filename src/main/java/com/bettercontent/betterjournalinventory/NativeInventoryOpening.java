package com.bettercontent.betterjournalinventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.network.BackpackOpenMessage;
import net.p3pp3rf1y.sophisticatedbackpacks.network.SBPPacketHandler;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.common.network.NetworkHandler;
import top.theillusivec4.curios.common.network.client.CPacketOpenCurios;

/** Select a native view once on inventory opening; never search or initialize backpack contents. */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class NativeInventoryOpening {
    private NativeInventoryOpening() { }
    @SubscribeEvent public static void opening(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof InventoryScreen)) return;
        var player = Minecraft.getInstance().player;
        if (player == null || player.isCreative() || player.isSpectator()
            || player.containerMenu != player.inventoryMenu || !player.containerMenu.getCarried().isEmpty()) return;
        var handler = CuriosApi.getCuriosInventory(player).resolve();
        if (handler.isEmpty()) return; // native fallback when capability is not ready
        // Require the standardized capability schema before requesting the combined native menu.
        boolean ready = NativeEquipmentSchema.TYPES.stream().allMatch(type ->
            handler.get().getStacksHandler(type).map(slots -> slots.getSlots() == 1).orElse(false));
        if (!ready) return;
        ItemStack bag = handler.get().getStacksHandler("better_backpack")
            .map(slots -> slots.getStacks().getStackInSlot(0)).orElse(ItemStack.EMPTY);
        boolean initialized = bag.getCapability(CapabilityBackpackWrapper.BACKPACK_WRAPPER_CAPABILITY)
            .map(wrapper -> wrapper.getContentsUuid().isPresent()).orElse(false);
        if (initialized) SBPPacketHandler.INSTANCE.sendToServer(new BackpackOpenMessage(0, "better_backpack", "curios"));
        else NetworkHandler.INSTANCE.sendToServer(new CPacketOpenCurios(ItemStack.EMPTY));
        // Keep the ordinary native screen until the native server open response arrives.
        // A failed request must not leave the player without a usable inventory screen.
    }
}
