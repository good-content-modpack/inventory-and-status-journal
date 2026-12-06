package com.bettercontent.betterjournalinventory;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.client.gui.CuriosScreen;

@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class BetterPartyJournalClient {
    private static boolean incompatible;

    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof CuriosScreen curios) || incompatible
                || !ModList.get().isLoaded("better_party")) return;
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        try {
            String pkg = "dev.betterparty.client.";
            if (!(boolean) Class.forName(pkg + "PartyHudSettings").getMethod("showInventoryButton").invoke(null)
                    || !(boolean) Class.forName(pkg + "PartyNetworkClient").getMethod("isAvailable").invoke(null)) return;

            // Better Party 1.1.9's native widget reads width, height and getGuiLeft()
            // from an InventoryScreen. Supply geometry only; never open this screen.
            var anchor = new InventoryScreen(player) {
                @Override public int getGuiLeft() { return curios.getGuiLeft(); }
            };
            anchor.width = curios.width;
            anchor.height = curios.height;
            var ctor = Class.forName(pkg + "PartyInventoryButton").getDeclaredConstructor(InventoryScreen.class);
            ctor.setAccessible(true);
            event.addListener((GuiEventListener) ctor.newInstance(anchor));
        } catch (ReflectiveOperationException | RuntimeException ex) {
            incompatible = true;
            LogUtils.getLogger().warn("Could not attach Better Party's inventory button to Curios", ex);
        }
    }
}
