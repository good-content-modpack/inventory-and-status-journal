package com.bettercontent.betterjournalinventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.ICuriosMenu;
import top.theillusivec4.curios.common.network.NetworkHandler;
import top.theillusivec4.curios.common.network.client.CPacketOpenCurios;

/** Select native Curios directly, independently of equipped backpacks. Never predict a menu. */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class NativeInventoryOpening {
    private static final NativeOpenRequest REQUEST = new NativeOpenRequest();
    private static Object connection, playerIdentity, levelIdentity;
    private static boolean fallback;
    private static Screen origin;
    private NativeInventoryOpening() { }

    private static void observeContext(Minecraft mc) {
        if (connection != mc.getConnection()) {
            REQUEST.reset(); // a different connection cannot deliver this connection's reply
            origin = null;
        } else if (playerIdentity != mc.player || levelIdentity != mc.level) {
            REQUEST.abandon(); // same connection may still deliver an old untagged reply
            origin = null;
        }
        connection = mc.getConnection();
        playerIdentity = mc.player;
        levelIdentity = mc.level;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void opening(ScreenEvent.Opening event) {
        var mc = Minecraft.getInstance();
        observeContext(mc);
        if (fallback) return; // one-shot fallback, not another automatic Curios request
        var next = event.getNewScreen();
        var player = mc.player;
        if (player == null) return;
        if (next instanceof AbstractContainerScreen<?> nativeScreen
                && nativeScreen.getMenu() instanceof ICuriosMenu
                && nativeScreen.getMenu() == player.containerMenu) {
            if (!player.isAlive() || player.isCreative() || player.isSpectator()) REQUEST.abandon();
            if (!REQUEST.acceptResponse()) {
                event.setCanceled(true);
                // Forge assigns the native container before posting ScreenEvent.Opening.
                // Native close acknowledges that exact menu and resets inventory authority.
                // It also clears the current screen (no Opening event for null); restore only
                // vanilla/non-container screens, never a foreign menu the server has replaced.
                var previous = mc.screen;
                boolean preserve = !(previous instanceof AbstractContainerScreen<?> old
                        && old.getMenu() != player.inventoryMenu);
                fallback = true;
                try {
                    player.closeContainer();
                    if (preserve && previous != null) mc.setScreen(previous);
                } finally { fallback = false; }
            }
            origin = null;
            return;
        }
        if (REQUEST.outstanding()) {
            // A second inventory press chooses vanilla; Escape/foreign screens cancel the wait.
            // Keep a tombstone until the untagged reply drains, including after timeout.
            REQUEST.abandon();
            return;
        }
        if (!(next instanceof InventoryScreen)) return;
        if (player.isCreative() || player.isSpectator()
            || player.containerMenu != player.inventoryMenu || !player.containerMenu.getCarried().isEmpty()) return;
        var handler = CuriosApi.getCuriosInventory(player).resolve();
        if (handler.isEmpty()) return;
        boolean ready = NativeEquipmentSchema.TYPES.stream().allMatch(type ->
            handler.get().getStacksHandler(type).map(slots -> slots.getSlots() == 1).orElse(false));
        if (!ready) return;
        if (REQUEST.begin(System.nanoTime())) {
            origin = mc.screen;
            // Do not render the intermediate vanilla+Journal layout. The native server reply
            // supplies the only screen/menu; the world remains visible during the round trip.
            event.setCanceled(true);
            NetworkHandler.INSTANCE.sendToServer(new CPacketOpenCurios(ItemStack.EMPTY));
        }
    }

    @SubscribeEvent
    public static void key(InputEvent.Key event) {
        var mc = Minecraft.getInstance();
        observeContext(mc);
        if (mc.screen == origin && event.getKey() == GLFW.GLFW_KEY_ESCAPE
                && event.getAction() == GLFW.GLFW_PRESS) REQUEST.abandon();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        observeContext(mc);
        if (!REQUEST.waiting()) return;
        if (mc.player == null || mc.screen != origin || mc.player.containerMenu != mc.player.inventoryMenu
                || !mc.player.isAlive() || mc.player.isCreative() || mc.player.isSpectator()
                || !mc.player.containerMenu.getCarried().isEmpty()) {
            REQUEST.abandon();
            return;
        }
        if (REQUEST.expire(System.nanoTime())) {
            fallback = true;
            try { mc.setScreen(new InventoryScreen(mc.player)); }
            finally { fallback = false; }
        }
    }
}
