package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.BagFace;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import java.util.Optional;
import java.util.function.Predicate;

/** Vanilla hotbar plus authoritative full native storage; no independently stored main grid. */
public final class BagFaceBinding {
    private BagFaceBinding() {}
    public static final class View implements BagFace.ItemStackView {
        public final ItemStack stack;
        public View(ItemStack stack) { this.stack = stack; }
        @Override public boolean isEmpty() { return stack.isEmpty(); }
        @Override public int count() { return stack.getCount(); }
        @Override public void setCount(int count) { stack.setCount(count); }
        @Override public boolean sameAs(BagFace.ItemStackView other) { return ItemStack.isSameItemSameTags(stack, ((View) other).stack); }
        @Override public int maxStackSize() { return stack.getMaxStackSize(); }
        @Override public BagFace.ItemStackView copy() { return new View(stack.copy()); }
    }
    public static Optional<InventoryHandler> bag(Player player) { return access(player).flatMap(PortableStorageAccess::handler); }
    public static Optional<PortableStorageAccess> access(Player player) { return PortableStorageAccess.resolve(player, PortableStorageAccess.binding(player)); }
    public static BagFace.Face face(Inventory inventory) {
        var access = access(inventory.player).orElse(null);
        return new BagFace.Face() {
            @Override public BagFace.ItemStackView hotbar(int i) { return new View(inventory.items.get(i)); }
            @Override public void hotbarSet(int i, BagFace.ItemStackView stack) { inventory.items.set(i, ((View) stack).stack); inventory.setChanged(); }
            @Override public int capacity() { return access == null ? 0 : access.capacity(); }
            @Override public BagFace.ItemStackView bag(int b) { return new View(access == null ? ItemStack.EMPTY : access.item(b)); }
            @Override public void bagSet(int b, BagFace.ItemStackView stack) {
                if (access != null && access.replace(b, ((View) stack).stack)) access.markChanged(b);
            }
            @Override public boolean bagMayPlace(int b, BagFace.ItemStackView stack) { return access != null && access.mayPlace(b, ((View) stack).stack); }
            @Override public int bagLimit(int b) { return access == null ? 0 : access.limit(b, access.item(b)); }
            @Override public int bagLimit(int b, BagFace.ItemStackView stack) { return access == null ? 0 : access.limit(b, ((View) stack).stack); }
        };
    }
    public static boolean pickup(Inventory inventory, ItemStack stack) {
        if (stack.isEmpty()) return false;
        int before = stack.getCount();
        ItemStack remainder = stack.copy();
        var access = access(inventory.player).orElse(null);
        for (int i = 0; i < BagFace.HOTBAR && !remainder.isEmpty(); i++) {
            ItemStack present = inventory.items.get(i);
            if (!present.isEmpty() && ItemStack.isSameItemSameTags(present, remainder)) {
                int moved = Math.min(remainder.getCount(), Math.max(0, present.getMaxStackSize() - present.getCount()));
                if (moved > 0) { present.grow(moved); remainder.shrink(moved); inventory.setChanged(); }
            }
        }
        if (access != null) for (int b = 0; b < access.capacity() && !remainder.isEmpty(); b++)
            if (!access.item(b).isEmpty()) remainder = access.insert(b, remainder, false);
        for (int i = 0; i < BagFace.HOTBAR && !remainder.isEmpty(); i++) if (inventory.items.get(i).isEmpty()) {
            int moved = Math.min(remainder.getCount(), remainder.getMaxStackSize());
            ItemStack placed = remainder.copy(); placed.setCount(moved); inventory.items.set(i, placed);
            remainder.shrink(moved); inventory.setChanged();
        }
        if (access != null) for (int b = 0; b < access.capacity() && !remainder.isEmpty(); b++) remainder = access.insert(b, remainder, false);
        stack.setCount(remainder.getCount());
        return stack.getCount() < before;
    }
    private static int decode(Player player, int inventoryIndex) {
        return BagFace.bagSlotOf(inventoryIndex, PortableStorageAccess.binding(player).capacity());
    }
    public static Boolean addAt(Inventory inventory, int index, ItemStack stack) {
        if (!BagFace.isMainFace(index) && !BagFace.isVirtual(index, PortableStorageAccess.binding(inventory.player).capacity())) return null;
        int b = decode(inventory.player, index);
        var access = access(inventory.player).orElse(null);
        if (access == null || b < 0 || stack.isEmpty()) return false;
        int before = stack.getCount(); ItemStack remainder = access.insert(b, stack, false); stack.setCount(remainder.getCount());
        return stack.getCount() < before;
    }
    private static boolean addressed(Player player, int index) {
        return BagFace.isMainFace(index) || BagFace.isVirtual(index, PortableStorageAccess.binding(player).capacity());
    }
    public static ItemStack faceGet(Player player, int index) {
        if (!addressed(player, index)) return null;
        int b = decode(player, index); return access(player).map(a -> a.item(b)).orElse(ItemStack.EMPTY);
    }
    public static Boolean faceSet(Player player, int index, ItemStack stack) {
        if (!addressed(player, index)) return null;
        int b = decode(player, index);
        boolean set = access(player).map(a -> a.replace(b, stack)).orElse(false);
        if (!set && !stack.isEmpty() && !player.level().isClientSide) {
            ItemStack remainder = stack.copy(); pickup(player.getInventory(), remainder); if (!remainder.isEmpty()) player.drop(remainder, false);
        }
        return true;
    }
    public static ItemStack faceExtract(Player player, int index, int amount) {
        if (!addressed(player, index)) return null;
        int b = decode(player, index); return access(player).map(a -> a.extract(b, amount, false)).orElse(ItemStack.EMPTY);
    }
    public static ItemStack faceTake(Player player, int index) {
        if (!addressed(player, index)) return null;
        int b = decode(player, index); return access(player).map(a -> a.extract(b, a.item(b).getCount(), false)).orElse(ItemStack.EMPTY);
    }
    public static void faceRemoveStack(Player player, ItemStack stack) {
        var access = access(player).orElse(null);
        if (access == null) return;
        for (int b = 0; b < access.capacity(); b++) if (access.item(b) == stack && access.replace(b, ItemStack.EMPTY)) access.markChanged(b);
    }
    public static Boolean faceValid(Player player, int index, ItemStack stack) {
        if (!addressed(player, index)) return null;
        int b = decode(player, index); return access(player).map(a -> a.mayPlace(b, stack)).orElse(false);
    }
    private static boolean recipeEligible(ItemStack stack) {
        return !stack.isEmpty() && !stack.isDamaged() && !stack.isEnchanted() && !stack.hasCustomHoverName();
    }
    public static void accountAll(Player player, net.minecraft.world.entity.player.StackedContents contents, Inventory inventory) {
        for (int i = 0; i < BagFace.HOTBAR; i++) contents.accountSimpleStack(inventory.items.get(i));
        access(player).ifPresent(a -> { for (int b = 0; b < a.capacity(); b++) if (recipeEligible(a.item(b)))
            contents.accountStack(a.item(b), a.item(b).getCount()); });
    }
    /** Recipe-book-only lookup may emit a full-capacity virtual index; general free-slot APIs never do. */
    public static int findMatch(Player player, ItemStack stack, Inventory inventory) {
        if (stack.isEmpty()) return -1;
        for (int i = 0; i < BagFace.HOTBAR; i++) if (recipeEligible(inventory.items.get(i)) && ItemStack.isSameItemSameTags(inventory.items.get(i), stack)) return i;
        var access = access(player).orElse(null);
        if (access != null) for (int b = 0; b < access.capacity(); b++) if (recipeEligible(access.item(b)) && ItemStack.isSameItemSameTags(access.item(b), stack))
            return b < BagFace.WINDOW ? BagFace.MAIN_START + b : BagFace.virtualOf(b, access.capacity());
        return -1;
    }
    /** Ordinary picker addresses only hotbar and the 27 physical alias cells, never virtual indices. */
    public static int findWindowMatch(Player player, ItemStack stack, Inventory inventory) {
        if (stack.isEmpty()) return -1;
        for (int i = 0; i < BagFace.HOTBAR; i++) if (ItemStack.isSameItemSameTags(inventory.items.get(i), stack)) return i;
        var access = access(player).orElse(null);
        if (access != null) for (int b = 0; b < Math.min(BagFace.WINDOW, access.capacity()); b++)
            if (!access.item(b).isEmpty() && ItemStack.isSameItemSameTags(access.item(b), stack)) return BagFace.MAIN_START + b;
        return -1;
    }
    public static void pickSlot(Inventory inventory, int index) {
        if (index >= 0 && index < BagFace.HOTBAR) { inventory.selected = index; return; }
        if (!BagFace.isMainFace(index)) return;
        var access = access(inventory.player).orElse(null);
        int bagIndex = index - BagFace.MAIN_START;
        if (access == null || bagIndex >= access.capacity() || access.item(bagIndex).isEmpty()) return;
        int selected = inventory.getSuitableHotbarSlot();
        // The existing vanilla pick packet performs the authoritative server transaction.
        // Client preview selects the target but never drops or optimistically rewrites native storage.
        if (inventory.player.level().isClientSide) { inventory.selected = selected; return; }
        ItemStack source = access.item(bagIndex);
        ItemStack picked = access.extract(bagIndex, Math.min(source.getCount(), source.getMaxStackSize()), false);
        if (picked.isEmpty()) return;
        ItemStack displaced = inventory.items.get(selected);
        inventory.selected = selected; inventory.items.set(selected, picked); inventory.setChanged();
        if (!displaced.isEmpty()) {
            ItemStack remainder = access.insert(bagIndex, displaced, false);
            pickup(inventory, remainder);
            if (!remainder.isEmpty()) inventory.player.drop(remainder, false);
        }
    }
    public static void setPickedItem(Inventory inventory, ItemStack stack) {
        int index = findWindowMatch(inventory.player, stack, inventory);
        if (index >= 0) pickSlot(inventory, index);
        // Survival never creates a requested stack that is not already owned.
    }

