package com.bettercontent.betterjournalinventory;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Menu registration: the journal is a normal, networked menu type. */
public final class JournalMenus {
    public static final MenuType<JournalMenu> JOURNAL = Registry.register(BuiltInRegistries.MENU,
        new ResourceLocation(JournalUi.ID, "journal"),
        new MenuType<>(JournalMenu::new, FeatureFlags.VANILLA_SET));

    private JournalMenus() {}

    /** Tiny accessor for the surplus block appended to foreign menus. */
    public interface SurplusAccess {
        int betterjournalinventory$surplusStart();
        void betterjournalinventory$setSurplusStart(int start);
    }

    public static SurplusAccess surplus(AbstractContainerMenu menu) {
        return (SurplusAccess) menu;
    }
}
