package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.CombinedMenuAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeType;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.compat.recipeviewers.emi.EmiTransferRecipeMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reject invalid introduced-grid metadata before upstream fill AND its subsequent result click.
 * No message registration, encoding, extraction, insertion or click implementation is replaced.
 */
@Mixin(value = EmiTransferRecipeMessage.class, remap = false)
public abstract class PersonalCraftingTransferMetadataMixin {
    @Inject(method = "handleMessage", at = @At("HEAD"), cancellable = true)
    private static void validatePersonalTarget(EmiTransferRecipeMessage message, ServerPlayer player, CallbackInfo ci) {
        if (BuiltInRegistries.RECIPE_TYPE.get(message.recipeTypeId()) != RecipeType.CRAFTING
                || !(player.containerMenu instanceof StorageContainerMenuBase<?> menu)
                || !(menu instanceof CombinedMenuAccess access) || access.personalCrafting() == null
                || menu.getOpenOrFirstCraftingContainer(RecipeType.CRAFTING).orElse(null) != access.personalCrafting()) return;
        var personal = access.personalCrafting();
        var inputs = personal.getRecipeSlots().stream().map(slot -> slot.index).toList();
        boolean fits = player.level().getRecipeManager().byKey(message.recipeId())
            .map(recipe -> recipe.getType() == RecipeType.CRAFTING && recipe.canCraftInDimensions(2, 2)).orElse(true);
        // EMI also provides virtual crafting ids; four native cells and native result matching
        // remain authoritative when there is no registered recipe under the display id.
        int resultIndex = personal.getSlots().get(4).index;
        if (!fits || message.stacks().size() != 4 || !message.crafting().equals(inputs)
                || message.action() < 0 || message.action() > 2
                || (message.action() != 0 && message.output() != resultIndex)) ci.cancel();
    }
}
