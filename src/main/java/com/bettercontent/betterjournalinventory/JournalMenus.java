package com.bettercontent.betterjournalinventory;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/**
 * Menu registration through Forge's registry event (registry writes at mod
 * construction are rejected). The journal is a normal, networked menu type.
 */
public final class JournalMenus {
    public static MenuType<JournalMenu> JOURNAL;

    private JournalMenus() {}

    /** Tiny accessor for the surplus block appended to foreign menus. */
    public interface SurplusAccess {
        int betterjournalinventory$surplusStart();
        void betterjournalinventory$setSurplusStart(int start);
        int betterjournalinventory$surplusCount();
        int betterjournalinventory$surplusBagStart();
        StorageBinding betterjournalinventory$binding();
        void betterjournalinventory$setBinding(StorageBinding binding, int bagStart, int count);
    }

    public static SurplusAccess surplus(AbstractContainerMenu menu) {
        return (SurplusAccess) menu;
    }

    @Mod.EventBusSubscriber(modid = JournalUi.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterEvent event) {
            if (!event.getRegistryKey().equals(Registries.MENU)) return;
            event.register(Registries.MENU, helper -> {
                JOURNAL = net.minecraftforge.common.extensions.IForgeMenuType.create(JournalMenu::fromBuffer);
                helper.register(new ResourceLocation(JournalUi.ID, "journal"), JOURNAL);
            });
        }
    }
}