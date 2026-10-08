package com.bettercontent.journaltestsupport;

import com.bettercontent.betterjournalinventory.JournalBagContainer;
import com.bettercontent.betterjournalinventory.JournalBagSlot;
import com.bettercontent.betterjournalinventory.PortableStorageAccess;
import com.bettercontent.betterjournalinventory.StorageBinding;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.settings.memory.MemorySettingsCategory;
import net.p3pp3rf1y.sophisticatedcore.upgrades.stack.StackUpgradeItem;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Destructive, fixture-only real native storage/capability rows. No replacement storage model.
 * Native API oracle: BackpackItem slot suppliers, InventoryHandler limits/serialized NBT,
 * MemorySettingsCategory, and legal UpgradeHandler insertion in the pinned 7916595/7916619 jars.
 * The parent owns dispatch, manifest, row evidence, and isolated-world cleanup.
 */
public final class NativeStorageContract {
    private static final List<String> IDS = List.of(
        "native.capacity.none", "native.capacity.backpack", "native.capacity.copper_backpack",
        "native.capacity.iron_backpack", "native.capacity.gold_backpack", "native.capacity.diamond_backpack",
        "native.capacity.netherite_backpack", "native.simulation.no_bag", "native.simulation.virgin",
        "native.simulation.equipped", "native.forge.main_full", "native.forge.joined_gear",
        "native.forge.directional", "native.forge.stale_replacement", "native.forge.return_same_bag",
        "native.storage.nbt_distinct", "native.storage.memory_filter", "native.stack_limit64",
        "native.stack_limit128", "native.stack_limit256", "native.stack_limit_max_pinned");
    private NativeStorageContract() {}
    public static List<String> ids() { return IDS; }

