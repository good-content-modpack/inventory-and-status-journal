package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.BagFace;
import com.bettercontent.betterjournalinventory.core.CraftingCapacity;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.entity.player.StackedContents;
import top.theillusivec4.curios.common.inventory.CurioSlot;

/**
 * The journal inventory: one vanilla-hosted menu that IS the player's storage.
 * Craft, hotbar, the full bag block, armor, offhand and curios are all real
 * slots; {@code clicked}/{@code doClick}, sync, prediction and the recipe book
 * are vanilla's own implementations. The only menu contract this class writes
 * is {@link #quickMoveStack}, mirroring vanilla {@code InventoryMenu} with the
 * bag standing in for the main grid. Crafting results are computed by vanilla
 * {@code CraftingMenu.slotChangedCraftingGrid}.
 */
public class JournalMenu extends RecipeBookMenu<CraftingContainer> {
    public static final int RESULT = 0;
    public static final int CRAFT_START = 1;
    public static final int HOTBAR_START = 5;
    public static final int HOTBAR_COUNT = 9;
    public static final int BAG_START = 14;
    public static final int CURIOS_COUNT = 24;

    private final Player owner;
    private final StorageBinding binding;
    public StorageBinding binding() { return binding; }
    public int bagStart() { return BAG_START; }
    public int bagCount() { return binding.capacity(); }
    public int armorStart() { return binding.armorStart(); }
    public int offhandSlot() { return binding.offhandSlot(); }
    public int curiosStart() { return binding.curiosStart(); }
    private final TransientCraftingContainer craftSlots = new TransientCraftingContainer(this, 2, 2);
    private final ResultContainer resultSlots = new ResultContainer();
    private final JournalBagContainer bag;

