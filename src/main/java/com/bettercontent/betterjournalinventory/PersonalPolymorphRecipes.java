package com.bettercontent.betterjournalinventory;

import com.illusivesoulworks.polymorph.common.crafting.RecipeSelection;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import java.util.Optional;

/** Optional bridge: the same player-recipe authority used by Polymorph's vanilla crafting hook. */
public final class PersonalPolymorphRecipes {
    private PersonalPolymorphRecipes() { }
    public static Optional<CraftingRecipe> getRecipe(AbstractContainerMenu menu, CraftingContainer matrix, Player player) {
        return RecipeSelection.getPlayerRecipe(menu, RecipeType.CRAFTING, matrix, player.level(), player);
    }
}
