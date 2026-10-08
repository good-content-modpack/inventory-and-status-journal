package com.bettercontent.betterjournalinventory;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;

/** Native bag limits stay in storage; vanilla cursor/hotbar/drop stacks stay item-sized. */
public final class StorageClicks {
    private StorageClicks() {}
    public static boolean handle(AbstractContainerMenu menu, int slot, int button, ClickType type, Player player) {
        StorageBinding captured=StorageTransfers.binding(menu);
        if(captured!=null && !captured.equals(PortableStorageAccess.binding(player))){StorageDrag.cancel(menu);return true;}
        if(type==ClickType.QUICK_CRAFT)return StorageDrag.handle(menu,slot,button,player);
        StorageDrag.cancel(menu);
        if(type==ClickType.PICKUP_ALL)return StorageCollect.handle(menu,button,player);
        int index=StorageTransfers.bagIndex(menu,player,slot);
        if (index<0) return false;
        StorageBinding binding=StorageTransfers.binding(menu);
        if (binding==null) binding=PortableStorageAccess.binding(player);
        var access=PortableStorageAccess.resolve(player,binding);
        if (access.isEmpty()) return true;
        var storage=access.get(); ItemStack stored=storage.item(index), carried=menu.getCarried();
        if (type==ClickType.PICKUP && (button==0 || button==1)) {
            if (carried.isEmpty()) {
                if (!menu.slots.get(slot).mayPickup(player) || stored.isEmpty()) return true;
                int wanted=button==0 ? stored.getCount() : (int)(((long)stored.getCount()+1)/2);
                menu.setCarried(storage.extract(index,Math.min(wanted,stored.getMaxStackSize()),false));
            } else if (stored.isEmpty() || ItemStack.isSameItemSameTags(stored,carried)) {
                ItemStack offered=carried.copy(); offered.setCount(button==1 ? 1 : carried.getCount());
                int offeredCount=offered.getCount(); ItemStack remainder=storage.insert(index,offered,false);
                carried.shrink(offeredCount-remainder.getCount()); menu.setCarried(carried);
            } else if (stored.getCount()<=stored.getMaxStackSize() && storage.mayPlace(index,carried)
                && carried.getCount()<=storage.limit(index,carried) && menu.slots.get(slot).mayPickup(player)) {
                ItemStack old=storage.extract(index,stored.getCount(),false);
                ItemStack remainder=storage.insert(index,carried.copy(),false);
                if (!remainder.isEmpty()) { storage.insert(index,old,false); return true; }
                menu.setCarried(old);
            }
            return true;
        }
        if (type==ClickType.THROW && carried.isEmpty() && !stored.isEmpty()) {
            if (!menu.slots.get(slot).mayPickup(player)) return true;
            ItemStack drop=storage.extract(index,button==0 ? 1 : stored.getMaxStackSize(),false);
            if (!drop.isEmpty()) player.drop(drop,true);
            return true;
        }
        if (type==ClickType.SWAP && !stored.isEmpty() && stored.getCount()>stored.getMaxStackSize()) {
            if ((button<0 || button>8) && button!=40) return true;
            if (!menu.slots.get(slot).mayPickup(player)) return true;
            ItemStack displaced=player.getInventory().getItem(button).copy();
            ItemStack moved=storage.extract(index,stored.getMaxStackSize(),false);
            if(moved.isEmpty())return true;
            player.getInventory().setItem(button,moved);
            // The excess stays in this bag cell. Return displaced ordinary contents through
            // normal player routing (or overflow drops), never overwrite that excess.
            if(!displaced.isEmpty()) {
                player.getInventory().add(displaced);
                if(!displaced.isEmpty())player.drop(displaced,false);
            }
            return true;
        }
        return false; // Vanilla drag, collect, clone and ordinary swaps retain their own semantics.
    }
}