    public JournalMenu(int id, Inventory inventory) {
        this(id, inventory, PortableStorageAccess.binding(inventory.player));
    }
    public JournalMenu(int id, Inventory inventory, StorageBinding binding) {
        super(JournalMenus.JOURNAL, id);
        this.owner = inventory.player;
        this.binding = binding;
        StorageTransfers.bindOwner(this,inventory.player);
        this.bag = new JournalBagContainer(inventory.player, binding);
        this.addSlot(new ResultSlot(inventory.player, this.craftSlots, this.resultSlots, RESULT, 0, 0));
        for (int i = 0; i < 4; i++) this.addSlot(new Slot(this.craftSlots, i, 0, 0));
        for (int i = 0; i < HOTBAR_COUNT; i++) this.addSlot(new Slot(inventory, i, 0, 0));
        for (int i = 0; i < bagCount(); i++) this.addSlot(new JournalBagSlot(this.bag, inventory.player, i, 0, 0));
        EquipmentSlot[] armor = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < armor.length; i++) {
            EquipmentSlot equipment = armor[i];
            this.addSlot(new Slot(inventory, 36 + equipment.getIndex(), 0, 0) {
                @Override public boolean mayPlace(ItemStack stack) { return stack.canEquip(equipment, inventory.player); }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        this.addSlot(new Slot(inventory, 40, 0, 0));
        JournalCurioSlot.addBlock(this, inventory.player, CURIOS_COUNT);
    }

    public static JournalMenu fromBuffer(int id, Inventory inventory, net.minecraft.network.FriendlyByteBuf buf) {
        StorageBinding binding = StorageBinding.read(buf);
        PortableStorageAccess.acceptClientBinding(inventory.player, binding);
        return new JournalMenu(id, inventory, binding);
    }

    public JournalBagContainer bag() { return this.bag; }

    // ---- vanilla semantics, mirrored with the bag as the main grid ----

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack moved = ItemStack.EMPTY;
        if (index < 0 || index >= this.slots.size() || PortableStorageAccess.resolve(player,binding).isEmpty() && binding.capacity()>0) return moved;
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) return moved;
        ItemStack live = slot.getItem();
        moved = live.copy();
        EquipmentSlot equip = Mob.getEquipmentSlotForItem(live);
        int bagEnd = BAG_START + bagCount();
        int hotbarEnd = HOTBAR_START + HOTBAR_COUNT;
        if (index == RESULT) {
            // ResultSlot.onTake consumes one complete recipe. Never partially move its output
            // and then let vanilla consume inputs/drop the remainder when total storage is full.
            if (!canFitCraftResult(live) || !moveToStorage(live)) return ItemStack.EMPTY;
            slot.onQuickCraft(live, moved);
        } else if (index >= CRAFT_START && index < HOTBAR_START) {
            if (!moveToStorage(live)) return ItemStack.EMPTY;
        } else if (equip.getType() == EquipmentSlot.Type.ARMOR) {
            int armorSlot = armorStart() + (EquipmentSlot.HEAD.getIndex() - equip.getIndex());
            if (armorSlot >= armorStart() && armorSlot < offhandSlot() && !this.slots.get(armorSlot).hasItem()
                && this.slots.get(armorSlot).mayPlace(live)) {
                if (!this.moveItemStackTo(live, armorSlot, armorSlot + 1, false)) return ItemStack.EMPTY;
            } else if (!moveToStorage(live)) return ItemStack.EMPTY;
        } else if (equip == EquipmentSlot.OFFHAND && !this.slots.get(offhandSlot()).hasItem()
            && this.slots.get(offhandSlot()).mayPlace(live)) {
            if (!this.moveItemStackTo(live, offhandSlot(), offhandSlot() + 1, false)) return ItemStack.EMPTY;
        } else if (index >= HOTBAR_START && index < hotbarEnd) {
            if (!this.moveItemStackTo(live, BAG_START, bagEnd, false)) return ItemStack.EMPTY;
        } else if (index >= BAG_START && index < bagEnd) {
            if (!this.moveItemStackTo(live, HOTBAR_START, hotbarEnd, false)) return ItemStack.EMPTY;
        } else if (!moveToStorage(live)) {
            return ItemStack.EMPTY;
        }
        if (live.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (live.getCount() == moved.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, live);
        if (index == RESULT) player.drop(live, false);
        return moved;
    }

    @Override protected boolean moveItemStackTo(ItemStack stack, int start, int end, boolean reverse) {
        return StorageTransfers.move(this,owner,stack,start,end,reverse);
    }

    /** Movement uses the authoritative native storage boundary. */
    private boolean moveToStorage(ItemStack stack) {
        boolean moved = this.moveItemStackTo(stack, BAG_START, BAG_START + bagCount(), false);
        // A successful bag merge can still leave a remainder: do not short-circuit the hotbar.
        if (!stack.isEmpty()) moved = this.moveItemStackTo(stack, HOTBAR_START, HOTBAR_START + HOTBAR_COUNT, false) || moved;
        return moved;
    }

    private boolean canFitCraftResult(ItemStack output) {
        int[] capacities = new int[bagCount() + HOTBAR_COUNT];
        for (int i = 0; i < capacities.length; i++) {
            int index = i < bagCount() ? BAG_START + i : HOTBAR_START + i - bagCount();
            Slot target = this.slots.get(index);
            ItemStack present = target.getItem();
            capacities[i] = CraftingCapacity.available(target.isActive() && target.mayPlace(output),
                present.isEmpty(), ItemStack.isSameItemSameTags(present, output), present.getCount(),
                target.getMaxStackSize(output), i < bagCount() ? Integer.MAX_VALUE : output.getMaxStackSize());
        }
        return CraftingCapacity.fits(output.getCount(), capacities);
    }

    // ---- crafting: vanilla's own recompute ----

    @Override
    public void slotsChanged(Container container) {
        com.bettercontent.betterjournalinventory.mixin.CraftingGridInvoker.betterjournalinventory$recompute(
            this, this.owner.level(), this.owner, this.craftSlots, this.resultSlots);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.resultSlots.clearContent();
        if (!player.level().isClientSide) this.clearContainer(player, this.craftSlots);
    }

    @Override public boolean stillValid(Player player) {
        // The END lifecycle owns the normal close/reopen on rebinding. Letting vanilla
        // close first would lose the journal reopen intent. All actions reject stale bindings.
        return player==owner && player.isAlive() && !player.isRemoved();
    }
    @Override public void handlePlacement(boolean all, net.minecraft.world.item.crafting.Recipe<?> recipe, net.minecraft.server.level.ServerPlayer player) {
        if(stillValid(player) && binding.equals(PortableStorageAccess.binding(player)))super.handlePlacement(all,recipe,player);
    }

    // ---- recipe book contract ----

    @Override public void fillCraftSlotsStackedContents(StackedContents contents) { this.craftSlots.fillStackedContents(contents); }
    @Override public void clearCraftingContent() { this.resultSlots.clearContent(); this.craftSlots.clearContent(); }
    @Override public boolean recipeMatches(Recipe<? super CraftingContainer> recipe) { return recipe.matches(this.craftSlots, this.owner.level()); }
    @Override public int getResultSlotIndex() { return RESULT; }
    @Override public int getGridWidth() { return this.craftSlots.getWidth(); }
    @Override public int getGridHeight() { return this.craftSlots.getHeight(); }
    @Override public int getSize() { return 5; }
    @Override public RecipeBookType getRecipeBookType() { return RecipeBookType.CRAFTING; }
    @Override public boolean shouldMoveToInventory(int index) { return index != this.getResultSlotIndex(); }
}
