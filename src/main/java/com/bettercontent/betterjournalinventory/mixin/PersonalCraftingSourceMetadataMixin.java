package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.CombinedMenuAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.compat.recipeviewers.common.CraftingContainerRecipeTransferHandlerServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

/** Validate introduced grid/source metadata; all extraction, insertion and packets remain upstream. */
@Mixin(value = CraftingContainerRecipeTransferHandlerServer.class, remap = false)
public abstract class PersonalCraftingSourceMetadataMixin {
    @Inject(method = "setItemsWithStacks", at = @At("HEAD"), cancellable = true)
    private static void genuineFourCellTarget(Player player, ResourceLocation recipeId, RecipeType<?> type,
            List<ItemStack> stacks, List<Integer> crafting, List<Integer> sources, boolean maxTransfer, CallbackInfo ci) {
        if (type != RecipeType.CRAFTING || !(player.containerMenu instanceof StorageContainerMenuBase<?> menu)
            || !(menu instanceof CombinedMenuAccess access) || access.personalCrafting() == null
            || menu.getOpenOrFirstCraftingContainer(RecipeType.CRAFTING).orElse(null) != access.personalCrafting()) return;
        List<Integer> expected = access.personalCrafting().getRecipeSlots().stream().map(slot -> slot.index).toList();
        boolean fits = player.level().getRecipeManager().byKey(recipeId)
            .map(recipe -> recipe.getType() == RecipeType.CRAFTING && recipe.canCraftInDimensions(2, 2)).orElse(true); // native EMI virtual ids have no RecipeManager entry
        if (type != RecipeType.CRAFTING || !fits || stacks.size() != 4 || !crafting.equals(expected)) ci.cancel();
    }
    @ModifyVariable(method = "setItemsWithStacks", at = @At("HEAD"), argsOnly = true, index = 5)
    private static List<Integer> equipmentNotSources(List<Integer> sources, Player player, ResourceLocation recipeId,
            RecipeType<?> type, List<ItemStack> stacks, List<Integer> crafting, List<Integer> requestedSources, boolean maxTransfer) {
        if (!(player.containerMenu instanceof StorageContainerMenuBase<?> menu)
            || !(menu instanceof CombinedMenuAccess access) || access.personalCrafting() == null) return sources;
        return sources.stream().filter(index -> index >= 0 && index < menu.getTotalSlotsNumber())
            .filter(index -> !access.equipmentSlots().contains(menu.getSlot(index))).toList();
    }
}
