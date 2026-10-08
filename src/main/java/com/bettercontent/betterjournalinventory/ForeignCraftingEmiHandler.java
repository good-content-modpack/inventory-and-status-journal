package com.bettercontent.betterjournalinventory;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.handler.CraftingRecipeHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.GameType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Own handler: native targets, default craft/refill and transport; only real input-source exposure differs. */
public final class ForeignCraftingEmiHandler extends CraftingRecipeHandler {
    static boolean eligible(CraftingMenu menu) {
        var mc=Minecraft.getInstance();
        if(!mc.isSameThread() || !ForeignCraftingEmiPromotion.apiReady() || mc.player==null || mc.level==null || mc.gameMode==null
            || mc.gameMode.getPlayerMode()!=GameType.SURVIVAL || mc.player.isCreative() || mc.player.isSpectator()
            || menu.getClass()!=CraftingMenu.class || menu.getType()!=MenuType.CRAFTING
            || mc.player.containerMenu!=menu || StorageTransfers.owner(menu)!=mc.player
            || StorageClientNetwork.bindingPending(menu.containerId))return false;
        var access=JournalMenus.surplus(menu);
        var binding=access.betterjournalinventory$binding();
        int start=access.betterjournalinventory$surplusStart(), first=access.betterjournalinventory$surplusBagStart();
        int count=access.betterjournalinventory$surplusCount();
        if(binding==null || binding.bagId()==null || binding.capacity()<=27 || start!=46 || first!=27
            || count!=binding.capacity()-first || (long)start+count!=menu.slots.size()
            || PortableStorageAccess.resolve(mc.player,binding).filter(a -> a.capacity()==binding.capacity()).isEmpty())return false;
        // Original crafting and player cells retain their actual IDs; no paging/alias remapping.
        for(int id=0;id<46;id++)if(menu.slots.get(id).index!=id)return false;
        for(int id=10;id<46;id++) {
            var slot=menu.slots.get(id);
            int expected=id<37 ? id-1 : id-37;
            if(slot.container!=mc.player.getInventory() || slot.getSlotIndex()!=expected)return false;
        }
        var ids=new HashSet<Integer>();
        for(int offset=0;offset<count;offset++) {
            int id=start+offset;
            var slot=menu.slots.get(id);
            if(!(slot instanceof JournalBagSlot) || !(slot.container instanceof JournalBagContainer bag)
                || slot.index!=id || !ids.add(slot.index) || slot.getSlotIndex()!=first+offset
                || !binding.equals(bag.binding()) || !bag.stillValid(mc.player) || !slot.isActive()
                || StorageTransfers.bagIndex(menu,mc.player,id)!=first+offset)return false;
        }
        return true;
    }
    @Override public boolean supportsRecipe(EmiRecipe recipe) {
        var player=Minecraft.getInstance().player;
        return player!=null && player.containerMenu instanceof CraftingMenu menu
            && eligible(menu) && super.supportsRecipe(recipe);
    }
    @Override public List<Slot> getInputSources(CraftingMenu menu) {
        List<Slot> nativeSources=super.getInputSources(menu);
        if(!eligible(menu))return nativeSources;
        var sources=new ArrayList<>(nativeSources);
        var access=JournalMenus.surplus(menu);
        int start=access.betterjournalinventory$surplusStart();
        for(int offset=0;offset<access.betterjournalinventory$surplusCount();offset++)
            sources.add(menu.slots.get(start+offset)); // Off-page cells remain real active server slots.
        return sources;
    }
}
