package com.bettercontent.betterjournalinventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.common.network.NetworkHandler;
import top.theillusivec4.curios.common.network.client.CPacketOpenCurios;

/** Select native Curios on inventory opening, independently of equipped backpacks. */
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
        // Retain vanilla fallback until the standardized Curios capability is ready.
        boolean ready = NativeEquipmentSchema.TYPES.stream().allMatch(type ->
            handler.get().getStacksHandler(type).map(slots -> slots.getSlots() == 1).orElse(false));
        if (!ready) return;
        NetworkHandler.INSTANCE.sendToServer(new CPacketOpenCurios(ItemStack.EMPTY));
        // Keep the ordinary native screen until the native server open response arrives.
        // A failed request must not leave the player without a usable inventory screen.
    }
}
