package com.bettercontent.betterjournalinventory;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.MenuType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * EMI integration: registers the journal menu with EMI's recipe-fill handler
 * registry, the parallel contract EMI uses for its quick-fill button (it
 * dispatches on menu type and screen identity, not on menu behavior). The
 * handler supplies only slot lists - gather sources, crafting grid, output -
 * over the journal's real slots; EMI's {@link StandardRecipeHandler} provides
 * the fill algorithm.
 */
@EmiEntrypoint
public final class JournalEmiPlugin implements EmiPlugin {
    /** Marker line the pack harness asserts in the client log. */
    public static final String REGISTRATION_MARKER = "journal-emi-handler registered";
    private static final Logger LOGGER = LoggerFactory.getLogger("better_journal_inventory/emi");

    @Override
    public void register(EmiRegistry registry) {
        registry.addRecipeHandler(JournalMenus.JOURNAL, new JournalRecipeHandler());
        LOGGER.info(REGISTRATION_MARKER);
    }

    static final class JournalRecipeHandler implements StandardRecipeHandler<JournalMenu> {
        @Override
        public boolean supportsRecipe(EmiRecipe recipe) {
            net.minecraft.world.item.crafting.Recipe<?> backing = recipe.getBackingRecipe();
            return backing != null && backing.canCraftInDimensions(2, 2);
        }

        @Override
        public List<Slot> getInputSources(JournalMenu menu) {
            List<Slot> slots = new ArrayList<>();
            for (int i = JournalMenu.BAG_START; i < JournalMenu.BAG_START + JournalMenu.BAG_COUNT; i++)
                slots.add(menu.getSlot(i));
            for (int i = JournalMenu.HOTBAR_START; i < JournalMenu.BAG_START; i++)
                slots.add(menu.getSlot(i));
            return slots;
        }

        @Override
        public List<Slot> getCraftingSlots(JournalMenu menu) {
            List<Slot> slots = new ArrayList<>();
            for (int i = JournalMenu.CRAFT_START; i < JournalMenu.HOTBAR_START; i++)
                slots.add(menu.getSlot(i));
            return slots;
        }

        @Override
        public Slot getOutputSlot(JournalMenu menu) {
            return menu.getSlot(JournalMenu.RESULT);
        }
    }
}