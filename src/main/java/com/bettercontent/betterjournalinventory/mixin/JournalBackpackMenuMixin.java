package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.JournalBackpackMenuAccess;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;

@Mixin(BackpackContainer.class)
public abstract class JournalBackpackMenuMixin implements JournalBackpackMenuAccess {
    @Unique private CraftingContainer betterjournalinventory$crafting;
    @Unique private ResultContainer betterjournalinventory$result;
    @Unique private Player betterjournalinventory$player;
    @Unique private int betterjournalinventory$resultIndex = -1;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void betterjournalinventory$addInventoryControls(int id, Player player, BackpackContext context, CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        StorageExtraSlotAppender appender = (StorageExtraSlotAppender) menu;
        int firstAdded = menu.slots.size();
        betterjournalinventory$player = player;
        betterjournalinventory$crafting = new TransientCraftingContainer(menu, 2, 2);
        betterjournalinventory$result = new ResultContainer();
        betterjournalinventory$resultIndex = menu.slots.size();
        appender.betterjournalinventory$addExtraSlot(new ResultSlot(player, betterjournalinventory$crafting,
            betterjournalinventory$result, 0, -2000, -2000));
        for (int i = 0; i < 4; i++)
            appender.betterjournalinventory$addExtraSlot(new Slot(betterjournalinventory$crafting, i, -2000, -2000));
        EquipmentSlot[] armor = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < armor.length; i++) {
            EquipmentSlot equipment = armor[i];
            appender.betterjournalinventory$addExtraSlot(new Slot(player.getInventory(), 39 - i, -2000, -2000) {
                @Override public boolean mayPlace(ItemStack stack) { return stack.canEquip(equipment, player); }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        appender.betterjournalinventory$addExtraSlot(new Slot(player.getInventory(), 40, -2000, -2000));
        // Native upgrade slots follow the real inventory in the menu protocol.
        // Move our extra real slots in front of them on both peers.
        int upgrades = ((BackpackContainer) (Object) this).upgradeSlots.size();
        if (upgrades > 0) {
            Collections.rotate(menu.slots.subList(firstAdded - upgrades, menu.slots.size()), 10);
            for (int i = firstAdded - upgrades; i < menu.slots.size(); i++) menu.slots.get(i).index = i;
            betterjournalinventory$resultIndex = firstAdded - upgrades;
        }
    }

    @Override public boolean betterjournalinventory$isUnified() { return betterjournalinventory$resultIndex >= 0; }
    @Override public int betterjournalinventory$craftResultSlot() { return betterjournalinventory$resultIndex; }
    @Override public int betterjournalinventory$craftInputStart() { return betterjournalinventory$resultIndex + 1; }
    @Override public int betterjournalinventory$armorStart() { return betterjournalinventory$resultIndex + 5; }
    @Override public int betterjournalinventory$offhandSlot() { return betterjournalinventory$resultIndex + 9; }

    @Override public boolean betterjournalinventory$craftingChanged(Container container) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (betterjournalinventory$crafting != null && container == betterjournalinventory$crafting
            && betterjournalinventory$player instanceof ServerPlayer serverPlayer) {
            var level = serverPlayer.level();
            ItemStack output = ItemStack.EMPTY;
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,
                betterjournalinventory$crafting, level);
            if (recipe.isPresent() && betterjournalinventory$result.setRecipeUsed(level, serverPlayer, recipe.get())) {
                ItemStack assembled = recipe.get().assemble(betterjournalinventory$crafting, level.registryAccess());
                if (assembled.isItemEnabled(level.enabledFeatures())) output = assembled;
            }
            betterjournalinventory$result.setItem(0, output);
            menu.setRemoteSlot(betterjournalinventory$resultIndex, output);
            serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(menu.containerId,
                menu.incrementStateId(), betterjournalinventory$resultIndex, output));
            menu.broadcastChanges();
            return true;
        }
        return false;
    }

    @Inject(method = "removed", at = @At("TAIL"))
    private void betterjournalinventory$returnCrafting(Player player, CallbackInfo ci) {
        if (betterjournalinventory$crafting != null && !player.level().isClientSide)
            ((MenuSlotAppender) this).betterjournalinventory$clearContainer(player, betterjournalinventory$crafting);
    }
}
