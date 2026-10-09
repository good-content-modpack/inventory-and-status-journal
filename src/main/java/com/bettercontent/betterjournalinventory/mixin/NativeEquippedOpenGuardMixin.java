package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.NativeEquipmentSchema;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkHooks;
import net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.network.BackpackOpenMessage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.common.inventory.container.CuriosContainerProvider;

/** Recheck equipped opening context on the server before native construction can initialize a root. */
@Mixin(value = BackpackOpenMessage.class, remap = false)
public abstract class NativeEquippedOpenGuardMixin {
    @Shadow @Final private int slotIndex;
    @Shadow @Final private String identifier;
    @Shadow @Final private String handlerName;
    @Inject(method = "handleMessage", at = @At("HEAD"), cancellable = true)
    private static void existingEquippedRootOnly(ServerPlayer player, BackpackOpenMessage message, CallbackInfo callback) {
        NativeEquippedOpenGuardMixin request = (NativeEquippedOpenGuardMixin) (Object) message;
        if (request.slotIndex != 0 || !"better_backpack".equals(request.identifier) || !"curios".equals(request.handlerName)) return;
        var capability = CuriosApi.getCuriosInventory(player).resolve();
        boolean schemaReady = capability.isPresent() && NativeEquipmentSchema.TYPES.stream().allMatch(type ->
            capability.get().getStacksHandler(type).map(handler -> handler.getSlots() == 1).orElse(false));
        ItemStack bag = capability.flatMap(handler -> handler.getStacksHandler("better_backpack"))
            .filter(handler -> handler.getSlots() == 1).map(handler -> handler.getStacks().getStackInSlot(0)).orElse(ItemStack.EMPTY);
        boolean existing = bag.getCapability(CapabilityBackpackWrapper.BACKPACK_WRAPPER_CAPABILITY)
            .map(wrapper -> wrapper.getContentsUuid().isPresent()).orElse(false);
        if (schemaReady && existing && player.containerMenu.getCarried().isEmpty()) return;
        callback.cancel();
        // Native close semantics handle any carried stack before another native menu opens.
        player.closeContainer();
        if (schemaReady) NetworkHooks.openScreen(player, new CuriosContainerProvider());
    }
}
