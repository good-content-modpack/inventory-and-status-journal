package com.bettercontent.betterjournalinventory;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.WeakHashMap;

/** Vanilla quick-craft button phases, with native bag limits and an ordinary cursor. */
public final class StorageDrag {
    private StorageDrag() {}
    private record Gesture(int type, StorageBinding binding, LinkedHashSet<Integer> slots) {}
    private static final Map<AbstractContainerMenu,Gesture> gestures=java.util.Collections.synchronizedMap(new WeakHashMap<>());
    public static void cancel(AbstractContainerMenu menu) { gestures.remove(menu); }
    public static boolean handle(AbstractContainerMenu menu,int slot,int button,Player player) {
        StorageBinding binding=StorageTransfers.binding(menu);if(binding==null)return false;
        int phase=button&3,type=(button>>2)&3;
        ItemStack cursor=menu.getCarried();
        if(cursor.isEmpty() || (type!=0 && type!=1 && !(type==2 && player.getAbilities().instabuild))) {cancel(menu);return true;}
        if(phase==0) { gestures.put(menu,new Gesture(type,binding,new LinkedHashSet<>()));return true; }
        Gesture gesture=gestures.get(menu);
        if(gesture==null || gesture.type!=type || !gesture.binding.equals(binding) || !binding.equals(PortableStorageAccess.binding(player))) {cancel(menu);return true;}
        if(phase==1) {
            if(slot>=0 && slot<menu.slots.size() && eligible(menu,slot,player,cursor)
                && (type==2 || cursor.getCount()>gesture.slots.size()))gesture.slots.add(slot);
            return true;
        }
        cancel(menu);if(phase!=2 || gesture.slots.isEmpty())return true;
        int each=type==1 ? 1 : cursor.getCount()/gesture.slots.size();
        var access=PortableStorageAccess.resolve(player,binding).orElse(null);
        for(int id:gesture.slots) {
            if(!eligible(menu,id,player,cursor))continue;
            Slot destination=menu.slots.get(id);ItemStack existing=destination.getItem();
            int bag=StorageTransfers.bagIndex(menu,player,id);
            int limit=bag>=0 && access!=null ? access.limit(bag,cursor) : Math.min(cursor.getMaxStackSize(),destination.getMaxStackSize(cursor));
            int room=Math.max(0,limit-existing.getCount());
            int amount=type==2 ? Math.max(0,Math.min(cursor.getMaxStackSize(),limit)-existing.getCount()) : Math.min(Math.min(each,cursor.getCount()),room);
            if(amount<=0)continue;
            if(bag>=0) {
                if(access==null)continue;
                ItemStack offered=cursor.copy();offered.setCount(amount);
                amount-=access.insert(bag,offered,false).getCount();
            } else {
                ItemStack inserted=existing.isEmpty() ? cursor.copy() : existing.copy();
                inserted.setCount(existing.getCount()+amount);destination.set(inserted);
            }
            if(type!=2)cursor.shrink(amount);
        }
        menu.setCarried(cursor);return true;
    }
    private static boolean eligible(AbstractContainerMenu menu,int id,Player player,ItemStack cursor) {
        Slot slot=menu.slots.get(id);if(!slot.isActive() || !slot.mayPlace(cursor) || !menu.canDragTo(slot))return false;
        ItemStack current=slot.getItem();if(!current.isEmpty() && !ItemStack.isSameItemSameTags(current,cursor))return false;
        int bag=StorageTransfers.bagIndex(menu,player,id);
        if(bag>=0) return PortableStorageAccess.resolve(player,StorageTransfers.binding(menu))
            .map(a->a.mayPlace(bag,cursor) && current.getCount()<a.limit(bag,cursor)).orElse(false);
        return current.getCount()<Math.min(cursor.getMaxStackSize(),slot.getMaxStackSize(cursor));
    }
}
