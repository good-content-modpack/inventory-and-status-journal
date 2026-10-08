package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.EmiCraftingTargets;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiCraftingRecipe;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import net.minecraft.client.Minecraft;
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
        var foreign=new ForeignCraftingEmiHandler();
        registry.addRecipeHandler(net.minecraft.world.inventory.MenuType.CRAFTING,foreign);
        ForeignCraftingEmiPromotion.registered(foreign);
        LOGGER.info(REGISTRATION_MARKER);
    }

    static final class JournalRecipeHandler implements StandardRecipeHandler<JournalMenu> {
        /** Public EMI action entry; inventory/support/tooltips remain side-effect-free queries. */
        @Override
        public boolean craft(EmiRecipe recipe, EmiCraftContext<JournalMenu> context) {
            if (!supportsRecipe(recipe) || !canCraft(recipe, context)
                || !(context.getScreen() instanceof JournalInventoryScreen journal)
                || Minecraft.getInstance().player == null
                || Minecraft.getInstance().player.containerMenu != context.getScreenHandler()) return false;
            // Use the context screen: the actual action can originate from EMI's recipe screen.
            // StandardRecipeHandler.craft restores this screen before sending its normal fill request.
            journal.noteStorageIntent();
            boolean filled = false;
            try {
                filled = StandardRecipeHandler.super.craft(recipe, context);
                return filled;
            } finally {
                if (!filled) journal.clearStorageIntent();
            }
        }

        @Override
        public boolean supportsRecipe(EmiRecipe recipe) {
            net.minecraft.world.item.crafting.Recipe<?> backing = recipe.getBackingRecipe();
            return backing != null && backing.canCraftInDimensions(2, 2);
        }

        @Override
        public List<Slot> getInputSources(JournalMenu menu) {
            List<Slot> slots = new ArrayList<>();
            for (int i = JournalMenu.BAG_START; i < JournalMenu.BAG_START + menu.bagCount(); i++)
                slots.add(menu.getSlot(i));
            for (int i = JournalMenu.HOTBAR_START; i < JournalMenu.BAG_START; i++)
                slots.add(menu.getSlot(i));
            return slots;
        }

        @Override
        public List<Slot> getCraftingSlots(JournalMenu menu) {
            // EMI pads shaped ingredients to a 3x3 list, even for a 2x2 recipe.
            // Match its native InventoryRecipeHandler: missing cells are null, not
            // compacted away (otherwise ingredient index 4 has no destination).
            return EmiCraftingTargets.forRecipe(physicalCraftingSlots(menu), false);
        }

        @Override
        public List<Slot> getCraftingSlots(EmiRecipe recipe, JournalMenu menu) {
            // Shapeless EMI inputs are compact; do not introduce the shaped null gap.
            if (recipe instanceof EmiCraftingRecipe crafting && crafting.shapeless)
                return EmiCraftingTargets.forRecipe(physicalCraftingSlots(menu), true);
            return getCraftingSlots(menu);
        }

        private List<Slot> physicalCraftingSlots(JournalMenu menu) {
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