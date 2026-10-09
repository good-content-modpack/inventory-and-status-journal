package com.bettercontent.nativeinventorytestsupport;

import com.google.gson.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.CuriosApi;
import java.nio.file.*;
import java.util.*;

/** Disposable native menus; every tested craft/transfer is dispatched by the real client. */
@Mod.EventBusSubscriber(modid="better_native_inventory_test_support")
public final class NativeContract {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("better_native_inventory_test_support/contract");
    private static Session session;
    @SubscribeEvent public static void register(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("nativeinventorycontract").requires(s->s.hasPermission(4)).then(Commands.argument("player",EntityArgument.player()).then(Commands.argument("run",StringArgumentType.word()).then(Commands.argument("mode",StringArgumentType.word()).executes(c->{
            var p=EntityArgument.getPlayer(c,"player");String run=StringArgumentType.getString(c,"run"),mode=StringArgumentType.getString(c,"mode");
            NativeSupport.require(session==null,"native contract cannot retry in this JVM");
            NativeSupport.require(p.getGameProfile().getName().equals(NativeSupport.property("player"))&&run.equals(NativeSupport.property("run_id"))&&mode.equals(NativeSupport.property("mode")),"fixture identity mismatch");
            try { session=new Session(p,run,mode); } catch(Exception failure) { throw new IllegalStateException("native fixture initialization failed",failure); } return 1;
        })))));
        e.getDispatcher().register(Commands.literal("nativeinventorybarrier").then(Commands.argument("run",StringArgumentType.word()).then(Commands.argument("request",StringArgumentType.word()).executes(c->{
            if(session!=null&&c.getSource().getPlayer()==session.p&&StringArgumentType.getString(c,"run").equals(session.run))session.barrier(StringArgumentType.getString(c,"request"));return 1;
        }))));
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){if(e.phase==TickEvent.Phase.END&&session!=null&&!session.finished)session.tick();}
    public static void observePacket(ServerPlayer player,String kind,int menu,int slot,String operation)throws Exception {
        if(!player.server.isSameThread()||session==null||session.finished||session.p!=player||session.request==null)return;
        JsonObject packet=new JsonObject();packet.addProperty("run_id",session.run);packet.addProperty("request_id",session.request.get("request_id").getAsString());packet.addProperty("kind",kind);packet.addProperty("menu_id",menu);packet.addProperty("slot",slot);packet.addProperty("operation",operation);
        session.packets.add(packet);NativeSupport.atomic(session.dir.resolve(session.request.get("request_id").getAsString()+"-inbound-packets.json"),session.packets);
    }
    static net.minecraft.world.item.Item item(String id){return NativeSupport.item(id);}
    static final class Session {
        final ServerPlayer p;final String run,mode;final Path dir;final JsonArray specs,rows=new JsonArray();
        final List<ItemStack> original=new ArrayList<>();final ItemStack originalBag;final GameType originalMode;final boolean originalInvulnerable;
        final Set<UUID> originalEntities=new HashSet<>();final Map<BlockPos,net.minecraft.world.level.block.state.BlockState> blocks=new HashMap<>(),placedBlocks=new HashMap<>();
        final Map<String,List<ItemStack>> originalCurios=new TreeMap<>();final List<Recipe<?>> newlyAwarded=new ArrayList<>();double attackBefore;
        int index,stage,ticks,requestTicks,barrierDue;boolean finished;JsonObject request;JsonArray packets=new JsonArray();String pendingBarrier;String caseId,action;CraftingRecipe recipe;ItemStack output;
        Map<String,Long> before,delta;JsonObject noChange;long outputBefore;int expectedCrafts;
        String pendingSeedAction;int seededAt;
        Session(ServerPlayer p,String run,String mode)throws Exception{
            this.p=p;this.run=run;this.mode=mode;dir=NativeSupport.root();
            NativeSupport.require(Set.of("sentinel","full").contains(mode),"invalid mode");
            specs=NativeSupport.read(Path.of(NativeSupport.property("manifest"))).getAsJsonArray(mode);
            NativeSupport.require(specs.size()>0,"empty native manifest");
            NativeSupport.require(p.containerMenu==p.inventoryMenu&&p.inventoryMenu.getCarried().isEmpty(),"initial native menu/cursor not closed");
            for(int i=0;i<p.getInventory().getContainerSize();i++)original.add(p.getInventory().getItem(i).copy());
            originalBag=backpackSlot().getStackInSlot(0).copy();originalMode=p.gameMode.getGameModeForPlayer();originalInvulnerable=p.isInvulnerable();
            CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getCurios().forEach((id,s)->{List<ItemStack> saved=new ArrayList<>();for(int i=0;i<s.getStacks().getSlots();i++)saved.add(s.getStacks().getStackInSlot(i).copy());originalCurios.put(id,saved);});
            for(var entity:p.serverLevel().getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(16)))originalEntities.add(entity.getUUID());
            // Isolate inventory qualification from unrelated hostile attacks, only on
            // this disposable fixture player. Survival/instabuild authority stays native.
            try{
                p.setGameMode(GameType.SURVIVAL);NativeSupport.require(!p.getAbilities().instabuild,"native fixture must not gain creative item authority");p.setInvulnerable(true);
                JsonObject isolation=new JsonObject();isolation.addProperty("run_id",run);isolation.addProperty("player",p.getUUID().toString());isolation.addProperty("game_mode",p.gameMode.getGameModeForPlayer().getName());isolation.addProperty("instabuild",p.getAbilities().instabuild);isolation.addProperty("original_invulnerable",originalInvulnerable);isolation.addProperty("fixture_invulnerable",p.isInvulnerable());NativeSupport.atomic(dir.resolve("fixture-player-isolation.json"),isolation);
            }catch(Exception failure){p.setInvulnerable(originalInvulnerable);p.setGameMode(originalMode);throw failure;}
        }
        net.minecraftforge.items.IItemHandlerModifiable backpackSlot(){return CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getStacksHandler("better_backpack").orElseThrow().getStacks();}
        // A normal chat command costs20 spam points and decays1 per server tick.
        // Pace fixture barriers through ordinary observation; never bypass spam protection.
        void barrier(String id){if(request!=null&&request.get("request_id").getAsString().equals(id)){pendingBarrier=id;barrierDue=ticks+20;}}
        void publishBarrier()throws Exception{if(pendingBarrier!=null&&ticks>=barrierDue){
            JsonObject sync=new JsonObject();sync.addProperty("run_id",run);sync.addProperty("request_id",pendingBarrier);sync.add("snapshot",NativeSupport.snapshot(p.containerMenu));NativeSupport.atomic(dir.resolve("sync-"+p.getGameProfile().getName()+".json"),sync);pendingBarrier=null;
        }}
        void tick(){
            ticks++;
            try{
                NativeSupport.require(p.isAlive()&&p.server.getPlayerList().getPlayer(p.getUUID())==p&&p.isInvulnerable()&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&!p.getAbilities().instabuild,"native fixture isolation breached: death/disconnect/protection/Survival authority");
                NativeSupport.require(ticks<18000,"native contract global deadline");publishBarrier();
                if(index==specs.size()){finish();return;}
                if(request!=null){
                    NativeSupport.require(++requestTicks<800,"native client response timeout "+caseId+" "+action);
                    Path f=dir.resolve("response-"+p.getGameProfile().getName()+".json");if(!Files.isRegularFile(f))return;
                    JsonObject response=NativeSupport.read(f);if(!response.get("request_id").equals(request.get("request_id"))||!response.get("run_id").getAsString().equals(run))return;
                    NativeSupport.require(response.get("status").getAsString().equals("passed"),"native client failed: "+response);
                    NativeSupport.require(response.get("snapshot").equals(NativeSupport.snapshot(p.containerMenu)),"server/client final snapshots differ");
                    if(action.equals("click"))NativeSupport.require(packets.size()==1&&packets.get(0).getAsJsonObject().get("kind").getAsString().equals("container_click")&&packets.get(0).getAsJsonObject().get("slot").getAsInt()==request.get("slot").getAsInt()&&packets.get(0).getAsJsonObject().get("operation").getAsString().equals("QUICK_MOVE"),"actual native QUICK_MOVE inbound packet missing/mismatched");
                    if(action.equals("recipe_fill"))NativeSupport.require(packets.size()==1&&packets.get(0).getAsJsonObject().get("kind").getAsString().equals("place_recipe"),"native recipe-book inbound packet missing");
                    if(action.equals("emi_fill"))NativeSupport.require(response.has("handler")&&response.get("handler").getAsString().startsWith("dev.emi."),"default native EMI handler evidence missing");
                    if(action.equals("click_sequence"))NativeSupport.require(packets.size()==request.getAsJsonArray("clicks").size(),"normal click sequence inbound packet count mismatch");
                    if(action.equals("open_backpack"))NativeSupport.require(packets.size()==1&&packets.get(0).getAsJsonObject().get("kind").getAsString().equals("use_item"),"native backpack item-use packet missing");
                    NativeSupport.atomic(dir.resolve(request.get("request_id").getAsString()+"-response.json"),response);
                    request=null;requestTicks=0;advance(response);return;
                }
                if(pendingSeedAction!=null){awaitSeedResult();return;}
                prepare();
            }catch(Exception ex){
                row(false,ex.toString());
                // Fail closed at the first useful diagnosis; remaining rows are explicitly aborted.
                for(index++;index<specs.size();index++){caseId=specs.get(index).getAsJsonObject().get("id").getAsString();row(false,"aborted after prerequisite failure; not an independent defect");}
                try{finish();}catch(Exception cleanup){LOG.error("native contract restoration/report failed",cleanup);finished=true;}
            }
        }
        void prepare()throws Exception{
            caseId=specs.get(index).getAsJsonObject().get("id").getAsString();stage=0;
            p.closeContainer();p.getInventory().clearContent();backpackSlot().setStackInSlot(0,ItemStack.EMPTY);cleanEntities();
            NativeSupport.require(p.inventoryMenu.slots.size()==46,"vanilla InventoryMenu must retain exact46 slot IDs");
            if(caseId.startsWith("native.player.")||caseId.startsWith("native.table.")||caseId.startsWith("native.machine.")){
                boolean table=!caseId.startsWith("native.player.");if(table)openBlock(caseId.startsWith("native.machine.")?"tconstruct:crafting_station":"minecraft:crafting_table");
                recipe=findRecipe(caseId.endsWith("honey")?Items.HONEY_BLOCK:Items.OAK_PLANKS);output=recipe.getResultItem(p.level().registryAccess()).copy();
                String state=caseId.substring(caseId.lastIndexOf('.')+1);fill(state,output);expectedCrafts=state.equals("full")?0:state.equals("one_output")?1:3;
                // Open the actual native screen before seeding: FastWorkbench's normal
                // client recipe packet is screen-scoped and must not be discarded in world view.
                send(table?"snapshot":"open",null);
            }else if(caseId.startsWith("native.emi.")||caseId.startsWith("native.recipe_book.")){
                if(caseId.endsWith("table"))openBlock("minecraft:crafting_table");recipe=findRecipe(Items.OAK_PLANKS);output=recipe.getResultItem(p.level().registryAccess()).copy();
                // Give exactly one complete recipe in normal player storage; native fill must conserve it.
                for(var ingredient:recipe.getIngredients())if(!ingredient.isEmpty()){
                    var stack=ingredient.getItems()[0].copy();stack.setCount(1);NativeSupport.require(p.getInventory().add(stack)&&stack.isEmpty(),"recipe ingredient fixture insertion failed");
                }
                before=ledger();delta=craftDelta(recipe,output,1);outputBefore=stored(output);
                send(caseId.endsWith("table")?"snapshot":"open",null);
            }else if(caseId.equals("native.chest")||caseId.equals("native.furnace")){
                openBlock(caseId.endsWith("chest")?"minecraft:chest":"minecraft:furnace");p.containerMenu.getSlot(0).set(new ItemStack(Items.COBBLESTONE,7));before=ledger();send("snapshot",null);
            }else if(caseId.equals("native.click_sequence")){
                openBlock("minecraft:chest");p.containerMenu.getSlot(0).set(new ItemStack(Items.OAK_PLANKS,32));p.containerMenu.getSlot(1).set(new ItemStack(Items.OAK_PLANKS,16));p.getInventory().setItem(0,new ItemStack(Items.BOWL,3));before=ledger();send("snapshot",null);
            }else if(caseId.startsWith("native.theme.")){
                p.getInventory().setItem(0,new ItemStack(Items.OAK_PLANKS,12));p.getInventory().setItem(35,new ItemStack(Items.TORCH,17));before=ledger();send("open",null);
            }else if(caseId.equals("native.backpack_open")){
                NativeSupport.require(p.getInventory().selected==0,"fresh backpack fixture requires native selected hotbar0");p.getInventory().setItem(0,new ItemStack(item("sophisticatedbackpacks:netherite_backpack")));send("open_backpack",null);
            }else if(caseId.equals("native.backpack_independence")){
                ItemStack bag=new ItemStack(item("sophisticatedbackpacks:netherite_backpack"));backpackSlot().setStackInSlot(0,bag);
                var wrapper=bag.getCapability(net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper.getCapabilityInstance()).resolve().orElseThrow();
                wrapper.getInventoryHandler().setStackInSlot(0,new ItemStack(Items.TORCH,17));
                NativeSupport.require(wrapper.getContentsUuid().isPresent()&&wrapper.getInventoryHandler().getSlots()==120,"fresh native bag identity/capacity missing");
                p.getInventory().setItem(9,new ItemStack(Items.PAPER,5));p.getInventory().setItem(35,new ItemStack(Items.BOWL,3));
                NativeSupport.require(p.getInventory().getItem(9).is(Items.PAPER)&&p.getInventory().getItem(35).is(Items.BOWL),"player main slots incorrectly alias bag");
                noChange=NativeSupport.snapshot(p.inventoryMenu);before=ledger();send("open",null);
            }else if(caseId.equals("native.curios_policy")){
                var h=CuriosApi.getCuriosInventory(p).resolve().orElseThrow();Set<String> expected=Set.of("head","necklace","body","hands","belt","feet","ring","charm","back","hook","water","better_backpack");
                Set<String> actual=new HashSet<>();h.getCurios().forEach((id,s)->{if(s.getStacks().getSlots()>0){NativeSupport.require(s.getStacks().getSlots()==1,"curios cardinality changed "+id);actual.add(id);}});
                NativeSupport.require(actual.equals(expected),"native Curios slots differ "+actual);
                NativeSupport.require(h.getStacksHandler("hands").orElseThrow().getStacks().getStackInSlot(0).isEmpty(),"disposable Curios hands fixture must initially be empty");
                p.getInventory().setItem(0,new ItemStack(item("aether:iron_gloves")));attackBefore=p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);before=ledger();send("open_curios",null);
            }else throw new IllegalStateException("undeclared native case implementation "+caseId);
        }
        void advance(JsonObject response)throws Exception{
            if(stage==0){stage=1;
                if(caseId.equals("native.backpack_open")){
                    var wrapper=p.getInventory().getItem(0).getCapability(net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper.getCapabilityInstance()).resolve().orElseThrow();NativeSupport.require(wrapper.getContentsUuid().isPresent()&&wrapper.getInventoryHandler().getSlots()==120&&p.containerMenu.getClass().getName().contains("sophisticatedbackpacks"),"native backpack screen/menu/identity/capacity missing");before=ledger();send("snapshot",null);return;
                }
                if(caseId.startsWith("native.player.")||caseId.startsWith("native.table.")||caseId.startsWith("native.machine.")){
                    seed(recipe,3);output=recipe.assemble(grid(),p.level().registryAccess());
                    pendingSeedAction="click";seededAt=ticks;
                }
                else if(caseId.startsWith("native.emi."))send("emi_fill",null);
                else if(caseId.startsWith("native.recipe_book."))send("recipe_fill",null);
                else if(caseId.equals("native.chest")||caseId.equals("native.furnace"))send("click",0);
                else if(caseId.equals("native.click_sequence")){
                    sendSequence(new Object[][]{{0,0,"PICKUP"},{2,1,"PICKUP"},{1,0,"PICKUP"},{2,0,"SWAP"},{1,0,"PICKUP"},{-999,0,"QUICK_CRAFT"},{3,1,"QUICK_CRAFT"},{4,1,"QUICK_CRAFT"},{-999,2,"QUICK_CRAFT"},{0,0,"PICKUP"},{0,0,"PICKUP"},{0,0,"PICKUP_ALL"},{5,0,"PICKUP"}});
                }else if(caseId.equals("native.curios_policy")){
                    var hands=p.containerMenu.slots.stream().filter(s->s instanceof top.theillusivec4.curios.common.inventory.CurioSlot c&&!c.isCosmetic()&&c.getIdentifier().equals("hands")).findFirst().orElseThrow(()->new IllegalStateException("native Curios hands slot absent"));
                    NativeSupport.require(hands.mayPlace(p.getInventory().getItem(0)),"Aether gloves not accepted by native hands slot");
                    int source=p.containerMenu.slots.stream().filter(s->s.container==p.getInventory()&&s.getContainerSlot()==0).findFirst().orElseThrow().index;
                    sendSequence(new Object[][]{{source,0,"PICKUP"},{hands.index,0,"PICKUP"}});
                }
                else if(caseId.startsWith("native.theme.")){noChange=NativeSupport.snapshot(p.containerMenu);send(caseId.endsWith("reload")?"reload":"theme_off",null);}
                else send("snapshot",null);
                return;
            }
            if(stage==1&&(caseId.startsWith("native.emi.")||caseId.startsWith("native.recipe_book."))){
                NativeSupport.require(before.equals(ledger()),"native recipe fill lost or created ingredients");NativeSupport.require(recipe.matches(grid(),p.level()),"native fill did not produce matching grid");
                stage=2;send("click",resultSlot());return;
            }
            if((stage==1||stage==2)&&(caseId.startsWith("native.player.")||caseId.startsWith("native.table.")||caseId.startsWith("native.machine.")||caseId.startsWith("native.emi.")||caseId.startsWith("native.recipe_book."))){
                Map<String,Long> expected=new TreeMap<>(before);delta.forEach((k,v)->expected.merge(k,v,Long::sum));expected.entrySet().removeIf(e->e.getValue()==0);
                JsonObject accounting=new JsonObject();accounting.addProperty("run_id",run);accounting.addProperty("case_id",caseId);accounting.add("before",NativeSupport.JSON.toJsonTree(before));accounting.add("expected_delta",NativeSupport.JSON.toJsonTree(delta));accounting.add("expected",NativeSupport.JSON.toJsonTree(expected));accounting.add("actual",NativeSupport.JSON.toJsonTree(ledger()));
                NativeSupport.atomic(dir.resolve(caseId+"-server-accounting.json"),accounting);
                NativeSupport.require(expected.equals(ledger()),"native craft accounting expected="+expected+" actual="+ledger());
                int crafts=(caseId.startsWith("native.emi.")||caseId.startsWith("native.recipe_book."))?1:expectedCrafts;
                NativeSupport.require(stored(output)-outputBefore==(long)crafts*output.getCount(),"native crafted output dropped/hidden instead of stored");
            }else{
                Map<String,Long> actual=ledger();JsonObject observation=new JsonObject();observation.addProperty("run_id",run);observation.addProperty("case_id",caseId);observation.addProperty("stage",stage);observation.addProperty("player_alive",p.isAlive());observation.addProperty("player_position",p.position().toString());observation.add("expected",NativeSupport.JSON.toJsonTree(before));observation.add("actual",NativeSupport.JSON.toJsonTree(actual));observation.add("menu",NativeSupport.snapshot(p.containerMenu));NativeSupport.atomic(dir.resolve(caseId+"."+stage+"-server-observation.json"),observation);
                NativeSupport.require(before.equals(actual),"native transfer/theme/observation lost or created items expected="+before+" actual="+actual);
                if(caseId.equals("native.chest")||caseId.equals("native.furnace"))NativeSupport.require(p.containerMenu.getSlot(0).getItem().isEmpty(),"native transfer inert");
                if(caseId.startsWith("native.theme."))NativeSupport.require(noChange.equals(NativeSupport.snapshot(p.containerMenu)),"presentation/reload changed native menu/contents");
                if(caseId.equals("native.click_sequence")&&stage==1)NativeSupport.require(p.containerMenu.getSlot(5).getItem().is(Items.OAK_PLANKS)&&p.containerMenu.getSlot(5).getItem().getCount()==48&&p.containerMenu.getSlot(2).getItem().is(Items.BOWL)&&p.containerMenu.getSlot(2).getItem().getCount()==3&&p.containerMenu.getCarried().isEmpty(),"native pickup/split/merge/number/drag/collect destination accounting differs");
                if(caseId.equals("native.curios_policy"))NativeSupport.require(CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getStacksHandler("hands").orElseThrow().getStacks().getStackInSlot(0).is(item("aether:iron_gloves"))&&p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)>attackBefore,"native Aether gloves equipment/effect missing");
                if(caseId.equals("native.backpack_independence")){NativeSupport.require(noChange.equals(NativeSupport.snapshot(p.inventoryMenu)),"bag equipment changed vanilla slot IDs/contents");NativeSupport.require(FixtureBackpack.equipped(p).orElseThrow().slots().getStackInSlot(0).getCount()==17,"normal player writes changed native bag");}
            }
            if(caseId.equals("native.theme.disabled")&&stage==1){stage=3;send("theme_restore",null);return;}
            if(stage<10){before=ledger();stage=10;send("close",null);return;}
            NativeSupport.require(before.equals(ledger()),"normal close changed native accounting");
            if(stage==10){stage=11;send("open",null);return;}
            if(stage==11){stage=12;send("close",null);return;}
            row(true,"actual native client actions and inbound packets, independent server ledger, exact synchronized client snapshot, normal close/reopen/close passed");index++;request=null;
        }
        void send(String action,Integer slot)throws Exception{
            this.action=action;pendingBarrier=null;packets=new JsonArray();request=new JsonObject();request.addProperty("schema","bc.native_inventory.request.v1");request.addProperty("run_id",run);request.addProperty("request_id",caseId+"."+stage);request.addProperty("action",action);request.add("pre_snapshot",NativeSupport.snapshot(p.containerMenu));
            if(slot!=null)request.addProperty("slot",slot);if(recipe!=null)request.addProperty("recipe_id",recipe.getId().toString());
            NativeSupport.atomic(dir.resolve("request-"+p.getGameProfile().getName()+".json"),request);requestTicks=0;
        }
        void sendSequence(Object[][] clicks)throws Exception {
            send("click_sequence",null);JsonArray sequence=new JsonArray();for(var step:clicks){JsonObject c=new JsonObject();c.addProperty("slot",(Integer)step[0]);c.addProperty("button",(Integer)step[1]);c.addProperty("type",(String)step[2]);sequence.add(c);}request.add("clicks",sequence);NativeSupport.atomic(dir.resolve("request-"+p.getGameProfile().getName()+".json"),request);
        }
        CraftingContainer grid(){for(var slot:p.containerMenu.slots)if(slot.container instanceof CraftingContainer c)return c;throw new IllegalStateException("native crafting grid absent");}
        int resultSlot(){for(var slot:p.containerMenu.slots)if(slot instanceof ResultSlot)return slot.index;throw new IllegalStateException("native result slot absent");}
        CraftingRecipe findRecipe(Item result){
            String id=result==Items.OAK_PLANKS?"minecraft:oak_planks":result==Items.HONEY_BLOCK?"minecraft:honey_block":"";
            var loaded=p.server.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(id)).orElseThrow(()->new IllegalStateException("explicit native fixture recipe missing "+id));
            NativeSupport.require(loaded instanceof CraftingRecipe,"fixture recipe is not native crafting "+id);var recipe=(CraftingRecipe)loaded;
            NativeSupport.require(recipe.canCraftInDimensions(2,2)&&recipe.getResultItem(p.level().registryAccess()).is(result),"explicit native recipe shape/output changed "+id);
            if(!p.getRecipeBook().contains(recipe)){newlyAwarded.add(recipe);p.awardRecipes(List.of(recipe));}return recipe;
        }
        void seed(CraftingRecipe recipe,int amount){var grid=grid();int width=recipe instanceof ShapedRecipe s?s.getWidth():2;
            for(int i=0;i<recipe.getIngredients().size();i++){var ingredient=recipe.getIngredients().get(i);if(ingredient.isEmpty())continue;ItemStack value=ingredient.getItems()[0].copy();value.setCount(amount);int cell=recipe instanceof ShapedRecipe?(i/width)*grid.getWidth()+i%width:i;grid.setItem(cell,value);}
            p.containerMenu.slotsChanged(grid);
            JsonObject seed=new JsonObject();seed.addProperty("run_id",run);seed.addProperty("case_id",caseId);seed.addProperty("recipe_id",recipe.getId().toString());seed.addProperty("recipe_class",recipe.getClass().getName());seed.addProperty("grid_class",grid.getClass().getName());seed.addProperty("matches",recipe.matches(grid,p.level()));seed.add("assembled",NativeSupport.stack(recipe.assemble(grid,p.level().registryAccess())));seed.add("menu",NativeSupport.snapshot(p.containerMenu));
            try{NativeSupport.atomic(dir.resolve(caseId+"-seed.json"),seed);}catch(Exception failure){throw new IllegalStateException("native seed evidence publication failed",failure);}
            NativeSupport.require(recipe.matches(grid,p.level()),"native seeded recipe does not match "+seed);
        }
        void awaitSeedResult()throws Exception{
            int elapsed=ticks-seededAt;ItemStack actual=p.containerMenu.getSlot(resultSlot()).getItem();
            JsonObject readiness=new JsonObject();readiness.addProperty("run_id",run);readiness.addProperty("case_id",caseId);readiness.addProperty("ordinary_ticks_elapsed",elapsed);readiness.addProperty("matches",recipe.matches(grid(),p.level()));readiness.add("expected_result",NativeSupport.stack(output));readiness.add("menu",NativeSupport.snapshot(p.containerMenu));
            NativeSupport.atomic(dir.resolve(caseId+"-seed-readiness.json"),readiness);
            NativeSupport.require(recipe.matches(grid(),p.level()),"native seeded recipe changed while awaiting normal result update");
            NativeSupport.require(elapsed<=20,"native seeded result did not become ready within20 ordinary server ticks "+readiness);
            if(actual.isEmpty())return;
            NativeSupport.require(ItemStack.isSameItemSameTags(actual,output)&&actual.getCount()==output.getCount(),"native seeded result differs from recipe assembly "+readiness);
            before=ledger();delta=craftDelta(recipe,output,expectedCrafts);outputBefore=stored(output);
            String next=pendingSeedAction;pendingSeedAction=null;send(next,resultSlot());
        }
        void fill(String state,ItemStack output){
            if(Set.of("full","one_output","hotbar_full","main_full").contains(state))for(int i=0;i<36;i++)if(state.equals("full")||state.equals("one_output")||state.equals("hotbar_full")&&i<9||state.equals("main_full")&&i>=9)p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
            if(state.equals("merge")||state.equals("one_output")){ItemStack partial=output.copy();partial.setCount(output.getMaxStackSize()-(state.equals("one_output")?output.getCount():1));p.getInventory().setItem(0,partial);}
        }
        Map<String,Long> craftDelta(CraftingRecipe recipe,ItemStack output,int crafts){
            Map<String,Long> d=new TreeMap<>();for(var ingredient:recipe.getIngredients())if(!ingredient.isEmpty())d.merge(NativeSupport.key(ingredient.getItems()[0]),-(long)crafts,Long::sum);
            for(var remainder:recipe.getRemainingItems(grid()))if(!remainder.isEmpty())d.merge(NativeSupport.key(remainder),(long)crafts*remainder.getCount(),Long::sum);
            d.merge(NativeSupport.key(output),(long)crafts*output.getCount(),Long::sum);return d;
        }
        Map<String,Long> ledger(){Map<String,Long> values=new TreeMap<>();java.util.function.Consumer<ItemStack> add=s->{if(!s.isEmpty())values.merge(NativeSupport.key(s),(long)s.getCount(),Long::sum);};
            for(int i=0;i<p.getInventory().getContainerSize();i++)add.accept(p.getInventory().getItem(i));
            CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getCurios().forEach((id,s)->{for(int i=0;i<s.getStacks().getSlots();i++)add.accept(s.getStacks().getStackInSlot(i));for(int i=0;i<s.getCosmeticStacks().getSlots();i++)add.accept(s.getCosmeticStacks().getStackInSlot(i));});
            for(var slot:p.containerMenu.slots)if(slot.container!=p.getInventory()&&!(slot instanceof ResultSlot)&&!(slot instanceof top.theillusivec4.curios.common.inventory.CurioSlot))add.accept(slot.getItem());add.accept(p.containerMenu.getCarried());
            for(var entity:p.serverLevel().getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(16)))if(!originalEntities.contains(entity.getUUID()))add.accept(entity.getItem());
            return values;
        }
        long stored(ItemStack output){long count=0;for(int i=0;i<36;i++){ItemStack s=p.getInventory().getItem(i);if(ItemStack.isSameItemSameTags(s,output))count+=s.getCount();}return count;}
        void openBlock(String id)throws Exception{
            var block=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation(id));NativeSupport.require(block!=Blocks.AIR,"native block missing "+id);
            BlockPos selected=null;var candidates=new ArrayList<BlockPos>();for(var pos:BlockPos.betweenClosed(p.blockPosition().offset(-4,-4,-4),p.blockPosition().offset(4,4,4)))candidates.add(pos.immutable());candidates.sort(Comparator.comparingDouble(pos->pos.distToCenterSqr(p.position())));
            for(var pos:candidates){if(!p.serverLevel().hasChunkAt(pos)||pos.distToCenterSqr(p.getEyePosition())>p.getBlockReach()*p.getBlockReach()||!p.serverLevel().isEmptyBlock(pos)||p.serverLevel().getBlockEntity(pos)!=null||!p.serverLevel().getEntities(null,new net.minecraft.world.phys.AABB(pos)).isEmpty())continue;
                boolean solid=true;for(int depth=1;depth<=4;depth++){var below=pos.below(depth);var s=p.serverLevel().getBlockState(below);if(!s.isFaceSturdy(p.serverLevel(),below,net.minecraft.core.Direction.UP)||!p.serverLevel().getFluidState(below).isEmpty()||s.is(net.minecraft.tags.BlockTags.LEAVES)||s.is(net.minecraft.tags.BlockTags.LOGS))solid=false;}if(solid){selected=pos;break;}}
            NativeSupport.require(selected!=null,"native menu fixture requires reachable empty space on existing solid ground; no artificial support or relocation");
            blocks.putIfAbsent(selected,p.serverLevel().getBlockState(selected));NativeSupport.require(p.serverLevel().setBlockAndUpdate(selected,block.defaultBlockState()),"native block placement failed");placedBlocks.put(selected,block.defaultBlockState());
            var provider=p.serverLevel().getBlockState(selected).getMenuProvider(p.serverLevel(),selected);NativeSupport.require(provider!=null,"native menu provider missing "+id);p.openMenu(provider);NativeSupport.require(p.containerMenu!=p.inventoryMenu&&p.containerMenu.stillValid(p),"native provider failed to open valid menu");
            JsonObject placement=new JsonObject();placement.addProperty("id",caseId);placement.addProperty("block",id);placement.addProperty("position",selected.toShortString());NativeSupport.atomic(dir.resolve(caseId+"-placement.json"),placement);
        }
        void cleanEntities(){for(var e:p.serverLevel().getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(16)))if(!originalEntities.contains(e.getUUID()))e.discard();}
        void row(boolean pass,String detail){JsonObject r=new JsonObject();r.addProperty("id",caseId);r.addProperty("layer","client");r.addProperty("status",pass?"passed":"failed");r.addProperty("detail",detail);rows.add(r);}
        void finish()throws Exception{
            finished=true;String cleanup="passed";try{
                p.closeContainer();p.getInventory().clearContent();for(int i=0;i<original.size();i++)p.getInventory().setItem(i,original.get(i).copy());backpackSlot().setStackInSlot(0,originalBag.copy());p.setGameMode(originalMode);p.resetRecipes(newlyAwarded);cleanEntities();
                var restoredCurios=CuriosApi.getCuriosInventory(p).resolve().orElseThrow();originalCurios.forEach((id,saved)->{var slots=restoredCurios.getStacksHandler(id).orElseThrow().getStacks();for(int i=0;i<saved.size();i++)slots.setStackInSlot(i,saved.get(i).copy());});
                for(var entry:blocks.entrySet()){NativeSupport.require(p.serverLevel().getBlockState(entry.getKey()).getBlock()==placedBlocks.get(entry.getKey()).getBlock(),"fixture block missing/replaced; unexpected world state retained");NativeSupport.require(p.serverLevel().setBlockAndUpdate(entry.getKey(),entry.getValue()),"fixture block restore failed");}
                for(int i=0;i<original.size();i++)NativeSupport.require(ItemStack.matches(original.get(i),p.getInventory().getItem(i)),"physical restoration mismatch "+i);
                NativeSupport.require(ItemStack.matches(originalBag,backpackSlot().getStackInSlot(0)),"Curios backpack restoration mismatch");
                originalCurios.forEach((id,saved)->{var slots=restoredCurios.getStacksHandler(id).orElseThrow().getStacks();NativeSupport.require(slots.getSlots()==saved.size(),"Curios restore cardinality mismatch "+id);for(int i=0;i<saved.size();i++)NativeSupport.require(ItemStack.matches(saved.get(i),slots.getStackInSlot(i)),"Curios restoration mismatch "+id+":"+i);});
            }catch(Exception ex){cleanup="failed";LOG.error("native restoration failed",ex);}
            finally{p.setInvulnerable(originalInvulnerable);p.setGameMode(originalMode);}
            NativeSupport.require(p.isInvulnerable()==originalInvulnerable&&p.gameMode.getGameModeForPlayer()==originalMode,"native fixture protection/mode restoration mismatch");
            JsonObject report=new JsonObject();report.addProperty("schema","bc.native_inventory.contract.v1");report.addProperty("run_id",run);report.addProperty("player",p.getGameProfile().getName());report.addProperty("mode",mode);
            for(String key:List.of("client_sha256","server_sha256","presentation_sha256","support_sha256"))report.addProperty(key.startsWith("client")?"candidate_client_sha256":key.startsWith("server")?"candidate_server_sha256":key,NativeSupport.property(key));
            int passed=0;for(var r:rows)if(r.getAsJsonObject().get("status").getAsString().equals("passed"))passed++;
            report.add("rows",rows);report.addProperty("expected_total",specs.size());report.addProperty("total",rows.size());report.addProperty("passed",passed);report.addProperty("cleanup",cleanup);report.addProperty("status",passed==specs.size()&&cleanup.equals("passed")?"passed":"failed");report.addProperty("visual_acceptance","pending");
            NativeSupport.atomic(dir.resolve("native-inventory-report.json"),report);LOG.info("native-inventory-contract-report {}",report);
        }
    }
}
