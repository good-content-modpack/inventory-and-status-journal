package com.bettercontent.nativeinventorytestsupport;

import com.google.gson.*;
import com.bettercontent.betterjournalinventory.JournalPresentationConfig;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.registry.EmiRecipeFiller;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.concurrent.CompletableFuture;

/** Actual normal client actions. No synthetic pointer, server/menu repair or forced resend. */
@Mod.EventBusSubscriber(modid="better_native_inventory_test_support",value=Dist.CLIENT)
public final class NativeClient {
    private static JsonObject pending;
    private static String completed="",previous="";
    private static int ticks,start,dispatch=-1,stable;
    private static boolean openQueued;
    private static Boolean originalTheme;
    private static CompletableFuture<Void> reload;
    private static JsonArray geometry;
    private static JsonArray geometry(Minecraft mc){JsonArray out=new JsonArray();for(var slot:mc.player.containerMenu.slots){JsonArray c=new JsonArray();c.add(slot.index);c.add(slot.x);c.add(slot.y);out.add(c);}return out;}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;ticks++;
        var mc=Minecraft.getInstance();if(mc.player==null&&originalTheme!=null){JournalPresentationConfig.ENABLED.set(originalTheme);originalTheme=null;}
        if(mc.player==null||mc.level==null||mc.gameMode==null||NativeSupport.property("dir").isBlank())return;
        if(!mc.player.getGameProfile().getName().equals(NativeSupport.property("player")))return;
        try{
            if(pending==null){
                Path file=NativeSupport.root().resolve("request-"+NativeSupport.property("player")+".json");if(!Files.isRegularFile(file))return;
                var r=NativeSupport.read(file);String id=r.get("request_id").getAsString();if(id.equals(completed))return;
                NativeSupport.require(r.get("run_id").getAsString().equals(NativeSupport.property("run_id")),"request run mismatch");
                pending=r;start=ticks;dispatch=-1;stable=0;previous="";openQueued=false;reload=null;geometry=null;
            }
            NativeSupport.require(ticks-start<=600,"normal client action/synchronization timed out");
            String action=pending.get("action").getAsString();
            if(dispatch<0){
                if(geometry==null)geometry=geometry(mc);
                if(!openQueued&&!NativeSupport.snapshot(mc.player.containerMenu).equals(pending.get("pre_snapshot")))return;
                if(action.equals("open_backpack")){
                    if(!openQueued){NativeSupport.require(mc.screen==null,"native backpack use requires world screen");mc.gameMode.useItem(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND);openQueued=true;return;}
                    if(mc.screen==null||!mc.screen.getClass().getName().contains("sophisticatedbackpacks")||!(mc.screen instanceof AbstractContainerScreen<?>))return;
                }else if(action.equals("open_curios")){
                    if(!openQueued){KeyMapping.click(top.theillusivec4.curios.client.KeyRegistry.openCurios.getKey());openQueued=true;return;}
                    if(mc.screen==null||!mc.screen.getClass().getName().startsWith("top.theillusivec4.curios.client.gui.CuriosScreen"))return;
                    NativeSupport.require(mc.player.containerMenu.getClass().getName().equals("top.theillusivec4.curios.common.inventory.container.CuriosContainer"),"native Curios menu required");
                }else if(action.equals("open")){
                    if(mc.screen==null&&!openQueued){KeyMapping.click(mc.options.keyInventory.getKey());openQueued=true;return;}
                    if(!(mc.screen instanceof InventoryScreen))return;
                    NativeSupport.require(mc.player.containerMenu==mc.player.inventoryMenu,"native inventory screen menu differs");
                    NativeSupport.require(mc.gameMode.getPlayerMode()==net.minecraft.world.level.GameType.SURVIVAL,"actual client Survival inventory required");
                }else{
                    NativeSupport.require(mc.screen instanceof AbstractContainerScreen<?> s&&s.getMenu()==mc.player.containerMenu,"actual native container screen required");
                    switch(action){
                        case "click_sequence" -> {
                            for(var step:pending.getAsJsonArray("clicks")){var click=step.getAsJsonObject();mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId,click.get("slot").getAsInt(),click.get("button").getAsInt(),ClickType.valueOf(click.get("type").getAsString()),mc.player);}
                        }
                        case "click" -> mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId,pending.get("slot").getAsInt(),0,ClickType.QUICK_MOVE,mc.player);
                        case "close" -> mc.screen.onClose();
                        case "recipe_fill" -> mc.gameMode.handlePlaceRecipe(mc.player.containerMenu.containerId,mc.level.getRecipeManager().byKey(new ResourceLocation(pending.get("recipe_id").getAsString())).orElseThrow(),false);
                        case "emi_fill" -> {
                            var recipe=EmiApi.getRecipeManager().getRecipe(new ResourceLocation(pending.get("recipe_id").getAsString()));NativeSupport.require(recipe!=null,"EMI recipe missing");
                            var screen=(AbstractContainerScreen<?>)mc.screen;var handler=EmiRecipeFiller.getFirstValidHandler(recipe,screen);
                            NativeSupport.require(handler!=null&&handler.getClass().getName().startsWith("dev.emi."),"default native EMI handler required, actual="+(handler==null?"null":handler.getClass().getName()));
                            NativeSupport.require(EmiRecipeFiller.performFill(recipe,screen,EmiCraftContext.Type.FILL_BUTTON,EmiCraftContext.Destination.NONE,1),"native EMI fill rejected");
                            pending.addProperty("handler",handler.getClass().getName());
                        }
                        case "theme_off" -> {if(originalTheme==null)originalTheme=JournalPresentationConfig.ENABLED.get();JournalPresentationConfig.ENABLED.set(false);}
                        case "theme_restore" -> {NativeSupport.require(originalTheme!=null,"theme baseline missing");JournalPresentationConfig.ENABLED.set(originalTheme);originalTheme=null;}
                        case "reload" -> reload=mc.reloadResourcePacks();
                        case "snapshot" -> {}
                        default -> throw new IllegalStateException("unknown client action "+action);
                    }
                }
                dispatch=ticks;
                JsonObject breadcrumb=new JsonObject();breadcrumb.addProperty("run_id",NativeSupport.property("run_id"));breadcrumb.addProperty("request_id",pending.get("request_id").getAsString());breadcrumb.addProperty("action",action);breadcrumb.addProperty("path","normal client/native handler");
                NativeSupport.atomic(NativeSupport.root().resolve("dispatched-"+NativeSupport.property("player")+".json"),breadcrumb);
                mc.player.connection.sendCommand("nativeinventorybarrier "+NativeSupport.property("run_id")+" "+pending.get("request_id").getAsString());return;
            }
            if(reload!=null&&(!reload.isDone()||mc.getOverlay()!=null))return;if(reload!=null)reload.join();
            Path syncFile=NativeSupport.root().resolve("sync-"+NativeSupport.property("player")+".json");if(!Files.isRegularFile(syncFile))return;
            JsonObject sync=NativeSupport.read(syncFile);if(!sync.get("request_id").equals(pending.get("request_id"))||!sync.get("run_id").getAsString().equals(NativeSupport.property("run_id")))return;
            JsonObject actual=NativeSupport.snapshot(mc.player.containerMenu);if(!actual.equals(sync.get("snapshot"))){stable=0;return;}
            String s=actual.toString();stable=s.equals(previous)?stable+1:1;previous=s;
            if(stable<5||ticks-dispatch<10)return;
            finish("passed","native client dispatch and stable ordinary synchronized snapshot",actual);
        }catch(Exception failure){try{finish("failed",failure.toString(),NativeSupport.snapshot(mc.player.containerMenu));}catch(Exception publish){throw new IllegalStateException("native fixture response publication failed",publish);}}
    }
    private static void finish(String status,String detail,JsonObject snapshot)throws Exception{
        JsonObject result=new JsonObject();result.addProperty("run_id",NativeSupport.property("run_id"));result.add("request_id",pending.get("request_id"));result.addProperty("status",status);result.addProperty("detail",detail);result.add("snapshot",snapshot);result.addProperty("theme_enabled",JournalPresentationConfig.ENABLED.get());
        if(pending.has("handler"))result.add("handler",pending.get("handler"));
        result.add("geometry_before",geometry);result.add("geometry_after",geometry(Minecraft.getInstance()));
        if(status.equals("passed")&&java.util.Set.of("reload","theme_off","theme_restore").contains(pending.get("action").getAsString()))NativeSupport.require(geometry.equals(geometry(Minecraft.getInstance())),"presentation changed native slot geometry");
        var mc=Minecraft.getInstance();result.addProperty("screen",mc.screen==null?"none":mc.screen.getClass().getName());
        NativeSupport.atomic(NativeSupport.root().resolve("response-"+NativeSupport.property("player")+".json"),result);
        completed=pending.get("request_id").getAsString();pending=null;
    }
}
