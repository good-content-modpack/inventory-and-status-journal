package com.bettercontent.journaltestsupport;

import com.bettercontent.betterjournalinventory.JournalMenu;
import com.bettercontent.betterjournalinventory.JournalBagContainer;

import com.google.gson.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.CuriosApi;
import org.slf4j.LoggerFactory;
import java.nio.file.*;
import java.util.*;

/** Fixture-only destructive tests. Never loaded by a distributable journal JAR. */
@Mod("better_journal_test_support")
@Mod.EventBusSubscriber(modid = "better_journal_test_support")
public final class JournalContract {
    private static final Gson GSON = new Gson();
    private static final Set<String> USED = new HashSet<>();
    private static Session session;
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("journalcontract").requires(s -> s.hasPermission(4))
            .then(Commands.argument("player", EntityArgument.player())
            .then(Commands.argument("run", StringArgumentType.word())
            .then(Commands.argument("mode", StringArgumentType.word()).executes(c -> {
                var player = EntityArgument.getPlayer(c, "player");
                String run = StringArgumentType.getString(c, "run"), mode = StringArgumentType.getString(c, "mode");
                if (!player.getGameProfile().getName().equals(System.getProperty("bc.journal.contract.player"))
                    || !run.equals(System.getProperty("bc.journal.contract.run_id"))
                    || !Set.of("sentinel", "full").contains(mode) || session != null || !USED.add(run))
                    throw new IllegalStateException("fixture identity, mode, duplicate run or concurrent scenario rejected");
                try { session = new Session(player, run, mode); }
                catch (Exception ex) { throw new IllegalStateException("fixture initialization failed", ex); }
                return 1;
            })))));
        // A later packet on the SAME connection provides a real post-action barrier.
        // No forced full-state resend is allowed: it would repair the bug being tested.
        e.getDispatcher().register(Commands.literal("journalbarrier")
            .then(Commands.argument("run",StringArgumentType.word())
            .then(Commands.argument("request",StringArgumentType.word()).executes(c->{
                if(session==null||c.getSource().getPlayerOrException()!=session.p)throw new IllegalStateException("barrier player mismatch");
                try {session.barrier(StringArgumentType.getString(c,"run"),StringArgumentType.getString(c,"request"));}
                catch(Exception ex){throw new IllegalStateException("barrier failed",ex);}return 1;
            }))));
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || session == null) return;
        session.tick();
        if (session.finished) session = null;
    }
    @SubscribeEvent public static void tossed(net.minecraftforge.event.entity.item.ItemTossEvent event) {
        if(session!=null&&event.getPlayer()==session.p&&!event.isCanceled())session.createdEntities.add(event.getEntity().getUUID());
    }
    static String key(ItemStack stack) {
        CompoundTag tag = stack.save(new CompoundTag()); tag.remove("Count");
        return canonical(tag);
    }
    static String canonical(Tag tag) {
        if (tag instanceof CompoundTag c) {
            var parts = new ArrayList<String>();
            for (String name : new TreeSet<>(c.getAllKeys())) parts.add(GSON.toJson(name) + ":" + canonical(c.get(name)));
            return "{" + String.join(",", parts) + "}";
        }
        if (tag instanceof ListTag l) { var parts = new ArrayList<String>(); for (Tag t : l) parts.add(canonical(t)); return "[" + String.join(",", parts) + "]"; }
        return tag.toString();
    }
    static Item item(String id) {
        var key = new ResourceLocation(id);
        if (!BuiltInRegistries.ITEM.containsKey(key)) throw new IllegalStateException("missing loaded item " + id);
        return BuiltInRegistries.ITEM.get(key);
    }
    static JsonObject stack(ItemStack s) {
        var o = new JsonObject(); o.addProperty("item", BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        o.addProperty("count", s.isEmpty()?0:s.getCount()); o.addProperty("nbt", s.isEmpty()||s.getTag() == null ? "" : s.getTag().toString()); return o;
    }
    static void atomic(Path p, JsonObject o) throws Exception {
        Files.createDirectories(p.getParent()); Path temp = p.resolveSibling(p.getFileName() + ".new");
        Files.writeString(temp, GSON.toJson(o)); Files.move(temp, p, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
    static final class Session {
        final ServerPlayer p; final String run, mode; final Path dir; final JsonArray expected, rows = new JsonArray();
        final net.minecraft.world.level.GameType initialMode; final boolean initialNoGravity, initialInvulnerable;
        final List<ItemStack> physical = new ArrayList<>(); final Map<String,List<ItemStack>> curios = new TreeMap<>();
        final Map<String,List<ItemStack>> cosmetics = new TreeMap<>();
        final Map<Integer, ItemStack> initialBag = new TreeMap<>(); final Set<UUID> initialEntities = new HashSet<>();
        final Set<UUID> createdEntities = new HashSet<>(); final Set<String> acknowledged = new HashSet<>();
        final Set<String> preparedClients = new HashSet<>();
        int next, ticks, dispatchedAt = -1; boolean finished, cleanupPassed; JsonObject request;
        Map<String, Long> beforeClient; CraftingRecipe clientRecipe; Map<String, Long> reopenLedger;
        ItemStack oldBag; String oldBagKey; UUID oldBagId; Map<Integer, ItemStack> oldBagContents;
        UUID sameNativeId; final Map<Integer, ItemStack> sameNativeBaseline = new TreeMap<>();
        ItemStack foreignEmiReturned; int foreignEmiSource, foreignEmiDestination;
        boolean foreignEmiBackgroundInserted;
        net.minecraft.core.BlockPos foreignCraftingPos;
        net.minecraft.world.level.block.state.BlockState foreignCraftingOriginal;
        Session(ServerPlayer p, String run, String mode) throws Exception {
            this.p = p; this.run = run; this.mode = mode;
            initialMode=p.gameMode.getGameModeForPlayer();initialNoGravity=p.isNoGravity();initialInvulnerable=p.isInvulnerable();
            dir = Path.of(System.getProperty("bc.journal.contract.dir", ""));
            if (!dir.isAbsolute()) throw new IllegalStateException("fixture dir must be absolute");
            try (var stream = JournalContract.class.getResourceAsStream("/journal-contract-manifest.json")) {
                expected = JsonParser.parseString(new String(Objects.requireNonNull(stream).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray(mode);
            }
            p.closeContainer();
            for (ItemStack s : p.getInventory().items) physical.add(s.copy());
            for (ItemStack s : p.getInventory().armor) physical.add(s.copy());
            for (ItemStack s : p.getInventory().offhand) physical.add(s.copy());
            CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getCurios().forEach((name,h)-> {
                var worn=new ArrayList<ItemStack>();var cosmetic=new ArrayList<ItemStack>();
                for(int i=0;i<h.getStacks().getSlots();i++)worn.add(h.getStacks().getStackInSlot(i).copy());
                for(int i=0;i<h.getCosmeticStacks().getSlots();i++)cosmetic.add(h.getCosmeticStacks().getStackInSlot(i).copy());
                curios.put(name,worn);cosmetics.put(name,cosmetic);
            });
            FixtureBackpack.equipped(p).map(FixtureBackpack.Access::slots).ifPresent(h -> { for (int i = 0; i < h.getSlots(); i++) initialBag.put(i, h.getStackInSlot(i).copy()); });
            for (ItemEntity entity : p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(16))) initialEntities.add(entity.getUUID());
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.setNoGravity(true);p.setInvulnerable(true);p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.fallDistance=0;
        }
        void tick() {
            ticks++;
            try {
                if (p.isRemoved() || ticks > 12000) throw new IllegalStateException("fixture player disconnected or suite timed out");
                if (next == expected.size()) { finish(); return; }
                var spec = expected.get(next).getAsJsonObject(); String id = spec.get("id").getAsString();
                if (spec.get("layer").getAsString().equals("server")) {
                    try { if (id.startsWith("native.")) NativeStorageContract.run(p,id); else if (id.startsWith("craft.")) craft(id); else transfer(id); row(id, "server", true, "asserted accounting, destination and lifecycle"); }
                    catch (Throwable ex) { row(id, "server", false, ex.toString()); }
                    finally { p.closeContainer(); cleanEntities(); }
                    next++;
                } else client(id);
            } catch (Throwable ex) {
                while (next < expected.size()) { var spec = expected.get(next++).getAsJsonObject(); row(spec.get("id").getAsString(), spec.get("layer").getAsString(), false, ex.toString()); }
                finish();
            }
        }
        void require(boolean b, String detail) { if (!b) throw new IllegalStateException(detail); }
        void row(String id, String layer, boolean passed, String detail) {
            var row = new JsonObject(); row.addProperty("id", id); row.addProperty("layer", layer);
            row.addProperty("status", passed ? "passed" : "failed"); row.addProperty("detail", detail); rows.add(row);
        }
        void equip(String tier) {
            p.closeContainer();
            var slot = CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getStacksHandler("better_backpack").orElseThrow();
            slot.getStacks().setStackInSlot(0, tier.equals("none") ? ItemStack.EMPTY : new ItemStack(item("sophisticatedbackpacks:" + tier)));
            com.bettercontent.betterjournalinventory.PortableStorageAccess.ensureInitialized(p);
            JournalBagContainer.handler(p).ifPresent(h -> { for (int i = 0; i < h.getSlots(); i++) h.setStackInSlot(i, ItemStack.EMPTY); });
            for (int i = 0; i < 9; i++) p.getInventory().setItem(i, ItemStack.EMPTY);
        }
        JournalMenu open() {
            var binding=com.bettercontent.betterjournalinventory.PortableStorageAccess.binding(p);
            net.minecraftforge.network.NetworkHooks.openScreen(p,new SimpleMenuProvider((id, inv, owner) -> new JournalMenu(id, inv,binding), Component.literal("Journal contract fixture")),binding::write);
            require(p.containerMenu instanceof JournalMenu, "journal menu not opened");
            return (JournalMenu)p.containerMenu;
        }
        List<ItemStack> storage() {
            var out = new ArrayList<ItemStack>();
            JournalBagContainer.handler(p).ifPresent(h -> { for (int i = 0; i < h.getSlots(); i++) out.add(h.getStackInSlot(i)); });
            for (int i = 0; i < 9; i++) out.add(p.getInventory().getItem(i));
            return out;
        }
        Map<String, Long> ledger() {
            ContractLedger l = new ContractLedger();
            for (int i = 0; i < 9; i++) l.add("hotbar:" + i, key(p.getInventory().getItem(i)), p.getInventory().getItem(i).getCount());
            // Raw main-list cells are NOT bag aliases. Include any stranded physical stacks
            // so an accidental write into an invisible vanilla list cannot disappear from the oracle.
            for(int i=9;i<36;i++)l.add("stranded_main:"+i,key(p.getInventory().items.get(i)),p.getInventory().items.get(i).getCount());
            JournalBagContainer.handler(p).ifPresent(h -> { for (int i = 0; i < h.getSlots(); i++) l.add("bag:" + i, key(h.getStackInSlot(i)), h.getStackInSlot(i).getCount()); });
            var menu = p.containerMenu;
            for (int i = 0; i < p.getInventory().armor.size(); i++) l.add("armor:" + i, key(p.getInventory().armor.get(i)), p.getInventory().armor.get(i).getCount());
            for (int i = 0; i < p.getInventory().offhand.size(); i++) l.add("offhand:" + i, key(p.getInventory().offhand.get(i)), p.getInventory().offhand.get(i).getCount());
            // Curios items are separate physical equipment. Backpack contents live in the handler,
            // not as owned item stacks recursively counted from the backpack's serialized tag.
            CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getCurios().forEach((name, handler) -> {
                for (int i = 0; i < handler.getStacks().getSlots(); i++) {
                    ItemStack s = handler.getStacks().getStackInSlot(i); l.add("curio:" + name + ":" + i, key(s), s.getCount());
                }
            });
            var seen = new IdentityHashMap<Container, Set<Integer>>();
            for (Slot slot : menu.slots) {
                if (com.bettercontent.betterjournalinventory.StorageTransfers.bagIndex(menu,p,slot.index)>=0
                    || slot.container == p.getInventory() || slot.container instanceof JournalBagContainer || slot instanceof ResultSlot
                    || slot instanceof top.theillusivec4.curios.common.inventory.CurioSlot) continue;
                if (!seen.computeIfAbsent(slot.container, c -> new HashSet<>()).add(slot.getSlotIndex())) continue;
                l.add("menu:" + slot.index, key(slot.getItem()), slot.getItem().getCount());
            }
            l.add("cursor", key(menu.getCarried()), menu.getCarried().getCount());
            for (UUID id : createdEntities) {
                if(p.serverLevel().getEntity(id) instanceof ItemEntity entity) l.add("entity:" + id, key(entity.getItem()), entity.getItem().getCount());
            }
            return l.totals();
        }
        CraftingRecipe recipe(String name) {
            String output = switch(name) { case "planks" -> "minecraft:oak_planks"; case "canvas" -> "farmersdelight:canvas"; case "honey" -> "minecraft:honey_block"; default -> throw new IllegalArgumentException(name); };
            var registry = p.level().registryAccess();
            return p.level().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(r -> r.canCraftInDimensions(2,2) && r.getResultItem(registry).is(item(output)))
                .sorted(Comparator.comparing(r -> r.getId().toString())).findFirst().orElseThrow(() -> new IllegalStateException("missing loaded 2x2 recipe for " + output));
        }
        void seed(JournalMenu menu, CraftingRecipe recipe, int quantity) {
            for (int i = 0; i < 4; i++) menu.getSlot(JournalMenu.CRAFT_START + i).set(ItemStack.EMPTY);
            int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 2;
            for (int i = 0; i < recipe.getIngredients().size(); i++) {
                Ingredient ingredient = recipe.getIngredients().get(i);
                if (ingredient.isEmpty()) continue;
                var choices = ingredient.getItems(); require(choices.length > 0, "empty recipe ingredient " + recipe.getId());
                ItemStack stack = choices[0].copy(); stack.setCount(quantity);
                int cell = recipe instanceof ShapedRecipe ? (i / width) * 2 + i % width : i;
                menu.getSlot(JournalMenu.CRAFT_START + cell).set(stack);
            }
            menu.slotsChanged(menu.getSlot(JournalMenu.CRAFT_START).container);
            require(recipe.matches((CraftingContainer)menu.getSlot(JournalMenu.CRAFT_START).container, p.level()), "seed does not match " + recipe.getId());
        }
        CraftingExpectation.Stack model(ItemStack stack) {
            return new CraftingExpectation.Stack(key(stack), stack.getCount(), stack.getMaxStackSize());
        }
        int expectedCrafts(List<ItemStack> inputs, List<ItemStack> remainders, ItemStack output, int attempts) {
            var bag = new ArrayList<CraftingExpectation.Stack>();
            JournalBagContainer.handler(p).ifPresent(h -> {
                for (int i=0;i<h.getSlots();i++) bag.add(model(h.getStackInSlot(i)));
            });
            var hotbar = new ArrayList<CraftingExpectation.Stack>();
            for (int i=0;i<9;i++) hotbar.add(model(p.getInventory().getItem(i)));
            return CraftingExpectation.crafts(bag, hotbar, inputs.stream().map(this::model).toList(),
                remainders.stream().map(this::model).toList(), model(output), attempts);
        }
        void fill(String state, ItemStack output) {
            boolean bagFull = Set.of("bag_full", "full", "boundary", "capacity_one").contains(state);
            boolean hotbarFull = Set.of("hotbar_full", "full", "boundary", "capacity_one").contains(state);
            if (bagFull) JournalBagContainer.handler(p).ifPresent(h -> { for (int i = 0; i < h.getSlots(); i++) h.setStackInSlot(i, new ItemStack(Items.STONE,h.getStackLimit(i,new ItemStack(Items.STONE)))); });
            if (hotbarFull) for (int i = 0; i < 9; i++) p.getInventory().setItem(i, new ItemStack(Items.STONE,64));
            if (Set.of("matching", "boundary", "capacity_one").contains(state)) {
                ItemStack partial = output.copy(); partial.setCount(output.getMaxStackSize()-1);
                var h = JournalBagContainer.handler(p);
                if (h.isPresent()) h.get().setStackInSlot(0, partial); else p.getInventory().setItem(0, partial);
                if (state.equals("boundary") && h.isPresent()) p.getInventory().setItem(0, ItemStack.EMPTY);
                else if (state.equals("boundary")) p.getInventory().setItem(1, ItemStack.EMPTY);
            }
        }
        void craft(String id) throws Exception {
            String[] a = id.split("\\."); equip(a[1]); JournalMenu menu = open(); CraftingRecipe recipe = recipe(a[3]);
            int quantity = 3; seed(menu, recipe, quantity);
            ItemStack output = menu.getSlot(JournalMenu.RESULT).getItem().copy(); require(!output.isEmpty(), "blank result " + recipe.getId());
            fill(a[2], output);
            var grid = (CraftingContainer)menu.getSlot(JournalMenu.CRAFT_START).container;
            var inputs = new ArrayList<ItemStack>(); for (int i = 0; i < 4; i++) inputs.add(grid.getItem(i).copy());
            var remainders = recipe.getRemainingItems(grid);
            int expectedCrafts = expectedCrafts(inputs, remainders, output, quantity);
            // Vanilla may return container remainders to grid/storage or drop them;
            // the oracle counts those entities, but the crafted output itself must fit storage.
            long storedBefore = storage().stream().filter(s -> ItemStack.isSameItemSameTags(s, output)).mapToLong(ItemStack::getCount).sum();
            Map<String, Long> before = ledger(); var delta = new TreeMap<String, Long>();
            for (int i = 0; i < 4; i++) {
                if (!inputs.get(i).isEmpty()) delta.merge(key(inputs.get(i)), -(long)expectedCrafts, Long::sum);
                if (!remainders.get(i).isEmpty()) delta.merge(key(remainders.get(i)), (long)expectedCrafts * remainders.get(i).getCount(), Long::sum);
            }
            delta.merge(key(output), (long)expectedCrafts * output.getCount(), Long::sum);
            menu.clicked(JournalMenu.RESULT, 0, ClickType.QUICK_MOVE, p);
            var after = ledger();
            var evidence = new JsonObject(); evidence.addProperty("id", id); evidence.addProperty("recipe", recipe.getId().toString());
            evidence.addProperty("expected_crafts", expectedCrafts); evidence.add("before", GSON.toJsonTree(before)); evidence.add("delta", GSON.toJsonTree(delta)); evidence.add("after", GSON.toJsonTree(after));
            atomic(dir.resolve(run + "-" + id + ".json"), evidence);
            require(ContractLedger.matches(before, after, delta), "recipe accounting mismatch " + evidence);
            long storedAfter = storage().stream().filter(s -> ItemStack.isSameItemSameTags(s, output)).mapToLong(ItemStack::getCount).sum();
            require(storedAfter - storedBefore == (long)expectedCrafts * output.getCount(), "output was dropped/hidden instead of delivered to storage: " + evidence);
            if (expectedCrafts > 0) {
                ItemStack first = storage().stream().filter(s -> ItemStack.isSameItemSameTags(s, output)).findFirst().orElse(ItemStack.EMPTY);
                require(!first.isEmpty(), "output not in reachable storage");
                if (a[2].equals("empty")) {
                    var h = JournalBagContainer.handler(p); ItemStack nearest = h.isPresent() ? h.get().getStackInSlot(0) : p.getInventory().getItem(0);
                    require(ItemStack.isSameItemSameTags(nearest, output), "not nearest reachable destination");
                }
            }
            p.closeContainer(); var closed = ledger(); open(); require(ledger().equals(closed), "reopen changes storage");
        }
        void addStackUpgrade(String name) {
            var bag=FixtureBackpack.equipped(p).orElseThrow();
            ItemStack stack=new ItemStack(item("sophisticatedbackpacks:"+name));
            var upgrade=(net.p3pp3rf1y.sophisticatedcore.upgrades.stack.StackUpgradeItem)stack.getItem();
            require(upgrade.canAddUpgradeTo(bag.wrapper(),stack,false,false).isSuccessful(),"native stack upgrade rejected fixture setup");
            var handler=bag.wrapper().getUpgradeHandler();
            for(int i=0;i<handler.getSlots();i++)if(handler.getStackInSlot(i).isEmpty()) {
                require(handler.insertItem(i,stack,false).isEmpty(),"native upgrade insertion rejected");return;
            }
            throw new IllegalStateException("native upgrade slot unavailable");
        }
        void transfer(String id) {
            equip("diamond_backpack"); var menu = open(); int b = JournalMenu.BAG_START; var bag = JournalBagContainer.handler(p).orElseThrow();
            switch(id.substring("transfer.".length())) {
                case "pickup_split_merge" -> {
                    menu.getSlot(b).set(new ItemStack(Items.TORCH,12)); var before = ledger();
                    menu.clicked(b,1,ClickType.PICKUP,p); require(menu.getCarried().getCount()==6,"split");
                    menu.clicked(b+2,0,ClickType.PICKUP,p); menu.clicked(b+2,0,ClickType.PICKUP,p); menu.clicked(b,0,ClickType.PICKUP,p);
                    require(menu.getSlot(b).getItem().getCount()==12 && before.equals(ledger()),"merge/place accounting");
                }
                case "nbt_distinct" -> {
                    ItemStack a = new ItemStack(Items.PAPER,3), c = new ItemStack(Items.PAPER,2);
                    a.getOrCreateTag().putString("contract","a"); c.getOrCreateTag().putString("contract","b");
                    menu.getSlot(b).set(a); menu.getSlot(b+1).set(c); var before=ledger();
                    menu.clicked(b,0,ClickType.QUICK_MOVE,p); menu.clicked(b+1,0,ClickType.QUICK_MOVE,p);
                    require(before.equals(ledger()) && !ItemStack.isSameItemSameTags(p.getInventory().getItem(0),p.getInventory().getItem(1)),"NBT merge corruption");
                }
                case "number_swap" -> {
                    menu.getSlot(b+3).set(new ItemStack(Items.TORCH,7)); p.getInventory().setItem(2,new ItemStack(Items.STONE,4)); var before=ledger();
                    menu.clicked(b+3,2,ClickType.SWAP,p); require(before.equals(ledger()) && p.getInventory().getItem(2).is(Items.TORCH) && bag.getStackInSlot(3).is(Items.STONE),"number swap");
                }
                case "throw" -> {
                    menu.getSlot(b).set(new ItemStack(Items.TORCH,7)); var before=ledger(); menu.clicked(b,0,ClickType.THROW,p);
                    require(menu.getSlot(b).getItem().getCount()==6 && before.equals(ledger()),"drop accounting including entity");
                }
                case "left_drag", "right_drag" -> {
                    boolean right=id.endsWith("right_drag"); menu.setCarried(new ItemStack(Items.TORCH,12)); var before=ledger(); int button=right?1:0;
                    menu.clicked(b,AbstractContainerMenu.getQuickcraftMask(0,button),ClickType.QUICK_CRAFT,p);
                    for(int i=0;i<3;i++) menu.clicked(b+i,AbstractContainerMenu.getQuickcraftMask(1,button),ClickType.QUICK_CRAFT,p);
                    menu.clicked(-999,AbstractContainerMenu.getQuickcraftMask(2,button),ClickType.QUICK_CRAFT,p);
                    for(int i=0;i<3;i++) require(menu.getSlot(b+i).getItem().getCount()==(right?1:4),"drag cell "+i);
                    require(before.equals(ledger()),"drag accounting");
                }
                case "collect" -> {
                    menu.getSlot(b+1).set(new ItemStack(Items.TORCH,8)); menu.setCarried(new ItemStack(Items.TORCH,4)); var before=ledger();
                    menu.clicked(b,0,ClickType.PICKUP_ALL,p); require(menu.getCarried().getCount()==12 && before.equals(ledger()),"collect");
                }
                case "pickup_overflow" -> {
                    fill("full",new ItemStack(Items.APPLE)); var before=ledger(); ItemStack incoming=new ItemStack(Items.APPLE,5);
                    p.getInventory().add(incoming); require(incoming.getCount()==5 && before.equals(ledger()),"overflow consumed item");
                }
                case "bag_replace" -> {
                    bag.setStackInSlot(0,new ItemStack(Items.TORCH,7)); ItemStack old=FixtureBackpack.equipped(p).orElseThrow().stack();
                    var curio=CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getStacksHandler("better_backpack").orElseThrow();
                    curio.getStacks().setStackInSlot(0,new ItemStack(item("sophisticatedbackpacks:backpack")));
                    com.bettercontent.betterjournalinventory.PortableStorageAccess.ensureInitialized(p);
                    menu.getSlot(b).set(new ItemStack(Items.STONE,3));
                    require(bag.getStackInSlot(0).is(Items.TORCH) && bag.getStackInSlot(0).getCount()==7 && menu.getSlot(b).getItem().isEmpty()
                        && JournalBagContainer.read(p,0).isEmpty(),"stale menu redirected a write into the replacement bag");
                }
                case "foreign_no_bag" -> {
                    equip("none");p.openMenu(new SimpleMenuProvider((n,inv,owner)->ChestMenu.threeRows(n,inv,new SimpleContainer(27)),Component.literal("No-bag host contract fixture")));
                    var host=p.containerMenu;for(int i=0;i<9;i++)p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
                    host.getSlot(0).set(new ItemStack(Items.TORCH,6));var before=ledger();
                    host.clicked(0,0,ClickType.QUICK_MOVE,p);
                    require(before.equals(ledger())&&host.getSlot(0).getItem().is(Items.TORCH)&&host.getSlot(0).getItem().getCount()==6,"native host transferred into absent bag instead of leaving source intact");
                }
                case "cap_limit" -> {
                    equip("netherite_backpack");menu=open();bag=JournalBagContainer.handler(p).orElseThrow();
                    require(bag.getSlots()>72,"largest loaded bag lacks full-capacity precondition");
                    int last=bag.getSlots()-1;
                    bag.setStackInSlot(last,new ItemStack(Items.TORCH,1));var before=ledger();
                    int found=p.getInventory().findSlotMatchingUnusedItem(new ItemStack(Items.TORCH));
                    require(found==1000+last&&before.equals(ledger()),"recipe gathering cannot see last native bag cell: "+found);
                    require(p.getInventory().getItem(1000+bag.getSlots()).isEmpty(),"first invalid native address is exposed");
                }
                case "foreign_surplus" -> {
                    p.closeContainer();p.openMenu(new SimpleMenuProvider((n,inv,owner)->ChestMenu.threeRows(n,inv,new SimpleContainer(27)),Component.literal("Surplus contract fixture")));
                    var host=p.containerMenu;JournalBagContainer.write(p,50,new ItemStack(Items.TORCH,6));var before=ledger();int source=-1;
                    for(Slot s:host.slots)if(s.container instanceof JournalBagContainer&&s.getSlotIndex()==50){source=s.index;break;}
                    require(source>=0,"foreign surplus slot50 missing");host.clicked(source,0,ClickType.QUICK_MOVE,p);
                    require(before.equals(ledger())&&p.getInventory().getItem(0).is(Items.TORCH)&&JournalBagContainer.read(p,50).isEmpty(),"surplus quick move destination/accounting");
                }
                case "foreign_sophisticated" -> {
                    p.closeContainer();p.getInventory().setItem(8,new ItemStack(item("sophisticatedbackpacks:backpack")));
                    var context=new net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext.Item("main",8);
                    var provider=new SimpleMenuProvider((n,inv,owner)->new net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer(n,owner,context),Component.literal("Native backpack contract fixture"));
                    net.minecraftforge.network.NetworkHooks.openScreen(p,provider,context::toBuffer);
                    var host=p.containerMenu;
                    var nativeMenu=(net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase<?>)host;
                    for(int u=0;u<nativeMenu.upgradeSlots.size();u++) {
                        Slot control=nativeMenu.upgradeSlots.get(u);
                        require(control.index==nativeMenu.getFirstUpgradeSlot()+u && host.getSlot(control.index)==control,
                            "native upgrade control identity overlaps appended storage");
                    }
                    p.getInventory().setItem(0,new ItemStack(Items.TORCH,6));var before=ledger();int source=-1;
                    for(Slot s:host.slots)if(s.container==p.getInventory()&&s.getSlotIndex()==0){source=s.index;break;}
                    require(source>=0,"native backpack hotbar missing");host.clicked(source,0,ClickType.QUICK_MOVE,p);
                    require(before.equals(ledger())&&p.getInventory().getItem(0).isEmpty(),"native backpack transfer destination/accounting");
                }
                case "foreign_chest", "foreign_crafting", "foreign_furnace" -> {
                    p.closeContainer(); String name=id.substring("transfer.foreign_".length());
                    p.openMenu(new SimpleMenuProvider((n,inv,owner) -> switch(name) {
                        case "chest" -> ChestMenu.threeRows(n, inv, new SimpleContainer(27));
                        case "crafting" -> new CraftingMenu(n, inv, ContainerLevelAccess.NULL);
                        default -> new FurnaceMenu(n, inv);
                    },Component.literal("Foreign contract fixture")));
                    var host=p.containerMenu; int source=-1;
                    for(Slot s:host.slots) if(s.container==p.getInventory() && s.getSlotIndex()==0) {source=s.index;break;}
                    require(source>=0,"foreign hotbar missing"); p.getInventory().setItem(0,new ItemStack(Items.COBBLESTONE,6)); var before=ledger();
                    host.clicked(source,0,ClickType.QUICK_MOVE,p); require(before.equals(ledger()),"foreign quick move accounting");
                    require(!p.getInventory().getItem(0).is(Items.COBBLESTONE),"foreign quick move inert");
                }
                default -> throw new IllegalArgumentException("unknown row "+id);
            }
        }
        JsonObject snapshot() {
            var s=new JsonObject(); var menu=p.containerMenu; s.addProperty("menu_id",menu.containerId);
            s.addProperty("menu_type",menu==p.inventoryMenu?"minecraft:inventory":String.valueOf(BuiltInRegistries.MENU.getKey(menu.getType())));
            s.addProperty("game_mode",p.gameMode.getGameModeForPlayer().getName());s.addProperty("creative",p.isCreative());s.addProperty("spectator",p.isSpectator());
            var slots=new JsonArray(); for(Slot slot:menu.slots) {var o=stack(slot.getItem());o.addProperty("index",slot.index);o.addProperty("container_index",slot.getSlotIndex());o.addProperty("container_class",slot.container.getClass().getName());slots.add(o);} s.add("slots",slots);s.add("cursor",stack(menu.getCarried()));
            var bag=new JsonObject();var access=FixtureBackpack.equipped(p);
            bag.addProperty("present",access.isPresent());bag.addProperty("id",access.map(v->v.id().toString()).orElse(""));bag.addProperty("capacity",access.map(v->v.slots().getSlots()).orElse(0));bag.add("stack",stack(access.map(FixtureBackpack.Access::stack).orElse(ItemStack.EMPTY)));s.add("bag",bag);return s;
        }
        void compare(JsonObject response) {
            require(response.get("status").getAsString().equals("passed"),"client driver failed "+response);
            JsonObject client=response.getAsJsonObject("snapshot"), server=snapshot();
            require(client.get("menu_id").equals(server.get("menu_id"))&&client.get("menu_type").equals(server.get("menu_type")),"menu identity mismatch");
            require(client.get("bag").equals(server.get("bag")),"bag identity/capacity/stack mismatch");
            var cs=client.getAsJsonArray("slots"); var ss=server.getAsJsonArray("slots"); require(cs.size()==ss.size(),"slot count mismatch");
            for(int i=0;i<ss.size();i++) {
                var a=cs.get(i).getAsJsonObject();var b=ss.get(i).getAsJsonObject();
                for(String field:List.of("item","count","nbt","index","container_index","container_class")) require(a.get(field).equals(b.get(field)),"slot "+i+" "+field+" mismatch client="+a+" server="+b);
            }
            require(client.get("cursor").equals(server.get("cursor")),"cursor mismatch");
        }
        net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer sameNativeMenu() {
            require(p.containerMenu instanceof net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer,"same-equipped native menu missing");
            var menu=(net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer)p.containerMenu;
            var bag=FixtureBackpack.equipped(p).orElseThrow();
            require(bag.id().equals(sameNativeId) && menu.getStorageWrapper()==bag.wrapper()
                && menu.getStorageWrapper().getContentsUuid().orElseThrow().equals(sameNativeId)
                && menu.getStorageWrapper().getInventoryHandler()==bag.slots(),"native menu does not own the SAME equipped wrapper/handler/UUID");
            var descriptor=com.bettercontent.betterjournalinventory.JournalMenus.surplus(menu);
            require(descriptor.betterjournalinventory$surplusCount()==0,"same native menu appended surplus cells");
            long physical=0, backed=0;
            for(Slot slot:menu.slots) {
                require(!(slot instanceof com.bettercontent.betterjournalinventory.JournalBagSlot),"native menu appended JournalBagSlot");
                if(slot instanceof net.p3pp3rf1y.sophisticatedcore.common.gui.StorageInventorySlot nativeSlot) {
                    require(menu.realInventorySlots.contains(slot) && nativeSlot.getItemHandler()==bag.slots(),"native physical slot ownership mismatch");physical++;
                }
                if(com.bettercontent.betterjournalinventory.StorageTransfers.bagIndex(menu,p,slot.index)>=0)backed++;
            }
            require(physical==bag.slots().getSlots() && backed==physical+27,"native N+27 full-count view metadata cardinality differs");
            require(menu.upgradeSlots.size()==bag.wrapper().getUpgradeHandler().getSlots() && !menu.upgradeSlots.isEmpty(),"native upgrade controls missing");
            return menu;
        }
        Slot sameNativePhysical(int index) {
            var menu=sameNativeMenu(); Slot selected=null;
            for(Slot slot:menu.realInventorySlots)if(slot instanceof net.p3pp3rf1y.sophisticatedcore.common.gui.StorageInventorySlot nativeSlot
                && slot.getSlotIndex()==index && nativeSlot.getItemHandler()==menu.getStorageWrapper().getInventoryHandler()) {
                require(selected==null,"duplicate native physical cell "+index);selected=slot;
            }
            require(selected!=null && selected.index>=0 && selected.index<menu.slots.size() && menu.slots.get(selected.index)==selected,"native physical cell is not a real menu member "+index);
            return selected;
        }
        void prepareSameNative() throws Exception {
            equip("netherite_backpack");addStackUpgrade("stack_upgrade_omega_tier");
            var bag=FixtureBackpack.equipped(p).orElseThrow();sameNativeId=bag.id();int n=bag.slots().getSlots();require(n>27,"native boundary fixture needs capacity beyond27");
            for(int index:new int[]{0,26,27,n-1}) {
                ItemStack value=new ItemStack(Items.TORCH,index==0?Integer.MAX_VALUE:index==26?256:index==27?257:300);
                value.getOrCreateTag().putString("same_native_cell",run+":"+index);
                require(bag.slots().getStackLimit(index,value)>=value.getCount(),"native Omega capacity illegal at "+index);
                require(bag.slots().insertItemOnlyToSlot(index,value.copy(),false).isEmpty(),"native boundary seed remainder");sameNativeBaseline.put(index,value.copy());
            }
            for(int i=0;i<9;i++)p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
            var context=new net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext.Item("curios","better_backpack",0);
            require(context.getBackpackWrapper(p)==bag.wrapper() && context.getBackpackWrapper(p).getContentsUuid().orElseThrow().equals(sameNativeId),"Curios context UUID differs BEFORE native open");
            net.minecraftforge.network.NetworkHooks.openScreen(p,new SimpleMenuProvider((id,inv,owner)->
                new net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer(id,owner,context),Component.literal("Same-equipped native backpack fixture")),context::toBuffer);
            sameNativeMenu();var evidence=snapshot();evidence.addProperty("bag_backed_metadata_count",n+27);evidence.addProperty("descriptor_surplus_count",0);
            evidence.addProperty("native_upgrade_controls",sameNativeMenu().upgradeSlots.size());atomic(dir.resolve(run+"-same-native-baseline.json"),evidence);
        }
        void assertSameNative(JsonObject client,String id) {
            sameNativeMenu();
            require(client.get("screen_class").getAsString().equals("net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen"),"real native BackpackScreen not preserved");
            boolean pickup=id.endsWith("pickup");
            for(var entry:sameNativeBaseline.entrySet()) {
                ItemStack expected=entry.getValue().copy();if(pickup && entry.getKey()==0)expected.shrink(64);
                require(ItemStack.matches(sameNativePhysical(entry.getKey()).getItem(),expected),"native boundary count/NBT differs at "+entry.getKey());
            }
            for(int i=0;i<27;i++)require(ItemStack.matches(p.getInventory().getItem(9+i),JournalBagContainer.read(p,i)),"native/player alias diverged at "+i);
            require(p.containerMenu.getCarried().getCount()==(pickup?64:0),"native cursor exceeds64 or return failed");
            if(pickup) {ItemStack cursor=sameNativeBaseline.get(0).copy();cursor.setCount(64);require(ItemStack.matches(cursor,p.containerMenu.getCarried()),"native pickup cursor NBT differs");}
            for(int i=0;i<9;i++)require(ItemStack.matches(p.getInventory().getItem(i),new ItemStack(Items.STONE,64)),"blocked native transfer changed full hotbar");
            require(beforeClient.equals(ledger()),"SAME native pickup/return/blocked quickmove changed full-count/NBT ownership");
        }
        void prepareForeignEmi(String id) {
            p.closeContainer();
            var bag=FixtureBackpack.equipped(p).orElseThrow().slots();
            require(bag.getSlots()>27,"foreign EMI needs full native capacity");
            if (foreignCraftingPos == null) {
                var world = p.serverLevel();
                double reach = p.getBlockReach();
                var candidates = new ArrayList<net.minecraft.core.BlockPos>();
                for (var candidate : net.minecraft.core.BlockPos.betweenClosed(p.blockPosition().offset(-4, -4, -4),
                        p.blockPosition().offset(4, 4, 4))) candidates.add(candidate.immutable());
                candidates.sort(java.util.Comparator.comparingDouble(c -> c.distToCenterSqr(p.position())));
                for (var candidate : candidates) {
                    if (!world.hasChunkAt(candidate) || !world.isInWorldBounds(candidate)
                            || !p.canReach(candidate, 0.0)
                            || candidate.distToCenterSqr(p.position()) > 64.0) continue;
                    var original = world.getBlockState(candidate);
                    if (!original.isAir() || !world.getFluidState(candidate).isEmpty()
                            || world.getBlockEntity(candidate) != null
                            || !world.getEntities((net.minecraft.world.entity.Entity) null,
                                new net.minecraft.world.phys.AABB(candidate), net.minecraft.world.entity.Entity::isAlive).isEmpty()) continue;
                    boolean supported = true;
                    for (int depth = 1; depth <= 4; depth++) {
                        var below = candidate.below(depth);
                        var support = world.getBlockState(below);
                        if (support.isAir() || !world.getFluidState(below).isEmpty() || world.getBlockEntity(below) != null
                                || support.is(net.minecraft.tags.BlockTags.LEAVES) || support.is(net.minecraft.tags.BlockTags.LOGS)
                                || !support.isFaceSturdy(world, below, net.minecraft.core.Direction.UP)) { supported = false; break; }
                    }
                    if (!supported) continue;
                    foreignCraftingPos = candidate;
                    foreignCraftingOriginal = original;
                    break;
                }
                require(foreignCraftingPos != null,
                    "native crafting fixture requires empty reachable space on existing solid ground; no artificial support or relocation");
                var placement = new JsonObject();
                placement.addProperty("schema", "bc.journal.native-crafting-fixture.v1");
                placement.addProperty("run_id", run);
                placement.addProperty("position", foreignCraftingPos.toShortString());
                placement.addProperty("original", foreignCraftingOriginal.toString());
                placement.addProperty("support", world.getBlockState(foreignCraftingPos.below()).toString());
                placement.addProperty("player_position", p.position().toString());
                placement.addProperty("native_block_reach", reach);
                try { atomic(dir.resolve("native-crafting-fixture-" + run + ".json"), placement); }
                catch (Exception ex) { throw new IllegalStateException("native crafting placement evidence could not be retained", ex); }
                require(p.serverLevel().setBlockAndUpdate(foreignCraftingPos,
                    net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState()), "fixture crafting table placement failed");
            }
            var table = p.serverLevel().getBlockState(foreignCraftingPos);
            require(table.is(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE), "fixture native crafting table missing");
            p.openMenu(Objects.requireNonNull(table.getMenuProvider(p.serverLevel(), foreignCraftingPos),
                "native crafting table provider absent"));
            require(p.containerMenu instanceof CraftingMenu && p.containerMenu.stillValid(p),
                "native crafting table did not open a valid crafting menu");
            foreignEmiSource=bag.getSlots()-2;foreignEmiDestination=bag.getSlots()-1;
            for(int i=0;i<bag.getSlots();i++) {
                ItemStack stone=new ItemStack(Items.STONE);
                stone.setCount(bag.getStackLimit(i,stone));bag.setStackInSlot(i,stone);
            }
            for(int i=0;i<9;i++)p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
            for(int i=1;i<=9;i++)p.containerMenu.getSlot(i).set(ItemStack.EMPTY);
            p.containerMenu.setCarried(ItemStack.EMPTY);
            bag.setStackInSlot(foreignEmiDestination,ItemStack.EMPTY);
            clientRecipe=recipe("planks");
            require(clientRecipe.getIngredients().stream().filter(v->!v.isEmpty()).count()==1
                && clientRecipe.getIngredients().stream().filter(v->!v.isEmpty()).findFirst().orElseThrow().test(new ItemStack(Items.OAK_LOG)),"foreign EMI recipe does not accept one oak log");
            foreignEmiReturned=ItemStack.EMPTY;foreignEmiBackgroundInserted=false;
            if(id.startsWith("client.foreign_grid_return")) {
                if(id.endsWith("blocked")) {
                    ItemStack stone = new ItemStack(Items.STONE);
                    stone.setCount(bag.getStackLimit(foreignEmiDestination, stone));
                    bag.setStackInSlot(foreignEmiDestination, stone);
                }
                foreignEmiReturned = new ItemStack(Items.TORCH, 7);
                foreignEmiReturned.getOrCreateTag().putString("native_grid_return", run + ":" + id);
                p.containerMenu.getSlot(1).set(foreignEmiReturned.copy());
            } else if(id.endsWith("fill") && !id.endsWith("failed_fill")) {
                bag.setStackInSlot(foreignEmiSource,new ItemStack(Items.OAK_LOG,2));
                foreignEmiReturned=new ItemStack(Items.TORCH,id.endsWith("refill")?11:7);
                foreignEmiReturned.getOrCreateTag().putString("foreign_emi_return",run+":"+id);
                p.containerMenu.getSlot(1).set(foreignEmiReturned.copy());
            }
        }
        int foreignEmiDestinationSlot() {
            for(Slot slot:p.containerMenu.slots)if(slot instanceof com.bettercontent.betterjournalinventory.JournalBagSlot
                && slot.getSlotIndex()==foreignEmiDestination)return slot.index;
            throw new IllegalStateException("foreign EMI destination has no actual typed slot");
        }
        void assertForeignEmi(JsonObject response,String id) {
            require(p.containerMenu instanceof CraftingMenu,"native crafting menu identity changed");
            var observed=response.getAsJsonObject("foreign_emi");
            require(observed!=null && !observed.get("pending_before").getAsBoolean()
                && !observed.get("pending_query").getAsBoolean() && !observed.get("pending_final").getAsBoolean(),"foreign EMI intent leaked across query or synchronization");
            require(observed.get("backing_identity").getAsBoolean() && observed.get("on_server").getAsBoolean(),"foreign EMI actual native overlay/server route not proven");
            var bag=FixtureBackpack.equipped(p).orElseThrow().slots();
            if(id.endsWith("failed_fill")) {
                require(!observed.get("fill_result").getAsBoolean() && !observed.get("pending_after").getAsBoolean(),"failed foreign EMI fill captured intent");
                require(beforeClient.equals(ledger()),"failed foreign EMI fill changed complete ownership");
            } else if(id.endsWith("background")) {
                require(foreignEmiBackgroundInserted && !observed.get("pending_after").getAsBoolean(),"background update fabricated player intent");
                var delta=new TreeMap<String,Long>();delta.put(key(foreignEmiReturned),(long)foreignEmiReturned.getCount());
                require(ContractLedger.matches(beforeClient,ledger(),delta),"background ordinary server insertion differs from declared delta");
                require(ItemStack.matches(bag.getStackInSlot(foreignEmiDestination),foreignEmiReturned),"background native destination count/NBT differs");
            } else {
                require(observed.get("fill_result").getAsBoolean() && observed.get("pending_after").getAsBoolean()
                    && observed.get("source_covered").getAsBoolean(),"foreign EMI did not fill from the real surplus source");
                require(beforeClient.equals(ledger()),"foreign EMI fill changed complete count/NBT ownership");
                require(ItemStack.matches(bag.getStackInSlot(foreignEmiDestination),foreignEmiReturned),"foreign EMI returned wrong count/NBT or destination");
                require(ItemStack.matches(bag.getStackInSlot(foreignEmiSource),new ItemStack(Items.OAK_LOG)),"foreign EMI source quantity differs");
                var grid=(CraftingContainer)p.containerMenu.getSlot(1).container;
                require(clientRecipe.matches(grid,p.level()),"foreign EMI native grid does not match recipe");
                require(ItemStack.matches(p.containerMenu.getSlot(0).getItem(),clientRecipe.assemble(grid,p.level().registryAccess())),"foreign EMI native result differs");
                require(observed.get("destination_presented").getAsBoolean()
                    && observed.get("initial_page").getAsInt()!=observed.get("final_page").getAsInt(),"foreign EMI returned hidden destination was not revealed");
            }
            if(id.endsWith("background") || id.endsWith("failed_fill"))require(observed.get("initial_page").equals(observed.get("final_page")),"background/failed fill moved storage page");
        }
        void client(String id) throws Exception {
            if(request==null) {
                var menu=p.containerMenu;
                request=new JsonObject();request.addProperty("run_id",run);request.addProperty("request_id",id);request.addProperty("player",p.getGameProfile().getName());
                String action;
                switch(id) {
                    case "client.open" -> {equip("diamond_backpack"); action="open";}
                    case "client.native_same_pickup", "client.native_same_return", "client.native_same_quick_move" -> {
                        if(id.endsWith("pickup") && preparedClients.add(id)) {prepareSameNative();request=null;return;}
                        var nativeMenu=sameNativeMenu();beforeClient=ledger();action="click";
                        int logical=id.endsWith("quick_move")?27:0;Slot physical=sameNativePhysical(logical);
                        request.addProperty("slot",physical.index);request.addProperty("button",0);
                        request.addProperty("click_type",id.endsWith("quick_move")?"QUICK_MOVE":"PICKUP");
                    }
                    case "client.foreign_grid_return", "client.foreign_grid_return_blocked" -> {
                        if (preparedClients.add(id)) { prepareForeignEmi(id); request = null; return; }
                        beforeClient = ledger(); action = "click";
                        request.addProperty("slot", 1); request.addProperty("button", 0);
                        request.addProperty("click_type", "QUICK_MOVE");
                    }
                    case "client.foreign_emi_fill", "client.foreign_emi_refill", "client.foreign_emi_background", "client.foreign_emi_failed_fill" -> {
                        if(preparedClients.add(id)) {prepareForeignEmi(id);request=null;return;}
                        beforeClient=ledger();action=id.substring("client.".length());
                        request.addProperty("recipe_id",clientRecipe.getId().toString());
                        if(!id.endsWith("failed_fill"))request.addProperty("destination_slot",foreignEmiDestinationSlot());
                        if(id.endsWith("fill") && !id.endsWith("failed_fill"))request.addProperty("ingredient_bag_index",foreignEmiSource);
                    }
                    case "client.shift_canvas" -> {
                        require(menu instanceof JournalMenu,"client open did not create JournalMenu");
                        clientRecipe=recipe("canvas"); seed((JournalMenu)menu,clientRecipe,1); beforeClient=ledger();
                        action="click";request.addProperty("slot",JournalMenu.RESULT);request.addProperty("button",0);request.addProperty("click_type","QUICK_MOVE");
                    }
                    case "client.reopen" -> {reopenLedger=ledger();action="reopen";}
                    case "client.number_swap" -> {
                        menu.getSlot(JournalMenu.BAG_START+2).set(new ItemStack(Items.TORCH,7));p.getInventory().setItem(3,new ItemStack(Items.STONE,4));beforeClient=ledger();
                        action="click";request.addProperty("slot",JournalMenu.BAG_START+2);request.addProperty("button",3);request.addProperty("click_type","SWAP");
                    }
                    case "client.emi_fill", "client.recipe_fill" -> {
                        clearCurrent();clientRecipe=recipe(id.endsWith("emi_fill")?"canvas":"planks");
                        int offset=40;
                        for(Ingredient ingredient:clientRecipe.getIngredients()) if(!ingredient.isEmpty()) JournalBagContainer.write(p,offset++,ingredient.getItems()[0].copy());
                        beforeClient=ledger();action=id.endsWith("emi_fill")?"emi_fill":"recipe_fill";request.addProperty("recipe_id",clientRecipe.getId().toString());
                    }
                    case "client.geometry_native", "client.geometry_rebind" -> {
                        if(id.endsWith("rebind") && preparedClients.add(id)) {
                            CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getStacksHandler("better_backpack").orElseThrow().getStacks().setStackInSlot(0,new ItemStack(item("sophisticatedbackpacks:netherite_backpack")));
                            com.bettercontent.betterjournalinventory.PortableStorageAccess.ensureInitialized(p);
                            request=null;return; // Allow the production stale-binding close/reopen lifecycle.
                        }
                        action="snapshot"; // Observe the unchanged native viewport; never resize the OS window.
                    }
                    case "client.oversized_snapshot" -> {
                        if(preparedClients.add(id)) {
                            equip("netherite_backpack");addStackUpgrade("stack_upgrade_omega_tier");
                            var access=com.bettercontent.betterjournalinventory.PortableStorageAccess.resolve(p,com.bettercontent.betterjournalinventory.PortableStorageAccess.binding(p)).orElseThrow();
                            require(access.insert(0,new ItemStack(Items.TORCH,Integer.MAX_VALUE),false).isEmpty(),"maximum-count fixture insertion failed");
                            require(access.insert(access.capacity()-1,new ItemStack(Items.TORCH,300),false).isEmpty(),"last-cell oversized insertion failed");
                            open();request=null;return;
                        }
                        action="snapshot";
                    }
                    case "client.destination_reveal" -> {
                        if(preparedClients.add(id)) {
                            clearCurrent();fill("full",new ItemStack(Items.OAK_PLANKS));
                            var bag=JournalBagContainer.handler(p).orElseThrow();bag.setStackInSlot(bag.getSlots()-1,ItemStack.EMPTY);
                            clientRecipe=recipe("planks");seed((JournalMenu)menu,clientRecipe,1);request=null;return;
                        }
                        beforeClient=ledger();action="click";request.addProperty("slot",JournalMenu.RESULT);
                        request.addProperty("button",0);request.addProperty("click_type","QUICK_MOVE");
                    }
                    case "client.oversized_pickup", "client.oversized_return" -> {
                        beforeClient=ledger();action="click";request.addProperty("slot",JournalMenu.BAG_START);
                        request.addProperty("button",0);request.addProperty("click_type","PICKUP");
                    }
                    case "client.pagination_compact", "client.pagination_chest" -> {
                        if(id.endsWith("chest") && preparedClients.add(id)) {
                            p.closeContainer();
                            p.openMenu(new SimpleMenuProvider((n,inv,owner)->ChestMenu.threeRows(n,inv,new SimpleContainer(27)),Component.literal("Paged native chest fixture")));
                            request=null;return;
                        }
                        beforeClient=ledger();action="pagination_all";
                    }
                    case "client.bag_replace" -> {
                        if(preparedClients.add(id)) {
                        var oldAccess=FixtureBackpack.equipped(p).orElseThrow();oldBag=oldAccess.stack();oldBagKey=key(oldBag);oldBagId=oldAccess.id();oldBagContents=new TreeMap<>();var h=JournalBagContainer.handler(p).orElseThrow();
                        for(int i=0;i<h.getSlots();i++) oldBagContents.put(i,h.getStackInSlot(i).copy());
                        // Replace live while menu remains open; this is fixture setup, not the interaction under test.
                        CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getStacksHandler("better_backpack").orElseThrow().getStacks().setStackInSlot(0,new ItemStack(item("sophisticatedbackpacks:backpack")));
                        com.bettercontent.betterjournalinventory.PortableStorageAccess.ensureInitialized(p);
                        request=null;return;
                        }
                        action="snapshot";
                    }
                    default -> throw new IllegalStateException("unimplemented client row "+id);
                }
                request.addProperty("action",action);p.containerMenu.broadcastChanges();
                if(!Set.of("open","close","reopen").contains(action)) {request.add("pre_snapshot",snapshot());request.addProperty("minimum_state_id",p.containerMenu.getStateId());}
                atomic(dir.resolve("request-"+p.getGameProfile().getName()+".json"),request);dispatchedAt=-1;return;
            }
            String player=p.getGameProfile().getName();Path dispatched=dir.resolve("dispatched-"+player+".json"),responsePath=dir.resolve("response-"+player+".json");
            if(Files.isRegularFile(dispatched)) {
                var d=JsonParser.parseString(Files.readString(dispatched)).getAsJsonObject();
                if(matches(d,id) && dispatchedAt<0) dispatchedAt=ticks;
            }
            if(Files.isRegularFile(responsePath)) {
                var response=JsonParser.parseString(Files.readString(responsePath)).getAsJsonObject();
                if(matches(response,id)) {
                    try {
                        compare(response);
                        switch(id) {
                            case "client.shift_canvas" -> {
                                ItemStack output=clientRecipe.getResultItem(p.level().registryAccess());
                                require(storage().stream().anyMatch(s->s.is(output.getItem())),"client shift output missing");
                                var delta=new TreeMap<String,Long>();
                                for(Ingredient ingredient:clientRecipe.getIngredients()) if(!ingredient.isEmpty()) delta.merge(key(ingredient.getItems()[0]),-1L,Long::sum);
                                delta.merge(key(output),(long)output.getCount(),Long::sum);
                                require(ContractLedger.matches(beforeClient,ledger(),delta),"client craft accounting");
                                var slot=response.getAsJsonObject("snapshot").getAsJsonArray("slots").get(JournalMenu.BAG_START).getAsJsonObject();
                                require(slot.get("reachable").getAsBoolean(),"crafted output destination not geometrically reachable");
                            }
                            case "client.native_same_pickup", "client.native_same_return", "client.native_same_quick_move" -> assertSameNative(response.getAsJsonObject("snapshot"),id);
                            case "client.foreign_grid_return", "client.foreign_grid_return_blocked" -> {
                                require(p.containerMenu instanceof CraftingMenu, "native grid return changed menu type");
                                require(beforeClient.equals(ledger()), "native grid return changed full count/NBT ownership");
                                var bag = FixtureBackpack.equipped(p).orElseThrow().slots();
                                var observed = response.getAsJsonObject("snapshot");
                                if (id.endsWith("blocked")) {
                                    require(ItemStack.matches(p.containerMenu.getSlot(1).getItem(), foreignEmiReturned), "blocked native return changed crafting input");
                                    require(bag.getStackInSlot(foreignEmiDestination).is(Items.STONE), "blocked native return displaced destination");
                                    require(observed.get("storage_page").getAsInt() == 0, "blocked native return moved page");
                                } else {
                                    require(p.containerMenu.getSlot(1).getItem().isEmpty(), "native grid input did not return");
                                    require(ItemStack.matches(bag.getStackInSlot(foreignEmiDestination), foreignEmiReturned), "native grid return missed hidden destination/count/NBT");
                                    require(observed.get("storage_page").getAsInt() > 0
                                        && observed.getAsJsonArray("storage_visible").asList().contains(new JsonPrimitive(foreignEmiDestinationSlot())), "native grid return did not reveal delivered destination");
                                }
                            }
                            case "client.foreign_emi_fill", "client.foreign_emi_refill", "client.foreign_emi_background", "client.foreign_emi_failed_fill" -> assertForeignEmi(response,id);
                            case "client.reopen" -> require(reopenLedger.equals(ledger()),"client close/reopen lost contents");
                            case "client.number_swap" -> require(beforeClient.equals(ledger())&&p.getInventory().getItem(3).is(Items.TORCH),"client swap accounting/outcome");
                            case "client.emi_fill", "client.recipe_fill" -> {
                                require(beforeClient.equals(ledger()),"recipe fill changed ownership totals");
                                var grid=(CraftingContainer)p.containerMenu.getSlot(JournalMenu.CRAFT_START).container;
                                require(clientRecipe.matches(grid,p.level()),"recipe fill produced wrong grid");
                                require(ItemStack.matches(p.containerMenu.getSlot(JournalMenu.RESULT).getItem(),clientRecipe.assemble(grid,p.level().registryAccess())),"recipe fill produced wrong result");
                            }
                            case "client.geometry_native", "client.geometry_rebind" -> {
                                var observed=response.getAsJsonObject("snapshot");
                                require(observed.get("viewport_width").getAsInt()>0 && observed.get("viewport_height").getAsInt()>0,"native viewport observation missing");
                                if(id.endsWith("rebind"))require(FixtureBackpack.equipped(p).orElseThrow().stack().is(item("sophisticatedbackpacks:netherite_backpack")),"native geometry tier replacement not observed");
                                for(int i=0;i<JournalMenu.BAG_START;i++)require(observed.getAsJsonArray("slots").get(i).getAsJsonObject().get("reachable").getAsBoolean(),"fixed inventory slot not reachable at acceptance resolution: "+i);
                                require(observed.get("storage_pages").getAsInt()>0,"full storage has no accessible pages");
                            }
                            case "client.destination_reveal" -> {
                                ItemStack output=clientRecipe.getResultItem(p.level().registryAccess());
                                var delta=new TreeMap<String,Long>();
                                for(Ingredient ingredient:clientRecipe.getIngredients())if(!ingredient.isEmpty())delta.merge(key(ingredient.getItems()[0]),-1L,Long::sum);
                                delta.merge(key(output),(long)output.getCount(),Long::sum);
                                require(ContractLedger.matches(beforeClient,ledger(),delta),"offpage craft output/remainder accounting");
                                var journal=(JournalMenu)p.containerMenu;int target=journal.bagStart()+journal.bagCount()-1;
                                require(p.containerMenu.getSlot(target).getItem().is(output.getItem()),"deterministic offpage destination missing");
                                var observed=response.getAsJsonObject("snapshot");
                                require(observed.get("storage_page").getAsInt()>0 && observed.getAsJsonArray("storage_visible").asList().contains(new JsonPrimitive(target)),"explicit delivered destination was not revealed");
                            }
                            case "client.oversized_snapshot", "client.oversized_pickup", "client.oversized_return" -> {
                                int expected=id.endsWith("pickup") ? Integer.MAX_VALUE-64 : Integer.MAX_VALUE;
                                require(JournalBagContainer.read(p,0).getCount()==expected,"maximum native count corrupted");
                                int last=FixtureBackpack.equipped(p).orElseThrow().slots().getSlots()-1;
                                require(JournalBagContainer.read(p,last).getCount()==300,"offpage count above255 corrupted");
                                require(p.containerMenu.getCarried().getCount()==(id.endsWith("pickup")?64:0),"oversized cursor or return loss");
                                if(!id.endsWith("snapshot"))require(beforeClient.equals(ledger()),"oversized client pickup/return changed full-NBT ownership");
                            }
                            case "client.pagination_compact", "client.pagination_chest" -> {
                                var observed=response.getAsJsonObject("snapshot");
                                require(beforeClient.equals(ledger()),"page traversal mutated contents/cursor ownership");
                                require(observed.get("pagination_all_passed").getAsBoolean(),"not every native cell/page is reachable");
                                require(observed.get("pagination_all_cellcount").getAsInt()==FixtureBackpack.equipped(p).orElseThrow().slots().getSlots(),"page coverage capacity differs");
                                require(observed.get("pagination_all_pagecount").getAsInt()>1,"compact pagination precondition absent");
                            }
                            case "client.bag_replace" -> {
                                var current=FixtureBackpack.equipped(p).orElseThrow();
                                require(current.slots().getSlots()==((net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem)current.stack().getItem()).getNumberOfSlots()&&!current.id().equals(oldBagId),"bag did not rebind distinct identity/tier");
                                var oldWrapper=oldBag.getCapability(net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper.getCapabilityInstance()).orElseThrow(()->new IllegalStateException("old bag capability missing"));
                                require(oldWrapper.getContentsUuid().orElseThrow().equals(oldBagId)&&key(oldBag).equals(oldBagKey),"old bag identity/NBT changed");
                                for(var entry:oldBagContents.entrySet())require(ItemStack.matches(oldWrapper.getInventoryHandler().getStackInSlot(entry.getKey()),entry.getValue()),"old bag contents mutated at "+entry.getKey());
                            }
                        }
                        row(id,"client",true,"normal client dispatch, authoritative snapshot and stable synchronization asserted");
                    } catch(Throwable ex) {row(id,"client",false,ex.toString());}
                    atomic(dir.resolve(run+"-"+id+"-client.json"),response);
                    next++;request=null;return;
                }
            }
            if(dispatchedAt>=0 && ticks>dispatchedAt+240) throw new IllegalStateException("client acknowledgment timeout "+id);
            // Each request also has a server-side dispatch timeout.
            if(dispatchedAt<0 && request.has("sent_tick") && ticks-request.get("sent_tick").getAsInt()>240) throw new IllegalStateException("client dispatch timeout "+id);
            if(!request.has("sent_tick")) request.addProperty("sent_tick",ticks);
        }
        void barrier(String incomingRun,String id) throws Exception {
            require(run.equals(incomingRun)&&request!=null&&request.get("request_id").getAsString().equals(id)&&acknowledged.add(id),"stale/duplicate barrier rejected");
            if(id.equals("client.foreign_emi_background")) {
                require(!foreignEmiBackgroundInserted,"duplicate background insertion");
                foreignEmiReturned=new ItemStack(Items.TORCH,5);
                foreignEmiReturned.getOrCreateTag().putString("foreign_emi_background",run);
                var bag=FixtureBackpack.equipped(p).orElseThrow().slots();
                require(bag.insertItemOnlyToSlot(foreignEmiDestination,foreignEmiReturned.copy(),false).isEmpty(),"background native insertion rejected");
                foreignEmiBackgroundInserted=true;p.containerMenu.broadcastChanges();
            }
            var ack=new JsonObject();ack.addProperty("run_id",run);ack.addProperty("request_id",id);ack.addProperty("minimum_state_id",p.containerMenu.getStateId());ack.add("snapshot",snapshot());
            atomic(dir.resolve("sync-"+p.getGameProfile().getName()+".json"),ack);
        }
        boolean matches(JsonObject o,String id) {return o.has("run_id")&&o.has("request_id")&&o.get("run_id").getAsString().equals(run)&&o.get("request_id").getAsString().equals(id);}
        void clearCurrent() {
            for(int i=0;i<9;i++)p.getInventory().setItem(i,ItemStack.EMPTY);
            JournalBagContainer.handler(p).ifPresent(h->{for(int i=0;i<h.getSlots();i++)h.setStackInSlot(i,ItemStack.EMPTY);});
            for(int i=1;i<5;i++)p.containerMenu.getSlot(i).set(ItemStack.EMPTY);
            p.containerMenu.setCarried(ItemStack.EMPTY);
        }
        void cleanEntities() {
            // IDs are captured causally from this fixture player's ItemTossEvent, including close-return.
            // Never delete unrelated nearby/ambient items merely because they appeared after setup.
            for(UUID id:createdEntities) if(p.serverLevel().getEntity(id) instanceof ItemEntity entity)entity.discard();
        }
        void finish() {
            try {
                p.closeContainer();cleanEntities();
                var inv=p.getInventory();int n=0;
                for(int i=0;i<inv.items.size();i++)inv.items.set(i,physical.get(n++).copy());
                for(int i=0;i<inv.armor.size();i++)inv.armor.set(i,physical.get(n++).copy());
                for(int i=0;i<inv.offhand.size();i++)inv.offhand.set(i,physical.get(n++).copy());
                CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getCurios().forEach((name,h)-> {
                    var worn=curios.get(name);var cosmetic=cosmetics.get(name);
                    if(worn==null||cosmetic==null||worn.size()!=h.getStacks().getSlots()||cosmetic.size()!=h.getCosmeticStacks().getSlots())throw new IllegalStateException("Curios layout changed during fixture");
                    for(int i=0;i<worn.size();i++)h.getStacks().setStackInSlot(i,worn.get(i).copy());
                    for(int i=0;i<cosmetic.size();i++)h.getCosmeticStacks().setStackInSlot(i,cosmetic.get(i).copy());
                    for(int i=0;i<worn.size();i++)require(ItemStack.matches(h.getStacks().getStackInSlot(i),worn.get(i)),"worn Curios restoration mismatch "+name+":"+i);
                    for(int i=0;i<cosmetic.size();i++)require(ItemStack.matches(h.getCosmeticStacks().getStackInSlot(i),cosmetic.get(i)),"cosmetic Curios restoration mismatch "+name+":"+i);
                });
                FixtureBackpack.equipped(p).map(FixtureBackpack.Access::slots).ifPresent(h->{initialBag.forEach(h::setStackInSlot);});
                int restored=0;
                for(ItemStack s:inv.items) require(ItemStack.matches(s,physical.get(restored++)),"physical inventory restore mismatch");
                for(ItemStack s:inv.armor) require(ItemStack.matches(s,physical.get(restored++)),"armor restore mismatch");
                for(ItemStack s:inv.offhand) require(ItemStack.matches(s,physical.get(restored++)),"offhand restore mismatch");
                var restoredBag=FixtureBackpack.equipped(p).map(FixtureBackpack.Access::slots);
                if(!initialBag.isEmpty()) {require(restoredBag.isPresent(),"original bag missing after restoration");for(var entry:initialBag.entrySet())require(ItemStack.matches(restoredBag.get().getStackInSlot(entry.getKey()),entry.getValue()),"original bag contents mismatch");}
                p.setGameMode(initialMode);p.setNoGravity(initialNoGravity);p.setInvulnerable(initialInvulnerable);
                require(p.gameMode.getGameModeForPlayer()==initialMode,"game mode restoration mismatch");
                // Restore the player first even if a later fixture-world invariant fails. A missing
                // table still fails cleanup; never waive that mismatch or overwrite an unexpected block.
                if (foreignCraftingPos != null && foreignCraftingOriginal != null) {
                    require(p.serverLevel().getBlockState(foreignCraftingPos).is(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE),
                        "fixture crafting table changed before cleanup");
                    p.serverLevel().setBlockAndUpdate(foreignCraftingPos, foreignCraftingOriginal);
                    require(p.serverLevel().getBlockState(foreignCraftingPos).equals(foreignCraftingOriginal),
                        "fixture crafting block restoration mismatch");
                }
                cleanupPassed=true;
            } catch(Throwable ex) {LoggerFactory.getLogger("journal-contract").error("fixture cleanup failed",ex);cleanupPassed=false;}
            var report=new JsonObject();report.addProperty("schema","bc.journal.contract.v1");report.addProperty("run_id",run);report.addProperty("player",p.getGameProfile().getName());report.addProperty("mode",mode);
            for(String field:List.of("client_sha256","server_sha256","journal_sha256","support_sha256"))report.addProperty(field.startsWith("client")||field.startsWith("server")?"candidate_"+field:field,System.getProperty("bc.journal.contract."+field,"missing"));
            int passed=0;for(var r:rows)if(r.getAsJsonObject().get("status").getAsString().equals("passed"))passed++;
            report.add("rows",rows);report.addProperty("expected_total",expected.size());report.addProperty("total",rows.size());report.addProperty("passed",passed);
            report.addProperty("cleanup",cleanupPassed?"passed":"failed");report.addProperty("status",cleanupPassed&&passed==expected.size()&&rows.size()==expected.size()?"passed":"failed");
            report.addProperty("visual_acceptance","pending");
            try {atomic(dir.resolve("report-"+run+".json"),report);} catch(Exception ex){report.addProperty("status","failed");report.addProperty("report_write_error",ex.toString());}
            LoggerFactory.getLogger("journal-contract").info("journal-contract-report {}",GSON.toJson(report));finished=true;
        }
    }
}