    public static Integer freeSlot(Player player, Inventory inventory) {
        for (int i = 0; i < BagFace.HOTBAR; i++) if (inventory.items.get(i).isEmpty()) return i;
        var access = access(player).orElse(null);
        if (access != null) for (int b = 0; b < Math.min(BagFace.WINDOW, access.capacity()); b++) if (access.item(b).isEmpty()) return BagFace.MAIN_START + b;
        return -1;
    }
    public static Integer mergeSlot(Player player, ItemStack incoming, Inventory inventory) {
        for (int i = 0; i < BagFace.HOTBAR; i++) {
            ItemStack s = inventory.items.get(i);
            if (ItemStack.isSameItemSameTags(s, incoming) && s.getCount() < s.getMaxStackSize()) return i;
        }
        var access = access(player).orElse(null);
        if (access != null) for (int b = 0; b < Math.min(BagFace.WINDOW, access.capacity()); b++) {
            ItemStack s = access.item(b);
            if (!s.isEmpty() && ItemStack.isSameItemSameTags(s, incoming) && access.mayPlace(b, incoming) && s.getCount() < access.limit(b, incoming)) return BagFace.MAIN_START + b;
        }
        return -1;
    }
    public static int count(Player player, Predicate<ItemStack> predicate) {
        long count = 0;
        Inventory inv = player.getInventory();
        for (int i = 0; i < BagFace.HOTBAR; i++) if (predicate.test(inv.items.get(i))) count += inv.items.get(i).getCount();
        for (ItemStack s : inv.armor) if (predicate.test(s)) count += s.getCount();
        for (ItemStack s : inv.offhand) if (predicate.test(s)) count += s.getCount();
        var access = access(player).orElse(null);
        if (access != null) for (int b = 0; b < access.capacity(); b++) if (predicate.test(access.item(b))) count += access.item(b).getCount();
        return (int)Math.min(Integer.MAX_VALUE, count);
    }
    public static int clearMatching(Player player, Predicate<ItemStack> predicate, int maximum, net.minecraft.world.Container extra) {
        boolean countOnly = maximum == 0;
        int budget = maximum <= 0 ? Integer.MAX_VALUE : maximum;
        int matched = 0;
        Inventory inv = player.getInventory();
        java.util.List<ItemStack> physical = new java.util.ArrayList<>();
        for (int i = 0; i < BagFace.HOTBAR; i++) physical.add(inv.items.get(i));
        physical.addAll(inv.armor); physical.addAll(inv.offhand);
        for (ItemStack stack : physical) {
            int amount = net.minecraft.world.ContainerHelper.clearOrCountMatchingItems(stack, predicate, budget - matched, countOnly);
            matched = (int)Math.min(Integer.MAX_VALUE, (long)matched + amount);
        }
        var access = access(player).orElse(null);
        if (access != null) for (int b = 0; b < access.capacity() && (countOnly || matched < budget); b++) {
            ItemStack stack = access.item(b);
            if (!stack.isEmpty() && predicate.test(stack)) {
                int amount = countOnly ? stack.getCount() : access.extract(b, Math.min(stack.getCount(), budget - matched), false).getCount();
                matched = (int)Math.min(Integer.MAX_VALUE, (long)matched + amount);
            }
        }
        matched = (int)Math.min(Integer.MAX_VALUE, (long)matched + net.minecraft.world.ContainerHelper.clearOrCountMatchingItems(extra, predicate, budget - matched, countOnly));
        ItemStack cursor = player.containerMenu.getCarried();
        matched = (int)Math.min(Integer.MAX_VALUE, (long)matched + net.minecraft.world.ContainerHelper.clearOrCountMatchingItems(cursor, predicate, budget - matched, countOnly));
        if (!countOnly) { if (cursor.isEmpty()) player.containerMenu.setCarried(ItemStack.EMPTY); inv.setChanged(); }
        return matched;
    }

    /** Ready-lifecycle migration only: preserve validated remainders even if insertion was partial. */
    public static void drainLegacy(Inventory inventory, Player player) {
        if (player.level().isClientSide) return;
        for (int i = BagFace.MAIN_START; i < BagFace.MAIN_END; i++) {
            ItemStack stack = inventory.items.get(i);
            if (stack.isEmpty()) continue;
            inventory.items.set(i, ItemStack.EMPTY);
            pickup(inventory, stack);
            if (!stack.isEmpty()) player.drop(stack, false);
        }
    }
}
