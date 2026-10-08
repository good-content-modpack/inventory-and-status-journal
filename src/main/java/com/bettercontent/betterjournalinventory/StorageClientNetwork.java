package com.bettercontent.betterjournalinventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client binding metadata only; actual item projection remains the native handler/menu. */
@Mod.EventBusSubscriber(modid="better_journal_inventory",value=Dist.CLIENT)
public final class StorageClientNetwork {
    private static final java.util.Map<Integer,StorageNetwork.OpenBinding> pending=new java.util.HashMap<>();
    private static final java.util.Map<Integer,Integer> waiting=new java.util.HashMap<>();
    /** At most one deferred server-authored wire update per pending descriptor, never an inventory authority. */
    private static final java.util.Map<Integer,StorageNetwork.Counts> deferredCounts=new java.util.HashMap<>();
    private static final org.slf4j.Logger LOGGER=org.slf4j.LoggerFactory.getLogger("better_journal_inventory/binding");
    /** Presentation reference only: never a contents cache or a replacement menu. */
    private static java.lang.ref.WeakReference<AbstractContainerScreen<?>> storageScreen=new java.lang.ref.WeakReference<>(null);
    private static int storageScreenMenu=-1;
    /** Read-only action diagnostics: no inventory contents or packet payload are retained. */
    private static long emiIntentSequence;
    private static int emiIntentMenu=-1;
    public static long emiIntentSequence() { return emiIntentSequence; }
    public static int emiIntentMenu() { return emiIntentMenu; }
    public static boolean bindingPending(int menuId) { return pending.containsKey(menuId); }
    private StorageClientNetwork() {}
    private static AbstractContainerScreen<?> presentationScreen(net.minecraft.client.gui.screens.Screen screen) {
        if(screen instanceof AbstractContainerScreen<?> container)return container;
        if(net.minecraftforge.fml.ModList.get().isLoaded("emi")) {
            // Pinned EMI exposes its actual backing screen publicly, including nested recipe/BOM views.
            if(screen instanceof dev.emi.emi.screen.RecipeScreen recipe)return recipe.old;
            if(screen instanceof dev.emi.emi.screen.BoMScreen bom)return bom.old;
        }
        return null;
    }
    private static AbstractContainerScreen<?> rememberStorageScreen(net.minecraft.client.gui.screens.Screen screen) {
        var mc=Minecraft.getInstance();
        var container=presentationScreen(screen);
        if(mc.player==null || mc.level==null || container==null || container.getMenu()!=mc.player.containerMenu) {
            storageScreen.clear();storageScreenMenu=-1;return null;
        }
        if(storageScreen.get()!=container)storageScreen=new java.lang.ref.WeakReference<>(container);
        storageScreenMenu=mc.player.containerMenu.containerId;
        if(net.minecraftforge.fml.ModList.get().isLoaded("emi"))ForeignCraftingEmiPromotion.promote(container);
        return container;
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void screenOpening(net.minecraftforge.client.event.ScreenEvent.Opening event) {
        if(!event.isCanceled())rememberStorageScreen(event.getNewScreen());
    }
    /** Only called at an actual typed EMI outbound fill; background queries never call this. */
    public static void noteEmiPacketIntent(int menuId) {
        var mc=Minecraft.getInstance();
        if(!mc.isSameThread() || mc.player==null || mc.player.containerMenu.containerId!=menuId)return;
        rememberStorageScreen(mc.screen);
        var screen=storageScreen.get();
        if(screen==null || storageScreenMenu!=menuId || screen.getMenu()!=mc.player.containerMenu)return;
        if(screen instanceof JournalInventoryScreen)return; // Official owned handler already captured this action.
        JournalSurfaceChrome.noteStorageIntent(screen);
        if(JournalSurfaceChrome.hasPendingStorageIntent(screen)) {
            emiIntentSequence++;emiIntentMenu=menuId;
        }
    }
    /** Read-only diagnostics: descriptor UUID is not substituted for the actual current Curios UUID. */
    public static String bindingDiagnostic(StorageNetwork.OpenBinding packet) {
        var mc=Minecraft.getInstance();
        var menu=mc.player==null ? null : packet.menu()==0 ? mc.player.inventoryMenu : mc.player.containerMenu;
        var nativeId=menu instanceof net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase<?> nativeMenu
            ? nativeMenu.getStorageWrapper().getContentsUuid().orElse(null) : null;
        var curioId=mc.player==null ? null : PortableBackpack.equipped(mc.player).map(PortableBackpack.Access::id).orElse(null);
        return "menu="+packet.menu()+" descriptor="+packet.binding()+" allocation="+packet.allocation()
            +" nativeUUID="+nativeId+" currentCuriosUUID="+curioId;
    }
    public static void open(StorageNetwork.OpenBinding packet) {
        if(prepare(packet)) {
            pending.remove(packet.menu());waiting.remove(packet.menu());
            var counts=deferredCounts.remove(packet.menu());if(counts!=null)counts(counts);
            return;
        }
        var previous=pending.get(packet.menu());
        if(previous==null || !previous.binding().equals(packet.binding()) || !previous.allocation().equals(packet.allocation())) {
            waiting.put(packet.menu(),0); // Configuration refreshes in the same allocation cannot extend the deadline.
            if(packet.allocation().nativeOwnBag()) LOGGER.info("journal-native-binding-wait {}",bindingDiagnostic(packet));
        }
        pending.put(packet.menu(),packet);
    }
    private static boolean prepare(StorageNetwork.OpenBinding packet) {
        var mc=Minecraft.getInstance();if(mc.player==null)return false;
        var menu=packet.menu()==0 ? mc.player.inventoryMenu : mc.player.containerMenu;
        if(menu.containerId!=packet.menu())return false;
        if(menu instanceof JournalMenu journal && !journal.binding().equals(packet.binding()))return true;
        if((packet.menu()==0 || menu instanceof JournalMenu) && !packet.allocation().equals(SurplusInstaller.Allocation.empty()))return false;
        if(!NativeStorageConfiguration.applyClient(mc.player,packet.binding(),packet.upgrades(),packet.settings()))return false;
        if(packet.menu()==0) {
            ((JournalMenus.SurplusAccess)menu).betterjournalinventory$setBinding(packet.binding(),0,0);
            StorageTransfers.bindOwner(menu,mc.player);
        } else if(!(menu instanceof JournalMenu)
            && !SurplusInstaller.installClient(menu,mc.player,packet.binding(),packet.allocation()))return false;
        JournalUi.CHANNEL.sendToServer(new StorageNetwork.Ready(packet.menu(),packet.binding()));
        return true;
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();rememberStorageScreen(mc.screen);
        if(mc.player==null){pending.clear();waiting.clear();deferredCounts.clear();return;}
        if(pending.isEmpty())return;
        var iterator=pending.entrySet().iterator();
        while(iterator.hasNext()) {
            var packet=iterator.next().getValue();
            if(waiting.merge(packet.menu(),1,Integer::sum)>200){
                iterator.remove();waiting.remove(packet.menu());deferredCounts.remove(packet.menu());
                if(mc.player.containerMenu.containerId==packet.menu()) {
                    LOGGER.info("journal-native-binding-timeout {}",bindingDiagnostic(packet));
                    mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal("Backpack configuration is not synchronized; reopen this container."),false);
                    if(packet.menu()!=0 && !(mc.player.containerMenu instanceof JournalMenu)) {
                        if(mc.screen instanceof AbstractContainerScreen<?> screen && screen.getMenu()==mc.player.containerMenu) screen.onClose();
                        else mc.player.closeContainer(); // Ordinary close packet; never redirect a stale native wrapper.
                    }
                }
                continue;
            }
            if(!prepare(packet))continue;
            iterator.remove();waiting.remove(packet.menu());
            var counts=deferredCounts.remove(packet.menu());if(counts!=null)counts(counts);
        }
    }
    public static void counts(StorageNetwork.Counts packet) {
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        if(pending.containsKey(packet.menu())){deferredCounts.put(packet.menu(),packet);return;}
        var menu=packet.menu()==0 ? mc.player.inventoryMenu : mc.player.containerMenu;
        if(menu.containerId!=packet.menu() || !packet.binding().equals(StorageTransfers.binding(menu))
            || menu.getStateId()!=packet.state())return;
        var access=PortableStorageAccess.resolve(mc.player,packet.binding());if(access.isEmpty())return;
        var ids=new java.util.HashSet<Integer>();
        var physical=new java.util.HashMap<Integer,StorageNetwork.Count>();
        for(var entry:packet.slots()) {
            if(entry.slot()<0 || entry.slot()>=menu.slots.size() || !ids.add(entry.slot()))return;
            int b=StorageTransfers.bagIndex(menu,mc.player,entry.slot());
            if(b<0 || b>=access.get().capacity() || entry.quantity()>access.get().limit(b,entry.identity()))return;
            var alias=physical.putIfAbsent(b,entry);
            if(alias!=null && (alias.quantity()!=entry.quantity() || !ItemStack.isSameItemSameTags(alias.identity(),entry.identity())))return;
            ItemStack current=menu.slots.get(entry.slot()).getItem();
            if(!ItemStack.isSameItemSameTags(current,entry.identity()) && !(current.isEmpty() && entry.identity().isEmpty()))return;
        }
        for(var entry:packet.slots()) {
            ItemStack item=entry.identity().copy();if(!item.isEmpty())item.setCount(entry.quantity());
            menu.slots.get(entry.slot()).set(item);
        }
        var screen=rememberStorageScreen(mc.screen);
        if(screen instanceof JournalInventoryScreen journal)journal.authoritativeStorageChanged();
        else if(screen!=null)JournalSurfaceChrome.authoritativeStorageChanged(screen);
    }
    public static void noteIntent(int menuId) {
        var mc=Minecraft.getInstance();if(mc.player==null || mc.player.containerMenu.containerId!=menuId)return;
        if(mc.screen instanceof JournalInventoryScreen journal)journal.noteStorageIntent();
        else if(mc.screen instanceof AbstractContainerScreen<?> nativeScreen)JournalSurfaceChrome.noteStorageIntent(nativeScreen);
    }
}
