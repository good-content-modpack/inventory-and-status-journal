package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.PersonalCraftingComponent;
import com.bettercontent.betterjournalinventory.NativeSavedTabVisibility;
import net.p3pp3rf1y.sophisticatedcore.client.gui.UpgradeSettingsTab;
import net.p3pp3rf1y.sophisticatedcore.client.gui.UpgradeSettingsTabControl;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import java.util.LinkedHashMap;
import java.util.Map;

/** Runtime crafting descriptor has no installed upgrade or settings tab; real tabs stay native. */
@Mixin(value = UpgradeSettingsTabControl.class, remap = false)
public abstract class PersonalCraftingTabsMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/UpgradeSettingsTab;onAfterInit()V"), require = 1)
    private void journal$restoreNativeVisibility(UpgradeSettingsTab<?> tab) {
        boolean previous = NativeSavedTabVisibility.enter();
        try { tab.onAfterInit(); }
        finally { NativeSavedTabVisibility.exit(previous); }
    }
    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/p3pp3rf1y/sophisticatedcore/common/gui/StorageContainerMenuBase;getUpgradeContainers()Ljava/util/Map;"))
    private Map<Integer, UpgradeContainerBase<?, ?>> installedTabsOnly(StorageContainerMenuBase<?> menu) {
        Map<Integer, UpgradeContainerBase<?, ?>> tabs = new LinkedHashMap<>();
        menu.getUpgradeContainers().forEach((id, descriptor) -> {
            if (!(descriptor instanceof PersonalCraftingComponent)) tabs.put(id, descriptor);
        });
        return tabs;
    }
}