    public static void run(ServerPlayer player, String caseId) {
        require(caseId != null && IDS.contains(caseId), "unknown native fixture case " + caseId);
        require(!player.getAbilities().instabuild, "native fixture requires the parent's survival session");
        var worn = CuriosApi.getCuriosInventory(player).resolve().orElseThrow()
            .getStacksHandler("better_backpack").orElseThrow().getStacks();
        require(worn.getSlots() > 0, "Curios better_backpack capability is not ready");
        // Every row uses fresh disposable bags. The original bag and all physical cells are restored,
        // including stranded raw-main cells, without moving player-owned contents through test bags.
        ItemStack originalBag = worn.getStackInSlot(0);
        List<ItemStack> main = copies(player.getInventory().items);
        List<ItemStack> armor = copies(player.getInventory().armor);
        List<ItemStack> offhand = copies(player.getInventory().offhand);
        try {
            for (int i = 0; i < 9; i++) player.getInventory().items.set(i, ItemStack.EMPTY);
            if (caseId.startsWith("native.capacity.")) capacity(player, caseId.substring("native.capacity.".length()), caseId);
            else switch (caseId) {
                case "native.simulation.no_bag" -> noBagSimulation(player, caseId);
                case "native.simulation.virgin" -> virginSimulation(player, caseId);
                case "native.simulation.equipped" -> equippedSimulation(player, caseId);
                case "native.forge.main_full" -> mainView(player, caseId);
                case "native.forge.joined_gear" -> gearViews(player, caseId, false);
                case "native.forge.directional" -> gearViews(player, caseId, true);
                case "native.forge.stale_replacement" -> stale(player, caseId, false);
                case "native.forge.return_same_bag" -> stale(player, caseId, true);
                case "native.storage.nbt_distinct" -> distinctNbt(player, caseId);
                case "native.storage.memory_filter" -> memoryFilter(player, caseId);
                case "native.stack_limit64" -> stackLimit(player, caseId, null, 64);
                case "native.stack_limit128" -> stackLimit(player, caseId, "stack_upgrade_tier_1", 128);
                case "native.stack_limit256" -> stackLimit(player, caseId, "stack_upgrade_tier_2", 256);
                case "native.stack_limit_max_pinned" -> stackLimit(player, caseId, "stack_upgrade_omega_tier", Integer.MAX_VALUE);
                default -> throw new IllegalStateException("unhandled native fixture case " + caseId);
            }
        } finally {
            worn.setStackInSlot(0, originalBag);
            restore(player.getInventory().items, main); restore(player.getInventory().armor, armor);
            restore(player.getInventory().offhand, offhand);
            player.getInventory().setChanged();
            PortableStorageAccess.ensureInitialized(player);
            // Native Player routes vertical to main, horizontal to gear (Forge 47.4.22).
            player.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP);
        }
    }
    private static List<ItemStack> copies(List<ItemStack> source) {
        var out = new ArrayList<ItemStack>(); for (ItemStack stack : source) out.add(stack.copy()); return out;
    }
    private static void restore(List<ItemStack> target, List<ItemStack> saved) {
        for (int i = 0; i < saved.size(); i++) target.set(i, saved.get(i));
    }
    private static void require(boolean condition, String detail) { if (!condition) throw new IllegalStateException(detail); }
    private static ItemStack marked(String label, int count) {
        ItemStack stack = new ItemStack(Items.COBBLESTONE, count);
        var marker = new CompoundTag(); marker.putString("label", label); marker.putInt("sequence", 7916595);
        var entries = new ListTag(); var first = new CompoundTag(); first.putString("value", "native α");
        var second = new CompoundTag(); second.putLong("value", 7916619L); entries.add(first); entries.add(second);
        marker.put("ordered", entries); stack.getOrCreateTag().put("native_contract", marker); return stack;
    }
    private static void same(ItemStack expected, ItemStack actual, String detail) {
        require(expected.isEmpty() == actual.isEmpty() && expected.getCount() == actual.getCount()
            && (expected.isEmpty() || JournalContract.key(expected).equals(JournalContract.key(actual))),
            detail + " expected=" + expected.getCount() + ":" + JournalContract.key(expected)
                + " actual=" + actual.getCount() + ":" + JournalContract.key(actual));
    }
    private static ItemStack equip(ServerPlayer player, String tier, boolean initialize) {
        var worn = CuriosApi.getCuriosInventory(player).resolve().orElseThrow()
            .getStacksHandler("better_backpack").orElseThrow().getStacks();
        ItemStack stack = tier.equals("none") ? ItemStack.EMPTY : new ItemStack(JournalContract.item("sophisticatedbackpacks:" + tier));
        worn.setStackInSlot(0, stack);
        if (initialize) PortableStorageAccess.ensureInitialized(player);
        // Query only the existing native vertical-main override, never attach a fake handler.
        player.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP);
        return stack;
    }
    private static FixtureBackpack.Access nativeBag(ServerPlayer player) {
        return FixtureBackpack.equipped(player).orElseThrow(() -> new IllegalStateException("missing initialized native backpack"));
    }
    private static PortableStorageAccess access(ServerPlayer player) {
        return PortableStorageAccess.resolve(player, PortableStorageAccess.binding(player))
            .orElseThrow(() -> new IllegalStateException("native bag descriptor did not resolve"));
    }
    private static IItemHandler capability(ServerPlayer player, Direction facing) {
        return player.getCapability(ForgeCapabilities.ITEM_HANDLER, facing).orElseThrow(
            () -> new IllegalStateException("missing Forge ITEM_HANDLER facing=" + facing));
    }
    private record Snapshot(CompoundTag item, CompoundTag inventory, CompoundTag upgrades, CompoundTag settings,
                            java.util.UUID id, ListTag physical, int inventoryChanges, Map<String, Long> ledger) {}
    private static Snapshot snapshot(ServerPlayer player) {
        var bag = nativeBag(player);
        return new Snapshot(bag.stack().save(new CompoundTag()).copy(), bag.slots().serializeNBT().copy(),
            bag.wrapper().getUpgradeHandler().serializeNBT().copy(), bag.wrapper().getSettingsHandler().getNbt().copy(),
            bag.id(), player.getInventory().save(new ListTag()).copy(), player.getInventory().getTimesChanged(), ledger(player));
    }
    private static void unchanged(ServerPlayer player, Snapshot before, String detail) {
        require(before.equals(snapshot(player)), detail + " changed native item/inventory/upgrades/settings/UUID/ownership NBT");
    }
    private static void add(Map<String, Long> totals, ItemStack stack) {
        if (!stack.isEmpty()) totals.merge(JournalContract.key(stack), (long)stack.getCount(), Math::addExact);
    }
    private static Map<String, Long> ledger(ServerPlayer player, ItemStack... external) {
        return ledger(player, null, external);
    }
    /** Detached native storage is counted once while its bag is not equipped, for stale-wrapper tests. */
    private static Map<String, Long> ledger(ServerPlayer player, FixtureBackpack.Access detached, ItemStack... external) {
        var totals = new TreeMap<String, Long>();
        for (ItemStack stack : player.getInventory().items) add(totals, stack);
        for (ItemStack stack : player.getInventory().armor) add(totals, stack);
        for (ItemStack stack : player.getInventory().offhand) add(totals, stack);
        FixtureBackpack.equipped(player).ifPresent(b -> addNativeContents(totals, b));
        if (detached != null) addNativeContents(totals, detached);
        CuriosApi.getCuriosInventory(player).resolve().orElseThrow().getCurios().forEach((name, h) -> {
            for (int i = 0; i < h.getStacks().getSlots(); i++) add(totals, h.getStacks().getStackInSlot(i));
            for (int i = 0; i < h.getCosmeticStacks().getSlots(); i++) add(totals, h.getCosmeticStacks().getStackInSlot(i));
        });
        var seen = new IdentityHashMap<Container, Set<Integer>>();
        for (Slot slot : player.containerMenu.slots) {
            if (slot.container == player.getInventory() || slot.container instanceof JournalBagContainer || slot instanceof ResultSlot
                || slot instanceof top.theillusivec4.curios.common.inventory.CurioSlot) continue;
            if (seen.computeIfAbsent(slot.container, c -> new HashSet<>()).add(slot.getSlotIndex())) add(totals, slot.getItem());
        }
        add(totals, player.containerMenu.getCarried()); for (ItemStack stack : external) add(totals, stack); return totals;
    }
    private static void addNativeContents(Map<String, Long> totals, FixtureBackpack.Access bag) {
        for (int i = 0; i < bag.slots().getSlots(); i++) add(totals, bag.slots().getStackInSlot(i));
        var upgrades = bag.wrapper().getUpgradeHandler();
        for (int i = 0; i < upgrades.getSlots(); i++) add(totals, upgrades.getStackInSlot(i));
    }
    private static void conserved(Map<String, Long> expected, Map<String, Long> actual, String detail) {
        require(expected.equals(actual), detail + " full-count/NBT ledger expected=" + expected + " actual=" + actual);
    }
    private static void capacity(ServerPlayer player, String tier, String id) {
        ItemStack bagStack = equip(player, tier, true); StorageBinding binding = PortableStorageAccess.binding(player);
        if (tier.equals("none")) {
            require(binding.capacity() == 0 && binding.bagId() == null && PortableStorageAccess.resolve(player, binding).isEmpty(), "NoBag binding not empty");
            var container = new JournalBagContainer(player, binding);
            require(container.getContainerSize() == 0 && container.getItem(0).isEmpty() && container.slotLimit(0) == 0, "NoBag container exposed storage");
            require(capability(player, Direction.UP).getSlots() == 9 && capability(player, null).getSlots() == 14, "NoBag Forge shape incorrect");
            return;
        }
        var nativeBag = nativeBag(player); var facade = access(player); int nativeSlots = ((BackpackItem)bagStack.getItem()).getNumberOfSlots();
        require(nativeSlots > 0 && nativeBag.slots().getSlots() == nativeSlots, "native tier supplier/handler capacity differs for " + tier);
        require(binding.capacity() == nativeSlots && facade.capacity() == nativeSlots, "journal/native full capacity differs for " + tier);
        require(new JournalBagContainer(player, binding).getContainerSize() == nativeSlots, "container clipped native tier " + tier);
        ItemStack input = marked(id, 7); var expected = ledger(player, input);
        ItemStack remainder = facade.insert(nativeSlots - 1, input, false); same(ItemStack.EMPTY, remainder, "last native cell insert remainder");
        same(input, nativeBag.slots().getStackInSlot(nativeSlots - 1), "last native cell contents");
        require(player.getInventory().contains(input), "Inventory.contains missed last native cell " + (nativeSlots - 1));
        require(player.getInventory().hasAnyMatching(s -> !s.isEmpty() && JournalContract.key(s).equals(JournalContract.key(input))),
            "Container.hasAnyMatching default dispatch missed last native cell " + (nativeSlots - 1));
        int ordinary = player.getInventory().findSlotMatchingItem(input);
        require(ordinary == (nativeSlots <= 27 ? 9 + nativeSlots - 1 : -1), "general item lookup published virtual/unowned index " + ordinary);
        int recipeIndex = player.getInventory().findSlotMatchingUnusedItem(input);
        require(recipeIndex == (nativeSlots <= 27 ? 9 + nativeSlots - 1 : 1000 + nativeSlots - 1), "recipe lookup did not use validated full-capacity codec");
        same(input, player.getInventory().getItem(recipeIndex), "recipe-only indexed read did not reach last native cell");
        var gathered = new net.minecraft.world.entity.player.StackedContents(); player.getInventory().fillStackedContents(gathered);
        require(gathered.contents.get(net.minecraft.world.entity.player.StackedContents.getStackingIndex(input)) == 7, "recipe gather missed last native tier cell");
        conserved(expected, ledger(player, remainder), "last native tier insertion");
        Snapshot before = snapshot(player);
        for (int invalid : new int[]{-1, nativeSlots, Integer.MAX_VALUE}) {
            require(facade.item(invalid).isEmpty() && facade.limit(invalid, input) == 0 && !facade.mayPlace(invalid, input), "invalid native cell readable/valid " + invalid);
            same(input, facade.insert(invalid, input, false), "invalid native cell must preserve entire remainder");
            require(facade.extract(invalid, 7, false).isEmpty() && !facade.replace(invalid, input), "invalid native cell mutated"); facade.markChanged(invalid);
        }
        unchanged(player, before, "invalid slot operations");
        ItemStack extracted = facade.extract(nativeSlots - 1, input.getCount(), false); same(input, extracted, "last native cell extraction");
        require(nativeBag.slots().getStackInSlot(nativeSlots - 1).isEmpty(), "last native cell not emptied");
        conserved(expected, ledger(player, extracted), "last native tier extraction");
    }
    private static void noBagSimulation(ServerPlayer player, String id) {
        equip(player, "none", true); ItemStack input = marked(id, 7), original = input.copy(); var before = ledger(player);
        ListTag physical = player.getInventory().save(new ListTag()).copy(); int changes = player.getInventory().getTimesChanged();
        StorageBinding binding = PortableStorageAccess.binding(player); IItemHandler main = capability(player, Direction.UP);
        same(ItemStack.EMPTY, main.insertItem(0, input, true), "NoBag simulated hotbar insertion");
        same(input, main.insertItem(9, input, true), "NoBag simulated invalid bag insertion");
        require(main.extractItem(0, 7, true).isEmpty(), "NoBag simulated extraction invented contents");
        require(binding.equals(PortableStorageAccess.binding(player)), "NoBag simulation changed descriptor");
        require(physical.equals(player.getInventory().save(new ListTag())) && changes == player.getInventory().getTimesChanged(), "NoBag simulation mutated physical slots/dirty state");
        conserved(before, ledger(player), "NoBag read/simulation"); same(original, input, "NoBag simulation changed input count/NBT");
    }
    private static void virginSimulation(ServerPlayer player, String id) {
        ItemStack virgin = equip(player, "netherite_backpack", false);
        IBackpackWrapper wrapper = virgin.getCapability(CapabilityBackpackWrapper.getCapabilityInstance())
            .orElseThrow(() -> new IllegalStateException("virgin bag wrapper capability missing"));
        require(wrapper.getContentsUuid().isEmpty(), "virgin fixture already initialized before read-only check");
        CompoundTag before = virgin.save(new CompoundTag()).copy(); var ownership = ledger(player); ItemStack input = marked(id, 7), originalInput = input.copy();
        ListTag physical = player.getInventory().save(new ListTag()).copy(); int changes = player.getInventory().getTimesChanged();
        StorageBinding binding = PortableStorageAccess.binding(player);
        require(binding.bagId() == null && binding.capacity() == 0 && PortableStorageAccess.resolve(player, binding).isEmpty(), "uninitialized bag was exposed");
        var container = new JournalBagContainer(player, binding);
        require(container.getItem(0).isEmpty() && container.slotLimit(0, input) == 0, "virgin bag slot exposed");
        IItemHandler main = capability(player, Direction.UP); require(main.getSlots() == 9, "virgin bag capability exposed native storage");
        main.insertItem(0, input, true); main.extractItem(0, 7, true); same(input, main.insertItem(9, input, true), "virgin invalid insertion remainder");
        require(wrapper.getContentsUuid().isEmpty() && before.equals(virgin.save(new CompoundTag())), "read/simulation mutated virgin UUID or item NBT");
        require(physical.equals(player.getInventory().save(new ListTag())) && changes == player.getInventory().getTimesChanged(), "virgin simulation mutated physical slots/dirty state");
        require(binding.equals(PortableStorageAccess.binding(player)), "virgin simulation changed descriptor revision");
        same(originalInput, input, "virgin simulation changed input count/NBT");
        conserved(ownership, ledger(player), "virgin read/simulation");
        PortableStorageAccess.ensureInitialized(player); require(wrapper.getContentsUuid().isPresent(), "explicit ready lifecycle did not initialize UUID");
    }
    private static void equippedSimulation(ServerPlayer player, String id) {
        equip(player, "netherite_backpack", true); var facade = access(player); int last = facade.capacity() - 1;
        ItemStack seed = marked(id, 23); same(ItemStack.EMPTY, facade.insert(last, seed, false), "simulation seed rejected");
        IItemHandler main = capability(player, Direction.UP); Snapshot before = snapshot(player);
        StorageBinding originalBinding = PortableStorageAccess.binding(player); ItemStack input = marked(id, 11), original = input.copy();
        same(ItemStack.EMPTY, facade.insert(last, input, true), "facade simulated merge remainder");
        same(input, facade.extract(last, 11, true), "facade simulated extraction tags/count");
        same(ItemStack.EMPTY, main.insertItem(9 + last, input, true), "Forge simulated merge remainder");
        same(input, main.extractItem(9 + last, 11, true), "Forge simulated extraction tags/count");
        facade.item(last); facade.limit(last, input); facade.mayPlace(last, input);
        same(original, input, "simulated operation changed caller input"); unchanged(player, before, "equipped read/simulation");
        require(originalBinding.equals(PortableStorageAccess.binding(player)), "equipped simulation changed descriptor revision");
    }
    private static void mainView(ServerPlayer player, String id) {
        equip(player, "netherite_backpack", true); int count = nativeBag(player).slots().getSlots();
        require(count > 72, "pinned netherite capacity no longer covers the former 72-slot regression");
        IItemHandler main = capability(player, Direction.UP); require(main.getSlots() == 9 + count, "Forge main view clipped or duplicated native bag");
        for (int slot = 0; slot < count; slot++) {
            ItemStack input = marked(id + ":" + slot, 1); var expected = ledger(player, input);
            same(ItemStack.EMPTY, main.insertItem(9 + slot, input, false), "Forge main slot insertion " + slot);
            same(input, nativeBag(player).slots().getStackInSlot(slot), "Forge main native slot mapping " + slot);
            conserved(expected, ledger(player), "Forge main mapping " + slot);
        }
        ItemStack last = nativeBag(player).slots().getStackInSlot(count - 1).copy(); var expected = ledger(player);
        ItemStack extracted = main.extractItem(9 + count - 1, 1, false); same(last, extracted, "Forge main last cell extraction");
        conserved(expected, ledger(player, extracted), "Forge main last extraction");
        ItemStack invalid = marked(id + ":invalid", 3); Snapshot before = snapshot(player);
        same(invalid, main.insertItem(9 + count, invalid, false), "Forge main invalid cell remainder");
        require(main.extractItem(9 + count, 3, false).isEmpty() && main.getSlotLimit(9 + count) == 0, "Forge main invalid cell accessible");
        unchanged(player, before, "Forge main invalid cell");
    }
    private static void gearViews(ServerPlayer player, String id, boolean allDirections) {
        equip(player, "netherite_backpack", true); var facade = access(player); int last = facade.capacity() - 1;
        ItemStack seed = marked(id, 5); same(ItemStack.EMPTY, facade.insert(last, seed, false), "gear view seed rejected");
        ItemStack boots = new ItemStack(Items.IRON_BOOTS); boots.getOrCreateTag().putString("native_contract", id);
        player.getInventory().armor.set(0, boots); player.getInventory().offhand.set(0, new ItemStack(Items.TORCH, 3));
        IItemHandler joined = capability(player, null); int gearStart = 9 + facade.capacity();
        require(joined.getSlots() == gearStart + 5, "joined Forge view is not main + exactly five native gear cells");
        same(seed, joined.getStackInSlot(9 + last), "joined last bag cell");
        for (int i = 0; i < 4; i++) same(player.getInventory().armor.get(i), joined.getStackInSlot(gearStart + i), "joined native armor mapping");
        same(player.getInventory().offhand.get(0), joined.getStackInSlot(gearStart + 4), "joined native offhand mapping");
        if (allDirections) for (Direction facing : Direction.values()) {
            IItemHandler view = capability(player, facing);
            // Pinned native Player.getCapability: horizontal equipment(armor4+offhand1), vertical main.
            if (facing.getAxis().isHorizontal()) {
                require(view.getSlots() == 5, "native horizontal gear shape differs facing=" + facing + " slots=" + view.getSlots());
                for (int i = 0; i < 4; i++) same(player.getInventory().armor.get(i), view.getStackInSlot(i), "horizontal native armor mapping");
                same(player.getInventory().offhand.get(0), view.getStackInSlot(4), "horizontal native offhand mapping");
            } else {
                require(view.getSlots() == 9 + facade.capacity(), "vertical full-main Forge shape wrong for " + facing + " slots=" + view.getSlots());
                same(seed, view.getStackInSlot(9 + last), "vertical last cell for " + facing);
            }
        }
        ItemStack incoming = new ItemStack(Items.TORCH, 2); var expected = ledger(player, incoming);
        ItemStack remainder = joined.insertItem(gearStart + 4, incoming, false);
        same(ItemStack.EMPTY, remainder, "joined native offhand insertion remainder");
        require(player.getInventory().offhand.get(0).getCount() == 5, "joined native offhand write did not reach player");
        conserved(expected, ledger(player, remainder), "joined gear insertion");
    }
    private static void stale(ServerPlayer player, String id, boolean returnSameBag) {
        ItemStack original = equip(player, "netherite_backpack", true); var first = nativeBag(player);
        StorageBinding originalBinding = PortableStorageAccess.binding(player); var oldFacade = access(player);
        var oldContainer = new JournalBagContainer(player, originalBinding); int last = 0;
        // A common, valid cell and identical NBT in both bags: rejection must be generation-based,
        // not an accidental out-of-range index, incompatible item, or full destination.
        ItemStack seed = marked(id + ":seed", 5); same(ItemStack.EMPTY, oldFacade.insert(last, seed, false), "stale seed rejected");
        LazyOptional<IItemHandler> optional = player.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP);
        IItemHandler retained = optional.orElseThrow(() -> new IllegalStateException("retained Forge capability missing")); CompoundTag oldStorage = first.slots().serializeNBT().copy();
        equip(player, "diamond_backpack", true); var replacement = nativeBag(player); capability(player, Direction.UP);
        same(ItemStack.EMPTY, access(player).insert(last, marked(id + ":seed", 4), false), "replacement seed rejected");
        require(!optional.isPresent(), "replacement did not invalidate old Forge LazyOptional");
        require(!oldContainer.stillValid(player) && oldFacade.capacity() == 0 && retained.getSlots() == 0, "stale generation remained accessible");
        ItemStack input = marked(id + ":seed", 7); var expected = ledger(player, first, original, input);
        Snapshot newStorage = snapshot(player);
        require(!retained.isItemValid(9 + last, input) && retained.getSlotLimit(9 + last) == 0, "stale Forge placement remained valid");
        same(input, retained.insertItem(9 + last, input, true), "retained old Forge simulated remainder");
        same(input, retained.insertItem(9 + last, input, false), "retained old Forge insertion remainder");
        same(input, oldFacade.insert(last, input, false), "old facade insertion remainder");
        require(retained.extractItem(9 + last, 5, false).isEmpty() && oldFacade.extract(last, 5, false).isEmpty(), "stale extraction succeeded");
        oldContainer.setItem(last, input); oldContainer.markChanged(last);
        require(oldContainer.getItem(last).isEmpty() && retained.getStackInSlot(9 + last).isEmpty(), "stale generation read replacement contents");
        require(oldStorage.equals(first.slots().serializeNBT()), "stale mutations changed the detached old bag");
        unchanged(player, newStorage, "stale mutation of replacement bag");
        conserved(expected, ledger(player, first, original, input), "stale wrapper rejection");
        if (returnSameBag) {
            IItemHandler discardedReplacement = capability(player, Direction.UP);
            CuriosApi.getCuriosInventory(player).resolve().orElseThrow().getStacksHandler("better_backpack").orElseThrow().getStacks().setStackInSlot(0, original);
            PortableStorageAccess.ensureInitialized(player); IItemHandler fresh = capability(player, Direction.UP);
            StorageBinding returned = PortableStorageAccess.binding(player);
            require(returned.bagId().equals(originalBinding.bagId()) && returned.revision() > originalBinding.revision(), "same bag return reused stale generation");
            require(retained.getSlots() == 0 && discardedReplacement.getSlots() == 0 && oldFacade.capacity() == 0, "same UUID revived retained wrappers");
            same(seed, fresh.getStackInSlot(9 + last), "same bag return lost original native contents");
            Snapshot returnedSnapshot = snapshot(player); CompoundTag detachedReplacement = replacement.slots().serializeNBT().copy();
            var returnedLedger = ledger(player, replacement, replacement.stack(), input);
            same(input, retained.insertItem(9 + last, input, false), "same bag return revived old Forge insertion");
            same(input, oldFacade.insert(last, input, false), "same bag return revived old facade insertion");
            require(retained.extractItem(9 + last, 5, false).isEmpty() && oldFacade.extract(last, 5, false).isEmpty(), "same bag return revived old extraction");
            oldContainer.setItem(last, input); oldContainer.markChanged(last);
            unchanged(player, returnedSnapshot, "retained generation after same bag return");
            require(detachedReplacement.equals(replacement.slots().serializeNBT()), "same bag return mutated detached replacement");
            conserved(returnedLedger, ledger(player, replacement, replacement.stack(), input), "same bag return stale rejections");
            ItemStack add = marked(id + ":seed", 3); var before = ledger(player, replacement, replacement.stack(), input, add);
            same(ItemStack.EMPTY, fresh.insertItem(9 + last, add, false), "new generation could not mutate returned bag");
            require(nativeBag(player).slots().getStackInSlot(last).getCount() == 8, "fresh generation mutation failed");
            conserved(before, ledger(player, replacement, replacement.stack(), input), "same bag return fresh insertion");
        }
    }
    private static void distinctNbt(ServerPlayer player, String id) {
        equip(player, "netherite_backpack", true); var facade = access(player);
        ItemStack first = marked(id + ":A", 20), second = marked(id + ":B", 17); var expected = ledger(player, first, second);
        same(ItemStack.EMPTY, facade.insert(0, first, false), "NBT seed insertion"); Snapshot before = snapshot(player);
        ItemStack rejected = facade.insert(0, second, false); same(second, rejected, "distinct NBT must not merge into available native space");
        unchanged(player, before, "distinct NBT rejected merge");
        same(ItemStack.EMPTY, facade.insert(1, rejected, false), "distinct NBT empty-cell insertion");
        same(first, nativeBag(player).slots().getStackInSlot(0), "first full NBT preserved");
        same(second, nativeBag(player).slots().getStackInSlot(1), "second full NBT preserved");
        conserved(expected, ledger(player), "NBT-distinct insertion");
        ItemStack outA = facade.extract(0, 20, false), outB = facade.extract(1, 17, false);
        same(first, outA, "first extracted NBT"); same(second, outB, "second extracted NBT");
        conserved(expected, ledger(player, outA, outB), "NBT-distinct extraction");
    }
    private static void memoryFilter(ServerPlayer player, String id) {
        equip(player, "netherite_backpack", true); var bag = nativeBag(player); var facade = access(player); int last = facade.capacity() - 1;
        MemorySettingsCategory memory = bag.wrapper().getSettingsHandler().getTypeCategory(MemorySettingsCategory.class);
        require(memory != null, "pinned native MemorySettingsCategory absent");
        ItemStack accepted = marked(id + ":A", 9), rejected = marked(id + ":B", 7);
        memory.setIgnoreNbt(false); memory.setFilter(last, accepted);
        require(memory.isSlotSelected(last) && memory.matchesFilter(last, accepted) && !memory.matchesFilter(last, rejected), "native NBT memory filter did not configure");
        require(bag.slots().isItemValid(last, accepted, player) && !bag.slots().isItemValid(last, rejected, player), "native player-aware filter oracle failed");
        require(facade.mayPlace(last, accepted) && !facade.mayPlace(last, rejected), "facade bypassed native memory filter");
        Snapshot before = snapshot(player); same(rejected, facade.insert(last, rejected, true), "simulated filtered remainder");
        same(rejected, facade.insert(last, rejected, false), "real filtered remainder");
        same(rejected, capability(player, Direction.UP).insertItem(9 + last, rejected, false), "Forge filtered remainder");
        unchanged(player, before, "filtered rejection"); var expected = ledger(player, accepted, rejected);
        ItemStack remainder = facade.insert(last, accepted, false); same(ItemStack.EMPTY, remainder, "accepted native memory filter insertion");
        same(accepted, bag.slots().getStackInSlot(last), "memory filter full NBT contents");
        conserved(expected, ledger(player, rejected, remainder), "native memory-filter acceptance/rejection");
    }
    /** Pinned UpgradeHandler.setRenderUpgradeItems copies each upgrade stack with count=1. */
    private static ItemStack expectedUpgradeEnvelope(ItemStack before, int target, ItemStack upgrade, int slots) {
        require(before.hasTag() && before.getTag().contains("renderInfo", Tag.TAG_COMPOUND), "native bag render envelope absent");
        CompoundTag render = before.getTag().getCompound("renderInfo");
        require(render.contains("upgradeItems", Tag.TAG_LIST), "native upgrade icon list absent");
        ListTag icons = render.getList("upgradeItems", Tag.TAG_COMPOUND);
        require(icons.size() == slots && target >= 0 && target < slots, "native render/upgrade slot cardinality differs");
        for (int slot = 0; slot < slots; slot++) require(icons.getCompound(slot).getString("id").equals("minecraft:air"),
            "fresh fixture already has a rendered native upgrade at " + slot);
        ListTag predictedIcons = icons.copy();
        predictedIcons.set(target, ItemHandlerHelper.copyStackWithSize(upgrade, 1).save(new CompoundTag()));
        ItemStack predictedEnvelope = before.copy();
        // The ONLY permitted NBT transformation. All sibling renderInfo and bag-envelope keys remain exact.
        predictedEnvelope.getTag().getCompound("renderInfo").put("upgradeItems", predictedIcons);
        return predictedEnvelope;
    }
    private static void replaceExpectedEnvelope(Map<String, Long> expected, ItemStack before, ItemStack predicted) {
        String oldKey = JournalContract.key(before); long remaining = expected.getOrDefault(oldKey, 0L) - before.getCount();
        require(remaining >= 0, "expected ownership ledger lacks the original bag envelope");
        if (remaining == 0) expected.remove(oldKey); else expected.put(oldKey, remaining);
        add(expected, predicted);
    }
    private static void validateUpgradeRecord(CompoundTag serialized, int target, ItemStack expected, int slots) {
        require(serialized.getInt("Size") == slots, "serialized native upgrade slot count changed");
        ListTag items = serialized.getList("Items", Tag.TAG_COMPOUND);
        require(items.size() == 1, "fresh fixture did not serialize exactly one installed upgrade");
        CompoundTag expectedRecord = expected.save(new CompoundTag()); expectedRecord.putInt("Slot", target);
        require(items.getCompound(0).equals(expectedRecord), "installed native upgrade record count/item/slot/NBT differs expected="
            + expectedRecord + " actual=" + items.getCompound(0));
    }
    private static void stackLimit(ServerPlayer player, String id, String upgradeId, int expectedLimit) {
        equip(player, "netherite_backpack", true); var bag = nativeBag(player);
        if (upgradeId != null) {
            ItemStack upgrade = new ItemStack(JournalContract.item("sophisticatedbackpacks:" + upgradeId));
            require(upgrade.getItem() instanceof StackUpgradeItem, "pinned stack upgrade item missing/wrong type: " + upgradeId);
            StackUpgradeItem item = (StackUpgradeItem)upgrade.getItem();
            var allowed = item.canAddUpgradeTo(bag.wrapper(), upgrade, false, false);
            require(allowed.isSuccessful(), "native stack upgrade unavailable/illegal: " + upgradeId + " reason=" + allowed.getErrorMessage());
            var upgrades = bag.wrapper().getUpgradeHandler(); int target = -1;
            for (int slot = 0; slot < upgrades.getSlots(); slot++) if (upgrades.getStackInSlot(slot).isEmpty() && upgrades.isItemValid(slot, upgrade)) { target = slot; break; }
            require(target >= 0, "no legal native upgrade slot for " + upgradeId);
            StorageBinding beforeBinding = PortableStorageAccess.binding(player);
            int beforeUpgradeSlots = upgrades.getSlots(); ItemStack envelopeBefore = bag.stack().copy(), upgradeBefore = upgrade.copy();
            var expectedUpgrade = ledger(player, upgrade);
            ItemStack envelopeExpected = expectedUpgradeEnvelope(envelopeBefore, target, upgradeBefore, beforeUpgradeSlots);
            ItemStack upgradeRemainder = upgrades.insertItem(target, upgrade, false);
            same(ItemStack.EMPTY, upgradeRemainder, "native upgrade insertion remainder " + upgradeId);
            same(upgradeBefore, upgrades.getStackInSlot(target), "installed native upgrade count/item/full NBT");
            validateUpgradeRecord(upgrades.serializeNBT(), target, upgradeBefore, beforeUpgradeSlots);
            require(beforeBinding.equals(PortableStorageAccess.binding(player)) && upgrades.getSlots() == beforeUpgradeSlots,
                "native upgrade insertion changed bag UUID/capacity/revision/upgrade-slot count");
            same(envelopeExpected, bag.stack(), "native upgrade envelope delta must be ONLY renderInfo.upgradeItems[target]");
            // Apply the one predicted native metadata delta to expected ownership, never strip NBT globally.
            replaceExpectedEnvelope(expectedUpgrade, envelopeBefore, envelopeExpected);
            conserved(expectedUpgrade, ledger(player, upgradeRemainder), "legal native upgrade insertion " + upgradeId);
            require(bag.wrapper().getUpgradeHandler().getTypeWrappers(StackUpgradeItem.TYPE).size() == 1, "native stack upgrade wrapper not active");
        }
        var facade = access(player); int last = facade.capacity() - 1; ItemStack template = marked(id, 1);
        int limit = bag.wrapper().getInventoryHandler().getStackLimit(last, template);
        require(limit == expectedLimit && StackUpgradeItem.getInventorySlotLimit(bag.wrapper()) == expectedLimit,
            "pinned native stack limit mismatch " + upgradeId + " expected=" + expectedLimit + " actual=" + limit);
        require(facade.limit(last, template) == limit, "facade clamped upgraded native limit");
        var slot = new JournalBagSlot(new JournalBagContainer(player, PortableStorageAccess.binding(player)), player, last, 0, 0);
        require(slot.getMaxStackSize(template) == limit && slot.getMaxStackSize() == limit, "native journal slot clamped upgraded limit");
        ItemStack initial = marked(id, limit - 1), add = marked(id, 3); var expected = ledger(player, initial, add);
        same(ItemStack.EMPTY, facade.insert(last, initial, false), "native large-stack initial insertion");
        Snapshot before = snapshot(player); ItemStack two = marked(id, 2);
        same(two, facade.insert(last, add, true), "simulated native-limit remainder"); unchanged(player, before, "native limit simulation");
        ItemStack remainder = capability(player, Direction.UP).insertItem(9 + last, add, false);
        same(two, remainder, "native-limit exact real remainder");
        same(marked(id, limit), bag.wrapper().getInventoryHandler().getStackInSlot(last), "native-limit full count and NBT");
        var gathered = new net.minecraft.world.entity.player.StackedContents(); player.getInventory().fillStackedContents(gathered);
        require(gathered.contents.get(net.minecraft.world.entity.player.StackedContents.getStackingIndex(template)) == limit,
            "recipe gather clamped upgraded full native count");
        conserved(expected, ledger(player, remainder), "upgraded native insertion including remainder");
        ItemStack cursor = slot.remove(Integer.MAX_VALUE); same(marked(id, 64), cursor, "ordinary cursor extraction must remain item-max bounded");
        ItemStack rest = facade.extract(last, Integer.MAX_VALUE, false);
        same(marked(id, limit - 64), rest, "full native facade extraction remaining count/NBT");
        require(bag.wrapper().getInventoryHandler().getStackInSlot(last).isEmpty(), "upgraded native cell not emptied");
        conserved(expected, ledger(player, remainder, cursor, rest), "native upgraded extraction + bounded cursor + remainder");
    }
}
