package com.bettercontent.betterjournalinventory;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.p3pp3rf1y.sophisticatedcore.common.gui.ICraftingContainer;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeWrapper;
import java.util.List;

/** Menu-local native personal crafting. No upgrade item, saved inventory or storage wrapper. */
public final class PersonalCraftingComponent extends UpgradeContainerBase<PersonalCraftingComponent.Context, PersonalCraftingComponent> implements ICraftingContainer {
    public static final int DESCRIPTOR_ID = -2;
    private static final UpgradeContainerType<Context, PersonalCraftingComponent> TYPE =
        new UpgradeContainerType<>((player, id, context, type) -> { throw new IllegalStateException("Personal crafting is not an installed upgrade"); });
    private final StorageContainerMenuBase<?> menu;
    private final TransientCraftingContainer matrix;
    private final ResultContainer result = new ResultContainer();
    private final ResultSlot output;
    private boolean closed;
    private boolean initializing;

    public PersonalCraftingComponent(StorageContainerMenuBase<?> menu, Player player) {
        super(player, DESCRIPTOR_ID, new Context(), TYPE);
        this.menu = menu;
        matrix = new TransientCraftingContainer(menu, 2, 2);
        for (int i = 0; i < 4; i++) slots.add(new Slot(matrix, i, -100, -100));
        output = new ResultSlot(player, matrix, result, 0, -100, -100);
        slots.add(output);
        // The personal panel is permanently visible; EMI must not persist an open-upgrade id.
        setIsOpen(true);
    }
    public void matrixChanged(Container changed) {
        // Polymorph's native selection packet notifies the current menu with the player inventory.
        // Accept that callback as well as the vanilla transient matrix callback; never other containers.
        if ((changed != matrix && changed != player.getInventory()) || closed || player.level().isClientSide) return;
        var recipe = net.minecraftforge.fml.ModList.get().isLoaded("polymorph")
            ? PersonalPolymorphRecipes.getRecipe(menu, matrix, player)
            : player.level().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, matrix, player.level());
        ItemStack next = ItemStack.EMPTY;
        if (recipe.isPresent() && result.setRecipeUsed(player.level(), (net.minecraft.server.level.ServerPlayer) player, recipe.get()))
            next = recipe.get().assemble(matrix, player.level().registryAccess());
        result.setItem(0, next);
        if (!initializing && player.containerMenu == menu) menu.broadcastChanges();
    }
    @Override public void onInit() {
        // Native slot reconstruction calls onInit before every descriptor has been registered.
        // Compute the result, but leave initial/full synchronization to the native menu lifecycle.
        initializing = true;
        try { matrixChanged(matrix); } finally { initializing = false; }
    }
    @Override public void handleMessage(CompoundTag ignored) { /* no personal component settings */ }
    @Override public List<Slot> getRecipeSlots() { return List.copyOf(slots.subList(0, 4)); }
    @Override public Container getCraftMatrix() { return matrix; }
    @Override public void setRecipeUsed(ResourceLocation recipeId) {
        // Keep recipe matching/result authority on the server, not on an EMI-supplied id.
        matrixChanged(matrix);
    }
    @Override public RecipeType<?> getRecipeType() { return RecipeType.CRAFTING; }
    @Override public boolean shouldRefillCraftingGrid() { return false; }
    @Override public boolean allowsPickupAll(Slot slot) { return slot != output; }
    @Override public void onTakeFromSlot(Slot slot, Player player, ItemStack stack) {
        if (slot != output) { super.onTakeFromSlot(slot, player, stack); return; }
        // Vanilla InventoryMenu also drops the untransferred result after a partial quick move.
        // Preserve that remainder before native ingredient changes replace the derived result.
        ItemStack untransferred = output.getItem().copy();
        output.onTake(player, stack);
        if (!untransferred.isEmpty()) player.drop(untransferred, false);
    }
    public void close() {
        if (closed) return;
        closed = true;
        result.clearContent();
        if (!player.level().isClientSide) {
            for (int i = 0; i < matrix.getContainerSize(); i++) {
                ItemStack stack = matrix.removeItemNoUpdate(i);
                if (!stack.isEmpty()) {
                    if (!player.isAlive() || (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer && serverPlayer.hasDisconnected())) player.drop(stack, false);
                    else player.getInventory().placeItemBackInInventory(stack);
                }
            }
        }
    }
    public static final class Context implements IUpgradeWrapper {
        @Override public boolean isEnabled() { return true; }
        @Override public void setEnabled(boolean ignored) { }
        @Override public boolean canBeDisabled() { return false; }
        @Override public boolean hideSettingsTab() { return true; }
        @Override public ItemStack getUpgradeStack() { return ItemStack.EMPTY; }
    }
}
