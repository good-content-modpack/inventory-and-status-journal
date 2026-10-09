package com.bettercontent.nativeinventorytestsupport;

import com.google.gson.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackStorage;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.settings.memory.MemorySettingsCategory;
import net.p3pp3rf1y.sophisticatedcore.upgrades.stack.StackUpgradeItem;
import top.theillusivec4.curios.api.CuriosApi;
import java.nio.file.*;
import java.util.*;

/** Fresh DISPOSABLE fixtures only. Save may seed; verify NEVER initializes, saves, synchronizes or repairs. */
@Mod.EventBusSubscriber(modid="better_native_inventory_test_support")
public final class NativeCheckpoint {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("better_native_inventory_test_support/checkpoint");
    private static final Map<ServerPlayer,Set<String>> ATTEMPTED=new IdentityHashMap<>();
    private static final Map<MinecraftServer,Integer> INTEGRATED=new IdentityHashMap<>();
    @SubscribeEvent public static void register(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("nativeinventorycheckpoint").requires(s->s.hasPermission(4)).then(Commands.argument("player",EntityArgument.player()).then(Commands.argument("runId",StringArgumentType.word()).then(Commands.literal("save").executes(c->execute(EntityArgument.getPlayer(c,"player"),StringArgumentType.getString(c,"runId"),"save"))).then(Commands.literal("verify").executes(c->execute(EntityArgument.getPlayer(c,"player"),StringArgumentType.getString(c,"runId"),"verify"))))));
    }
    @SubscribeEvent public static void singleplayer(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;String operation=NativeSupport.property("singleplayer");if(operation.isBlank())return;
        var server=ServerLifecycleHooks.getCurrentServer();if(server==null||server.isDedicatedServer())return;
        int tick=INTEGRATED.getOrDefault(server,0);if(tick<0)return;INTEGRATED.put(server,++tick);
        String name=NativeSupport.property("player"),run=NativeSupport.property("run_id");
        try{
            NativeSupport.require(Set.of("save","verify").contains(operation),"invalid integrated operation");
            var p=server.getPlayerList().getPlayerByName(name);
            boolean joined=p!=null&&!p.isRemoved()&&p.connection!=null&&server.getPlayerList().getPlayer(p.getUUID())==p&&p.serverLevel().getPlayerByUUID(p.getUUID())==p;
            boolean ready=joined&&CuriosApi.getCuriosInventory(p).resolve().flatMap(h->h.getStacksHandler("better_backpack")).map(h->h.getStacks().getSlots()>0).orElse(false);
            if(ready){INTEGRATED.put(server,-1);if(!ATTEMPTED.getOrDefault(p,Set.of()).contains(run+":"+operation))execute(p,run,operation);}
            else if(tick>=160)throw new IllegalStateException("integrated joined player/Curios readiness timed out at160 server ticks");
        }catch(Exception ex){INTEGRATED.put(server,-1);report(name,run,operation,false,ex.toString());}
    }
    private static int execute(ServerPlayer p,String run,String operation){
        String name=p.getGameProfile().getName();boolean passed=false;String detail;
        try{
            NativeSupport.require(name.equals(NativeSupport.property("player"))&&run.equals(NativeSupport.property("run_id"))&&name.matches("[A-Za-z0-9_]{1,16}")&&run.matches("[A-Za-z0-9_.-]{1,128}"),"exact fixture identity rejected");
            NativeSupport.require(ATTEMPTED.computeIfAbsent(p,x->new HashSet<>()).add(run+":"+operation),"duplicate checkpoint attempt per connection");
            Path expectedFile=NativeSupport.root().resolve("checkpoint-"+name+"-"+run+".json");
            if(operation.equals("save")){
                Files.createDirectories(NativeSupport.root());NativeSupport.require(!Files.exists(expectedFile),"duplicate destructive save");
                Files.writeString(expectedFile.resolveSibling(expectedFile.getFileName()+".save-claimed"),p.getUUID().toString(),StandardOpenOption.CREATE_NEW);
                p.closeContainer();NativeSupport.require(p.containerMenu==p.inventoryMenu&&p.inventoryMenu.getCarried().isEmpty(),"normal native close failed");
                seed(p,run);JsonObject before=snapshot(p);p.server.getPlayerList().saveAll();NativeSupport.require(before.equals(snapshot(p)),"normal player save mutated native storage");
                JsonObject expected=new JsonObject();expected.addProperty("schema","bc.native_inventory.checkpoint.expected.v1");expected.addProperty("run_id",run);expected.addProperty("player",name);expected.addProperty("player_uuid",p.getUUID().toString());expected.add("snapshot",before);NativeSupport.atomic(expectedFile,expected);
                detail="native vanilla craft and native handler60+4 merge,120/Omega/MAX/filter/fullNBT seeded; player saved normally; world save delegated to genuine lifecycle";
            }else{
                NativeSupport.require(operation.equals("verify")&&p.containerMenu==p.inventoryMenu&&p.inventoryMenu.getCarried().isEmpty(),"read-only verify requires native closed menu/cursor");
                JsonObject expected=NativeSupport.read(expectedFile);
                NativeSupport.require(expected.get("schema").getAsString().equals("bc.native_inventory.checkpoint.expected.v1")&&expected.get("run_id").getAsString().equals(run)&&expected.get("player").getAsString().equals(name)&&expected.get("player_uuid").getAsString().equals(p.getUUID().toString()),"persisted checkpoint identity mismatch");
                JsonObject actual=snapshot(p);NativeSupport.atomic(NativeSupport.root().resolve("checkpoint-observed-"+name+"-"+run+"-"+System.nanoTime()+".json"),actual);
                NativeSupport.require(expected.get("snapshot").equals(actual),"persisted native count/fullNBT/UUID/settings/upgrades/Curios/player snapshot mismatch");observeForge(p,run);detail="exact native persisted snapshot matched; independent ordinary Forge main36 and separate native120/filter/Omega getters did not mutate native roots";
            }
            passed=true;
        }catch(Exception ex){detail=ex.toString();}
        report(name,run,operation,passed,detail);return passed?1:0;
    }
    private static void report(String name,String run,String operation,boolean passed,String detail){
        JsonObject r=new JsonObject();r.addProperty("schema","bc.native_inventory.checkpoint.v1");r.addProperty("run_id",run);r.addProperty("player",name);r.addProperty("operation",operation);r.addProperty("status",passed?"passed":"failed");r.addProperty("detail",detail);
        try{NativeSupport.atomic(NativeSupport.root().resolve("checkpoint-report-"+name+"-"+run+"-"+operation+".json"),r);}catch(Exception ex){r.addProperty("status","failed");r.addProperty("detail",detail+"; report publication failure: "+ex);}
        LOG.info("native-inventory-checkpoint-report {}",r);
    }
    private static ItemStack tagged(String id,int count,String run,String location){ItemStack stack=new ItemStack(NativeSupport.item(id),count);CompoundTag label=new CompoundTag();label.putString("run_id",run);label.putString("location",location);stack.getOrCreateTag().put("bc_native_inventory_checkpoint",label);return stack;}
    private static ItemStack filter(String run){return tagged("minecraft:amethyst_shard",1,run,"memory-accepted");}
    private static void seed(ServerPlayer p,String run){
        var worn=CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getStacksHandler("better_backpack").orElseThrow().getStacks();
        worn.setStackInSlot(0,tagged("sophisticatedbackpacks:netherite_backpack",1,run,"equipped-bag"));
        var owner=worn.getStackInSlot(0);var wrapper=owner.getCapability(net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper.getCapabilityInstance()).resolve().orElseThrow();
        // Native handler initializes its own fresh fixture item. No explicit UUID/root setter exists here.
        var inventory=wrapper.getInventoryHandler();NativeSupport.require(wrapper.getContentsUuid().isPresent()&&inventory.getSlots()==120,"native fresh120 initialization failed");
        var bag=FixtureBackpack.equipped(p).orElseThrow();ItemStack upgrade=new ItemStack(NativeSupport.item("sophisticatedbackpacks:stack_upgrade_omega_tier"));
        NativeSupport.require(upgrade.getItem() instanceof StackUpgradeItem&&((StackUpgradeItem)upgrade.getItem()).canAddUpgradeTo(wrapper,upgrade,false,false).isSuccessful(),"native Omega illegal");
        var upgrades=wrapper.getUpgradeHandler();int target=-1;for(int i=0;i<upgrades.getSlots();i++){NativeSupport.require(upgrades.getStackInSlot(i).isEmpty(),"fresh native upgrade cell occupied");if(target<0&&upgrades.isItemValid(i,upgrade))target=i;}
        NativeSupport.require(target>=0&&upgrades.insertItem(target,upgrade,false).isEmpty(),"native Omega insertion failed");
        NativeSupport.require(upgrades.getTypeWrappers(StackUpgradeItem.TYPE).size()==1&&StackUpgradeItem.getInventorySlotLimit(wrapper)==Integer.MAX_VALUE,"native Omega limit inactive");
        var memory=wrapper.getSettingsHandler().getTypeCategory(MemorySettingsCategory.class);NativeSupport.require(memory!=null,"native memory settings absent");memory.setIgnoreNbt(false);memory.setFilter(118,filter(run));
        NativeSupport.require(memory.isSlotSelected(118)&&memory.matchesFilter(118,filter(run))&&!memory.matchesFilter(118,tagged("minecraft:amethyst_shard",1,run,"memory-rejected")),"native filter fixture invalid");
        for(int i=0;i<120;i++)inventory.setStackInSlot(i,ItemStack.EMPTY);p.getInventory().clearContent();
        inventory.setStackInSlot(0,new ItemStack(Items.OAK_PLANKS,60));inventory.setStackInSlot(1,tagged("minecraft:glass_bottle",11,run,"bag-second"));inventory.setStackInSlot(117,tagged("minecraft:bowl",5,run,"bag-bowl"));
        ItemStack oversized=tagged("minecraft:torch",300,run,"bag-off-face300"),maximum=tagged("minecraft:cobblestone",Integer.MAX_VALUE,run,"bag-last-max");
        NativeSupport.require(inventory.getStackLimit(27,oversized)==Integer.MAX_VALUE&&inventory.getStackLimit(119,maximum)==Integer.MAX_VALUE,"native Omega limits differ");
        NativeSupport.require(inventory.insertItem(27,oversized,false).isEmpty()&&inventory.insertItem(119,maximum,false).isEmpty(),"native large-stack insert remainder");
        NativeSupport.require(full(oversized).equals(full(inventory.getStackInSlot(27)))&&full(maximum).equals(full(inventory.getStackInSlot(119))),"native oversized full count/NBT differs");
        // Server-semantic checkpoint only. The separate first contract gate proves actual client dispatch.
        p.inventoryMenu.getSlot(1).set(new ItemStack(Items.OAK_LOG));NativeSupport.require(p.inventoryMenu.getSlot(0).getItem().is(Items.OAK_PLANKS)&&p.inventoryMenu.getSlot(0).getItem().getCount()==4,"vanilla checkpoint result mismatch");
        p.inventoryMenu.clicked(0,0,ClickType.QUICK_MOVE,p);int found=-1,total=0;for(int i=0;i<36;i++)if(p.getInventory().getItem(i).is(Items.OAK_PLANKS)){found=i;total+=p.getInventory().getItem(i).getCount();}
        NativeSupport.require(total==4&&found>=0&&p.inventoryMenu.getSlot(1).getItem().isEmpty()&&p.inventoryMenu.getCarried().isEmpty(),"vanilla checkpoint craft accounting failed");
        ItemStack crafted=p.getInventory().removeItem(found,4);NativeSupport.require(inventory.insertItem(0,crafted,false).isEmpty()&&inventory.getStackInSlot(0).getCount()==64,"native60+4 existing-stack merge failed");
        p.getInventory().setItem(0,tagged("minecraft:honey_block",3,run,"hotbar-first"));p.getInventory().setItem(35,tagged("minecraft:bucket",1,run,"main-last"));p.getInventory().setChanged();
    }
    private static CompoundTag existingContents(UUID id){
        CompoundTag saved=BackpackStorage.get().save(new CompoundTag()).copy();NativeSupport.require(saved.contains("backpackContents",Tag.TAG_LIST),"native owner registry absent");CompoundTag found=null;
        for(Tag t:saved.getList("backpackContents",Tag.TAG_COMPOUND)){CompoundTag record=(CompoundTag)t;NativeSupport.require(record.hasUUID("uuid"),"untyped native UUID");if(id.equals(record.getUUID("uuid"))){NativeSupport.require(found==null&&record.contains("contents",Tag.TAG_COMPOUND),"duplicate/malformed native owner");found=record.getCompound("contents").copy();}}
        NativeSupport.require(found!=null&&found.contains(IStorageWrapper.SETTINGS_TAG,Tag.TAG_COMPOUND),"native owner/settings absent before getters");return found;
    }
    private static JsonObject full(ItemStack s){JsonObject v=NativeSupport.stack(s);v.addProperty("full_nbt",NativeSupport.canonical(s.save(new CompoundTag())));return v;}
    private static JsonArray stacks(IItemHandler handler){JsonArray v=new JsonArray();for(int i=0;i<handler.getSlots();i++)v.add(full(handler.getStackInSlot(i)));return v;}
    private static JsonObject snapshot(ServerPlayer p){
        var h=CuriosApi.getCuriosInventory(p).resolve().orElseThrow();var owner=h.getStacksHandler("better_backpack").orElseThrow().getStacks().getStackInSlot(0);
        var wrapper=owner.getCapability(net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper.getCapabilityInstance()).resolve().orElseThrow();UUID id=wrapper.getContentsUuid().orElseThrow();CompoundTag nativeRoot=existingContents(id);
        JsonObject result=new JsonObject();JsonArray physical=new JsonArray();for(int i=0;i<p.getInventory().getContainerSize();i++)physical.add(full(p.getInventory().getItem(i)));result.add("inventory",physical);result.add("cursor",full(p.inventoryMenu.getCarried()));
        JsonObject curios=new JsonObject();for(String type:new TreeSet<>(h.getCurios().keySet())){var slots=h.getCurios().get(type);JsonObject entry=new JsonObject();entry.add("worn",stacks(slots.getStacks()));entry.add("cosmetic",stacks(slots.getCosmeticStacks()));JsonArray renders=new JsonArray();slots.getRenders().forEach(renders::add);entry.add("renders",renders);curios.add(type,entry);}result.add("curios",curios);
        JsonObject bag=new JsonObject();bag.addProperty("id",id.toString());bag.addProperty("capacity",wrapper.getInventoryHandler().getSlots());bag.add("stack",full(owner));bag.add("slots",stacks(wrapper.getInventoryHandler()));bag.add("upgrades",stacks(wrapper.getUpgradeHandler()));bag.addProperty("settings_nbt",NativeSupport.canonical(nativeRoot.getCompound(IStorageWrapper.SETTINGS_TAG)));bag.addProperty("upgrade_handler_nbt",NativeSupport.canonical(wrapper.getUpgradeHandler().serializeNBT().copy()));
        NativeSupport.require(id.equals(wrapper.getContentsUuid().orElseThrow()),"native getter changed persisted UUID");result.add("bag",bag);return result;
    }
    private static void observeForge(ServerPlayer p,String run)throws Exception{
        JsonObject before=snapshot(p),observation=new JsonObject();var bag=FixtureBackpack.equipped(p).orElseThrow();CompoundTag rootBefore=existingContents(bag.id());
        observation.addProperty("schema","bc.native_inventory.checkpoint.forge.v1");observation.addProperty("run_id",run);observation.addProperty("player",p.getGameProfile().getName());observation.addProperty("player_uuid",p.getUUID().toString());observation.addProperty("bag_uuid",bag.id().toString());observation.add("native_before",before);
        try{
            IItemHandler main=p.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP).resolve().orElseThrow();observation.addProperty("slots",main.getSlots());NativeSupport.require(main.getSlots()==36&&bag.slots().getSlots()==120,"native Forge main36 must remain independent of backpack120");
            JsonArray cells=new JsonArray(),limits=new JsonArray();for(int i=0;i<36;i++){cells.add(full(main.getStackInSlot(i)));limits.add(main.getSlotLimit(i));NativeSupport.require(full(p.getInventory().items.get(i)).equals(cells.get(i))&&main.getSlotLimit(i)==64,"ordinary Forge mapping/limit mismatch "+i);}observation.add("cells",cells);observation.add("limits",limits);
            boolean accepted=bag.slots().isItemValid(118,filter(run),p),rejected=bag.slots().isItemValid(118,tagged("minecraft:amethyst_shard",1,run,"memory-rejected"),p);observation.addProperty("native_filter_accepted",accepted);observation.addProperty("native_filter_rejected",rejected);NativeSupport.require(accepted&&!rejected&&bag.slots().getStackInSlot(118).isEmpty(),"persisted native filter mismatch");
            NativeSupport.require(bag.slots().getStackLimit(27,bag.slots().getStackInSlot(27))==Integer.MAX_VALUE&&bag.slots().getStackLimit(119,bag.slots().getStackInSlot(119))==Integer.MAX_VALUE,"native persisted Omega limit mismatch");
            JsonObject after=snapshot(p);observation.add("native_after",after);observation.addProperty("native_root_unchanged",rootBefore.equals(existingContents(bag.id())));NativeSupport.require(before.equals(after)&&rootBefore.equals(existingContents(bag.id())),"native/Forge read-only getters mutated storage");observation.addProperty("status","passed");
        }catch(Exception ex){observation.addProperty("status","failed");observation.addProperty("detail",ex.toString());throw ex;}
        finally{NativeSupport.atomic(NativeSupport.root().resolve("checkpoint-forge-observed-"+p.getGameProfile().getName()+"-"+run+"-"+System.nanoTime()+".json"),observation);}
    }
}
