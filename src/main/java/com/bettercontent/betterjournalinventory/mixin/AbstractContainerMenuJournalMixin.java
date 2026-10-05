package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.JournalMenuAccess;
import com.bettercontent.betterjournalinventory.JournalQuickMove;
import com.bettercontent.betterjournalinventory.core.SurfacePlan;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Carries the journal surface state on every menu and routes the vanilla click
 * path's quick-move through the journal rule table. Ordinary clicks (pickup,
 * split, swap, drag, throw) stay entirely vanilla: the journal only ever adds
 * real slots.
 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuJournalMixin implements JournalMenuAccess {
    @Unique private SurfacePlan betterjournalinventory$plan;
    @Unique private int betterjournalinventory$bagStart = -1;
    @Unique private int betterjournalinventory$bagCount;
    @Unique private int betterjournalinventory$curiosStart = -1;
    @Unique private int betterjournalinventory$curiosCount;
    @Unique private int betterjournalinventory$extrasStart = -1;
    @Unique private CraftingContainer betterjournalinventory$crafting;
    @Unique private ResultContainer betterjournalinventory$result;
    @Unique private Player betterjournalinventory$player;
    @Unique private int betterjournalinventory$resultIndex = -1;

    @Override public SurfacePlan betterjournalinventory$plan() { return betterjournalinventory$plan; }

    @Override
    public void betterjournalinventory$initJournal(SurfacePlan plan, int bagStart, int bagCount,
                                                   int curiosStart, int curiosCount, int extrasStart) {
        this.betterjournalinventory$plan = plan;
        this.betterjournalinventory$bagStart = bagStart;
        this.betterjournalinventory$bagCount = bagCount;
        this.betterjournalinventory$curiosStart = curiosStart;
        this.betterjournalinventory$curiosCount = curiosCount;
        this.betterjournalinventory$extrasStart = extrasStart;
    }

    @Override
    public void betterjournalinventory$initCraft(Player player, CraftingContainer crafting,
                                                 ResultContainer result, int resultSlot) {
        this.betterjournalinventory$player = player;
        this.betterjournalinventory$crafting = crafting;
        this.betterjournalinventory$result = result;
        this.betterjournalinventory$resultIndex = resultSlot;
    }

    @Override public int betterjournalinventory$bagStart() { return betterjournalinventory$bagStart; }
    @Override public int betterjournalinventory$bagCount() { return betterjournalinventory$bagCount; }
    @Override public int betterjournalinventory$curiosStart() { return betterjournalinventory$curiosStart; }
    @Override public int betterjournalinventory$curiosCount() { return betterjournalinventory$curiosCount; }
    @Override public int betterjournalinventory$extrasStart() { return betterjournalinventory$extrasStart; }

    @Override
    public boolean betterjournalinventory$craftingChanged(Container container) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (betterjournalinventory$crafting == null || container != betterjournalinventory$crafting
            || !(betterjournalinventory$player instanceof ServerPlayer serverPlayer)) return false;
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

    @Inject(method = "removed", at = @At("TAIL"))
    private void betterjournalinventory$returnCrafting(Player player, CallbackInfo ci) {
        if (betterjournalinventory$crafting != null && !player.level().isClientSide)
            ((MenuSlotAppender) (Object) this).betterjournalinventory$clearContainer(player, betterjournalinventory$crafting);
    }

    @Redirect(method = "doClick",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack betterjournalinventory$journalQuickMove(AbstractContainerMenu self, Player player, int slotId) {
        return JournalQuickMove.handle(self, player, slotId);
    }
}
