package com.bettercontent.betterjournalinventory;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Movement shared by native quick-move and the journal, with native bag limits. */
public final class StorageTransfers {
    private StorageTransfers() {}
    private static final java.util.Map<AbstractContainerMenu,Player> OWNERS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    public static void bindOwner(AbstractContainerMenu menu, Player player) { OWNERS.put(menu,player); }
    public static Player owner(AbstractContainerMenu menu) { return OWNERS.get(menu); }
    public static StorageBinding binding(AbstractContainerMenu menu) {
        return menu instanceof JournalMenu journal ? journal.binding() : JournalMenus.surplus(menu).betterjournalinventory$binding();
    }
    public static int bagIndex(AbstractContainerMenu menu, Player owner, int slotId) {
        if (slotId < 0 || slotId >= menu.slots.size()) return -1;
        if (menu instanceof JournalMenu journal)
            return slotId >= journal.bagStart() && slotId < journal.bagStart()+journal.bagCount() ? slotId-journal.bagStart() : -1;
        Slot slot=menu.slots.get(slotId);
        if (menu instanceof net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase<?> nativeMenu
            && slot instanceof net.p3pp3rf1y.sophisticatedcore.common.gui.StorageInventorySlot nativeSlot) {
            StorageBinding binding=binding(menu);
            int index=slot.getSlotIndex();
            // Existing native cells are aliases only when their actual handler is the live equipped bag.
            // Upgrade/settings slots, another bag with the same dimensions, and stale generations fail closed.
            if (owner==null || binding==null || binding.bagId()==null || index<0 || index>=binding.capacity()
                || !nativeMenu.realInventorySlots.contains(slot)
                || nativeMenu.getStorageWrapper().getContentsUuid().filter(binding.bagId()::equals).isEmpty()) return -1;
            var handler=PortableStorageAccess.resolve(owner,binding).flatMap(PortableStorageAccess::handler);
            return handler.filter(h -> h==nativeSlot.getItemHandler()
                && h==nativeMenu.getStorageWrapper().getInventoryHandler()).isPresent() ? index : -1;
        }
        var extras = JournalMenus.surplus(menu);
        int start=extras.betterjournalinventory$surplusStart();
        if (start>=0 && slotId>=start && slotId<start+extras.betterjournalinventory$surplusCount())
            return extras.betterjournalinventory$surplusBagStart()+slotId-start;
        return owner!=null && slot.container == owner.getInventory() && slot.getSlotIndex()>=9 && slot.getSlotIndex()<36 ? slot.getSlotIndex()-9 : -1;
    }
    public static boolean move(AbstractContainerMenu menu, Player owner, ItemStack input, int start, int end, boolean reverse) {
        if (input.isEmpty()) return false;
        StorageBinding binding=binding(menu);
        var storage=binding == null ? java.util.Optional.<PortableStorageAccess>empty() : PortableStorageAccess.resolve(owner,binding);
        // A native menu may expose the equipped handler both as storage and as player aliases.
        // Moving a live bag source into that same handler is not a transfer (even to another alias).
        boolean sourceInBag=false;
        if(storage.isPresent())for(int i=0;i<storage.get().capacity();i++)
            if(storage.get().item(i)==input){sourceInBag=true;break;}
        int before=input.getCount();
        for (int pass=0;pass<2 && !input.isEmpty();pass++) {
            for (int offset=0;offset<end-start && !input.isEmpty();offset++) {
                int id=reverse ? end-1-offset : start+offset;
                Slot target=menu.slots.get(id); ItemStack current=target.getItem();
                if (!target.isActive() || !target.mayPlace(input)) continue;
                if (pass==0 && (current.isEmpty() || !ItemStack.isSameItemSameTags(current,input))) continue;
                if (pass==1 && !current.isEmpty()) continue;
                int b=bagIndex(menu,owner,id);
                if (b>=0) {
                    if (storage.isEmpty() || sourceInBag) continue;
                    ItemStack remainder=storage.get().insert(b,input.copy(),false);
                    input.setCount(remainder.getCount());
                } else {
                    int limit=target instanceof net.p3pp3rf1y.sophisticatedcore.common.gui.StorageInventorySlot
                        ? target.getMaxStackSize(input) : Math.min(input.getMaxStackSize(),target.getMaxStackSize(input));
                    int amount=Math.min(input.getCount(),Math.max(0,limit-current.getCount()));
                    if (amount==0) continue;
                    ItemStack placed=input.copy(); placed.setCount(current.getCount()+amount);
                    target.set(placed); input.shrink(amount);
                }
            }
        }
        return input.getCount()!=before;
    }
}
