package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.PersonalPolymorphRecipes;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import top.theillusivec4.curios.common.inventory.container.CuriosContainer;
import top.theillusivec4.curios.common.inventory.container.CuriosContainerV2;
import java.util.Optional;

/** Curios owns a separate matrix/lookup, bypassing Polymorph's vanilla and FastBench hooks. */
@Mixin(value = {CuriosContainer.class, CuriosContainerV2.class}, remap = false)
public abstract class NativeCuriosPolymorphMixin {
    @Redirect(method = {"slotsChanged", "m_6199_"}, at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;", remap = true),
        remap = false, require = 1)
    private Optional<CraftingRecipe> journal$nativePlayerRecipe(RecipeManager manager,
            RecipeType<CraftingRecipe> type, Container matrix, Level level) {
        var crafting = (CraftingContainer) matrix;
        if (!ModList.get().isLoaded("polymorph")) return manager.getRecipeFor(type, crafting, level);
        var menu = (CuriosContainer) (Object) this;
        return PersonalPolymorphRecipes.getRecipe((AbstractContainerMenu) (Object) this, crafting, menu.player);
    }
}
