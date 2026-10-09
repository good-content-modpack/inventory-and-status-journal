package com.bettercontent.betterjournalinventory;

import net.minecraft.world.inventory.Slot;
import java.util.List;

/** Transient menu presentation/crafting state, never an inventory capability. */
public interface CombinedMenuAccess {
    PersonalCraftingComponent personalCrafting();
    List<Slot> equipmentSlots();
    void journal$initialScreenReady();
}
