package com.bettercontent.betterjournalinventory;

import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.handler.CraftingRecipeHandler;
import dev.emi.emi.registry.EmiRecipeFiller;
import dev.emi.emi.runtime.EmiReloadManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraftforge.fml.ModList;
import java.util.ArrayList;

/** Explicitly authorized internal-list adapter; never changes EMI classes, registry maps or native actions. */
public final class ForeignCraftingEmiPromotion {
    public static final String PINNED_VERSION="1.1.24+1.20.1+forge";
    private static volatile ForeignCraftingEmiHandler registered;
    private static String availability="not checked";
    private ForeignCraftingEmiPromotion() {}
    static void registered(ForeignCraftingEmiHandler handler) { registered=handler; }
    public static String availability() { return availability; }
    static boolean apiReady() {
        return ModList.get().isLoaded("emi") && PINNED_VERSION.equals(ModList.get().getModContainerById("emi")
            .map(c -> c.getModInfo().getVersion().toString()).orElse("")) && EmiReloadManager.isLoaded();
    }
    private static boolean unavailable(String reason) { availability=reason;return false; }
    @SuppressWarnings("unchecked")
    public static boolean promote(AbstractContainerScreen<?> screen) {
        var mc=Minecraft.getInstance();
        if(!mc.isSameThread())return false;
        if(!ModList.get().isLoaded("emi"))return unavailable("EMI absent");
        String version=ModList.get().getModContainerById("emi").map(c -> c.getModInfo().getVersion().toString()).orElse("");
        if(!PINNED_VERSION.equals(version))return unavailable("unsupported EMI version: "+version);
        if(!EmiReloadManager.isLoaded())return unavailable("EMI reload not complete");
        if(screen==null || !(screen.getMenu() instanceof CraftingMenu menu) || !ForeignCraftingEmiHandler.eligible(menu))
            return unavailable("no live full-capacity native crafting binding");
        var own=registered;
        if(own==null)return unavailable("owned handler not registered");
        try {
            var context=(AbstractContainerScreen<CraftingMenu>)screen;
            var handlers=EmiRecipeFiller.getAllHandlers(context);
            // Pinned addRecipeHandler creates ArrayList; immutable/future/unknown shapes are not mutated.
            if(handlers.getClass()!=ArrayList.class)return unavailable("unsupported handler list shape");
            int ownIndex=-1, ownCount=0, nativeCount=0;
            for(int index=0;index<handlers.size();index++) {
                EmiRecipeHandler<CraftingMenu> entry=handlers.get(index);
                if(entry==null)return unavailable("null handler");
                if(entry==own){ownIndex=index;ownCount++;}
                else if(entry instanceof ForeignCraftingEmiHandler)return unavailable("stale owned registration");
                if(entry.getClass()==CraftingRecipeHandler.class)nativeCount++;
            }
            if(ownCount!=1 || nativeCount!=1)return unavailable("owned/native registration shape mismatch");
            if(!EmiReloadManager.isLoaded() || registered!=own || EmiRecipeFiller.getAllHandlers(context)!=handlers)
                return unavailable("registry epoch changed");
            if(ownIndex>0) {
                handlers.remove(ownIndex);
                handlers.add(0,own); // Only ours moves. Every other handler keeps its relative order/identity.
            }
            availability="available";
            return true;
        } catch(RuntimeException ignored) {
            return unavailable("handler promotion unavailable"); // Native fallback, no warning policy exception.
        }
    }
}
