package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.BagFace;
import com.bettercontent.betterjournalinventory.core.ForeignSurface;
import com.bettercontent.betterjournalinventory.mixin.MenuSlotAdder;
import com.bettercontent.betterjournalinventory.mixin.StorageExtraSlotAppender;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import java.util.ArrayList;

/** Extends recognized native menus using a server-authored storage descriptor. */
public final class SurplusInstaller {
    private SurplusInstaller() {}
    /** Server-selected allocation. The identity flag disambiguates same/different bags at capacity <=27. */
    public record Allocation(int start, int first, int count, boolean nativeOwnBag) {
        public static Allocation empty() { return new Allocation(-1,0,0,false); }
        public void validate(StorageBinding binding) {
            if(start < -1 || first < 0 || count < 0 || (long)start+count > Integer.MAX_VALUE
                || (start == -1 ? first != 0 || count != 0 || nativeOwnBag : (long)first+count != binding.capacity())
                || nativeOwnBag && (first != binding.capacity() || count != 0 || binding.bagId()==null))
                throw new IllegalArgumentException("invalid server surplus allocation");
        }
    }
    public static Allocation allocation(AbstractContainerMenu menu, Player player, StorageBinding binding) {
        if(player==null || player.level().isClientSide) throw new IllegalArgumentException("allocation is server authored");
        if(menu instanceof JournalMenu || menu instanceof InventoryMenu) return Allocation.empty();
        var access=JournalMenus.surplus(menu);
        int start=access.betterjournalinventory$surplusStart();
        if(start<0) return Allocation.empty();
        boolean own=menu instanceof StorageContainerMenuBase<?> nativeMenu && binding.bagId()!=null
            && nativeMenu.getStorageWrapper().getContentsUuid().filter(binding.bagId()::equals).isPresent();
        var result=new Allocation(start,access.betterjournalinventory$surplusBagStart(),access.betterjournalinventory$surplusCount(),own);
        result.validate(binding);
        if(!shapeMatches(menu,player,binding,result,true)) throw new IllegalStateException("server surplus allocation no longer matches native menu");
        return result;
    }
    private static boolean shapeMatches(AbstractContainerMenu menu, Player player, StorageBinding binding, Allocation allocation, boolean installed) {
        allocation.validate(binding);
        if(allocation.start()<0) return true; // Authoritative no-extension choice, never infer a client extension.
        if((long)allocation.start()+(installed ? allocation.count() : 0) != menu.slots.size()) return false;
        var playerSlots=new ArrayList<int[]>();
        for(int i=0;i<allocation.start();i++) {
            Slot slot=menu.slots.get(i);
            if(slot.container==player.getInventory()) playerSlots.add(new int[]{slot.getSlotIndex(),i});
        }
        if(!ForeignSurface.supports(menu.getClass().getName(),playerSlots)) return false;
        if(allocation.nativeOwnBag()) {
            if(!(menu instanceof StorageContainerMenuBase<?> nativeMenu)) return false;
            var indices=new java.util.HashSet<Integer>();
            for(Slot slot:nativeMenu.realInventorySlots)
                if(slot instanceof net.p3pp3rf1y.sophisticatedcore.common.gui.StorageInventorySlot nativeSlot
                    && nativeSlot.getItemHandler()==nativeMenu.getStorageWrapper().getInventoryHandler()) {
                    int index=slot.getSlotIndex();
                    if(slot.index<0 || slot.index>=allocation.start() || menu.slots.get(slot.index)!=slot
                        || index<0 || index>=binding.capacity() || !indices.add(index)) return false;
                }
            return indices.size()==binding.capacity();
        }
        return allocation.first()==Math.min(BagFace.WINDOW,binding.capacity());
    }
    /** Readiness check only: never chooses an allocation or repairs native UUID/contents. */
    public static boolean nativeBindingReady(AbstractContainerMenu menu, Player player, StorageBinding binding, Allocation allocation) {
        if(!allocation.nativeOwnBag()) return true;
        if(!(menu instanceof StorageContainerMenuBase<?> nativeMenu)
            || nativeMenu.getStorageWrapper().getContentsUuid().filter(binding.bagId()::equals).isEmpty()) return false;
        return PortableStorageAccess.resolve(player,binding).flatMap(PortableStorageAccess::handler)
            .filter(h -> h==nativeMenu.getStorageWrapper().getInventoryHandler()).isPresent();
    }
    public static boolean installClient(AbstractContainerMenu menu, Player player, StorageBinding binding, Allocation allocation) {
        if(menu==null || player==null || !player.level().isClientSide || menu instanceof JournalMenu || menu instanceof InventoryMenu) return false;
        var access=JournalMenus.surplus(menu);
        boolean installed=access.betterjournalinventory$surplusStart()>=0;
        if(!nativeBindingReady(menu,player,binding,allocation) || !shapeMatches(menu,player,binding,allocation,installed)) return false;
        if(installed) return binding.equals(access.betterjournalinventory$binding())
            && access.betterjournalinventory$surplusStart()==allocation.start()
            && access.betterjournalinventory$surplusBagStart()==allocation.first()
            && access.betterjournalinventory$surplusCount()==allocation.count();
        if(allocation.start()<0) {
            StorageTransfers.bindOwner(menu,player);access.betterjournalinventory$setBinding(binding,0,0);return true;
        }
        append(menu,player,binding,allocation.first(),allocation.start(),allocation.count());
        return true;
    }
    private static void append(AbstractContainerMenu menu, Player player, StorageBinding binding, int first, int start, int count) {
        var access=JournalMenus.surplus(menu);
        var bag = new JournalBagContainer(player,binding);
        for (int b=first;b<binding.capacity();b++) {
            Slot slot = new JournalBagSlot(bag,player,b,-2000,-2000);
            if (menu instanceof StorageContainerMenuBase<?> storage)
                ((StorageExtraSlotAppender)storage).betterjournalinventory$addExtraSlot(slot);
            else ((MenuSlotAdder)menu).betterjournalinventory$addSlot(slot);
        }
        if(menu instanceof StorageContainerMenuBase<?> nativeMenu && count>0) {
            // addExtraSlot grows the native real-inventory range. Reuse the native
            // addUpgradeSlot indexing rule for the existing virtual controls, without
            // recreating slots or touching handlers, callbacks, contents or coordinates.
            int upgradeStart=nativeMenu.getFirstUpgradeSlot();
            for(int i=0;i<nativeMenu.upgradeSlots.size();i++)nativeMenu.upgradeSlots.get(i).index=upgradeStart+i;
        }
        StorageTransfers.bindOwner(menu,player);
        access.betterjournalinventory$setBinding(binding,first,count);
        access.betterjournalinventory$setSurplusStart(start);
    }
    public static void install(AbstractContainerMenu menu, Player player) {
        if (player == null || player.level().isClientSide) return;
        install(menu, player, PortableStorageAccess.binding(player));
    }
    public static boolean install(AbstractContainerMenu menu, Player player, StorageBinding binding) {
        if (menu == null || player == null || player.level().isClientSide || menu instanceof JournalMenu || menu instanceof InventoryMenu) return false;
        var access = JournalMenus.surplus(menu);
        if (access.betterjournalinventory$surplusStart() >= 0)
            return binding.equals(access.betterjournalinventory$binding());
        var playerSlots = new ArrayList<int[]>(); int window = 0;
        for (int i=0;i<menu.slots.size();i++) {
            Slot slot = menu.slots.get(i);
            if (slot.container == player.getInventory()) {
                playerSlots.add(new int[]{slot.getSlotIndex(),i});
                if (slot.getSlotIndex() >= 9 && slot.getSlotIndex() < 36) window++;
            }
        }
        if (!ForeignSurface.supports(menu.getClass().getName(),playerSlots)) {
            // No guessed host extension. Only metadata for explicitly typed vanilla aliases:
            // their oversized wire counts still need protection under the global inventory contract.
            StorageTransfers.bindOwner(menu,player);
            access.betterjournalinventory$setBinding(binding,0,0);
            return false;
        }
        boolean nativeOwnBag = menu instanceof StorageContainerMenuBase<?> nativeMenu
            && binding.bagId()!=null && nativeMenu.getStorageWrapper().getContentsUuid().filter(binding.bagId()::equals).isPresent();
        int first = nativeOwnBag ? binding.capacity() : window == BagFace.WINDOW ? Math.min(BagFace.WINDOW,binding.capacity()) : 0;
        int start = menu.slots.size(), count = binding.capacity()-first;
        append(menu,player,binding,first,start,count);
        return true;
    }
}
