package com.bettercontent.betterjournalinventory;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Collect uses native storage quantities but never grows the cursor past its item maximum. */
public final class StorageCollect {
    private StorageCollect() {}
    public static boolean handle(AbstractContainerMenu menu,int button,Player player) {
        StorageBinding binding=StorageTransfers.binding(menu);if(binding==null)return false;
        ItemStack cursor=menu.getCarried();if(cursor.isEmpty())return true;
        var access=PortableStorageAccess.resolve(player,binding).orElse(null);
        if(!binding.equals(PortableStorageAccess.binding(player)))return true;
        for(int pass=0;pass<2 && cursor.getCount()<cursor.getMaxStackSize();pass++) {
            for(int n=0;n<menu.slots.size() && cursor.getCount()<cursor.getMaxStackSize();n++) {
                int i=button==1 ? menu.slots.size()-1-n : n;
                var slot=menu.slots.get(i);ItemStack item=slot.getItem();
                if(!slot.isActive() || item.isEmpty() || !ItemStack.isSameItemSameTags(cursor,item)
                    || !slot.mayPickup(player) || !menu.canTakeItemForPickAll(cursor,slot)
                    || (pass==0 && item.getCount()>=item.getMaxStackSize()))continue;
                int wanted=cursor.getMaxStackSize()-cursor.getCount();
                int bag=StorageTransfers.bagIndex(menu,player,i);
                ItemStack extracted;
                if(bag>=0) { if(access==null)continue;extracted=access.extract(bag,wanted,false); }
                else {extracted=slot.remove(Math.min(wanted,item.getCount()));if(!extracted.isEmpty())slot.onTake(player,extracted);}
                cursor.grow(extracted.getCount());
            }
        }
        menu.setCarried(cursor);return true;
    }
}
