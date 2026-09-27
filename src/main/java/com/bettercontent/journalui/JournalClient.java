package com.bettercontent.journalui;

import com.bettercontent.downedplayerrevival.client.ClientRevivalState;
import com.bettercontent.downedplayerrevival.client.MendUi;
import com.bettercontent.downedplayerrevival.network.BodyView;
import com.bettercontent.rpgstats.client.cache.ClientCache;
import com.illusivesoulworks.diet.client.screen.DietScreen;
import com.bettercontent.rpgstats.client.cache.ClientStatDef;
import com.bettercontent.rpgstats.client.ui.StatsScreen;
import com.bettercontent.systemicsalience.client.ClientMetabolicState;
import com.bettercontent.systemicsalience.network.MetabolicSyncPacket;
import com.bettercontent.bettercontentfixes.compat.epicfight.StyleScreen;
import com.relyon.configui.client.ConfigurableMainScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.network.BackpackOpenMessage;
import net.p3pp3rf1y.sophisticatedbackpacks.network.SBPPacketHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import top.theillusivec4.curios.api.CuriosApi;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class JournalClient {
    private static final int INK=0xff30483e, MUTED=0xff776c55, PAPER=0xffd5cab1;
    private static final String[] ACTIONS={"STATS","DIET","MEND","STANCES","SCOPE","SORT","QUICK STACK","X","UNDO"};
    private static final int[] WIDTHS={46,42,44,65,72,43,80,20,42};
    private static JournalUi.Scope scope=JournalUi.Scope.INVENTORY;
    private static boolean openingPack;
    private static long suppressInventoryUntil;
    private JournalClient() {}
    private static boolean journal(Screen s){return s instanceof ConfigurableMainScreen;}
    private static boolean backpack(Screen s){return s instanceof BackpackScreen;}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void opening(ScreenEvent.Opening e) {
        if (!(e.getNewScreen() instanceof InventoryScreen) || openingPack) return;
        if(System.currentTimeMillis()<suppressInventoryUntil)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null) return;
        boolean equipped=CuriosApi.getCuriosInventory(mc.player).map(h->h.getStacksHandler("back")
            .map(b->{ItemStack stack=b.getStacks().getStackInSlot(0);return stack.getItem() instanceof BackpackItem;}).orElse(false)).orElse(false);
        if(equipped){
            e.setCanceled(true); openingPack=true;
            SBPPacketHandler.INSTANCE.sendToServer(new BackpackOpenMessage(0,"back","curios"));
        }
    }
    @SubscribeEvent public static void closing(ScreenEvent.Closing e) {
        if(backpack(e.getScreen())) suppressInventoryUntil=System.currentTimeMillis()+750;
    }
    @SubscribeEvent public static void render(ScreenEvent.Render.Post e) {
        Screen s=e.getScreen(); boolean isJournal=journal(s), isPack=backpack(s);
        if(!isJournal&&!isPack)return;
        if(isPack)openingPack=false;
        GuiGraphics g=e.getGuiGraphics(); Minecraft mc=Minecraft.getInstance();
        if(isJournal){
            float sx=s.width/720f, sy=s.height/450f;
            g.pose().pushPose();g.pose().scale(sx,sy,1);
            renderStats(g,mc,505,118,177);
            renderNutrition(g,mc,505,209,177);
            renderBody(g,mc,505,302,177);
            controls(g,mc,53,408,18);
            g.pose().popPose();
        } else {
            int left=8,right=s.width-184;
            g.fill(left,26,left+180,170,0xe5d5cab1);
            g.fill(right,26,right+180,245,0xe5d5cab1);
            g.drawString(mc.font,"FIELD JOURNAL / PACK",left+7,34,INK,false);
            renderStats(g,mc,left+7,53,166);
            g.drawString(mc.font,"NUTRITION",right+7,40,INK,false);
            renderNutrition(g,mc,right+7,56,166);
            g.drawString(mc.font,"BODY / MAIMS",right+7,134,INK,false);
            renderBody(g,mc,right+7,150,166);
            controls(g,mc,8,s.height-22,16);
        }
    }
    private static void renderStats(GuiGraphics g,Minecraft mc,int x,int y,int width){
        var state=ClientCache.INSTANCE.getStats();
        g.drawString(mc.font,"Unspent points: "+state.getUnspent(),x,y,INK,false);
        int i=0;
        for(ClientStatDef def:ClientCache.INSTANCE.getDefs()){
            if(i>=4)break;
            String name=Component.translatable(def.getNameKey()).getString();
            int points=state.getAllocations().getOrDefault(def.getId(),0);
            g.drawString(mc.font,mc.font.plainSubstrByWidth(name,width-30),x,y+14+i*15,MUTED,false);
            g.drawString(mc.font,Integer.toString(points),x+width-23,y+14+i*15,INK,false);
            i++;
        }
        if(i==0)g.drawString(mc.font,"Stats syncing...",x,y+17,MUTED,false);
    }
    private static void renderNutrition(GuiGraphics g,Minecraft mc,int x,int y,int width){
        if(!ClientMetabolicState.isReady()){g.drawString(mc.font,"Nutrition syncing...",x,y,MUTED,false);return;}
        MetabolicSyncPacket state=ClientMetabolicState.snapshot();
        String[] names={"Protein","Grain","Fruit","Fat","Vegetable","Dairy"};
        for(int i=0;i<names.length;i++){
            int row=y+i*11;
            g.drawString(mc.font,names[i],x,row,MUTED,false);
            int barX=x+67;
            g.fill(barX,row+1,barX+width-70,row+8,0xffb0a78e);
            int fill=(int)((width-70)*Math.max(0,Math.min(1,state.nutrient(i))));
            g.fill(barX,row+1,barX+fill,row+8,0xff607963);
        }
    }
    private static void renderBody(GuiGraphics g,Minecraft mc,int x,int y,int width){
        if(mc.player==null)return;
        Optional<BodyView> body=ClientRevivalState.get(mc.player.getUUID());
        if(body.isEmpty()){g.drawString(mc.font,"Body record syncing...",x,y,MUTED,false);return;}
        if(MendUi.entries(body.get()).isEmpty())g.drawString(mc.font,"No maims recorded",x,y,INK,false);
        else {int i=0;for(var entry:MendUi.entries(body.get())){
            if(i++>=3)break;
            g.drawString(mc.font,entry.region()+" / "+entry.type()+" x"+entry.count(),x,y+i*15,INK,false);
        }}
        if(body.get().treatmentActive()) MendUi.progress(g,mc.font,body.get(),x,y+53,width);
    }
    private static void controls(GuiGraphics g,Minecraft mc,int x,int y,int height){
        for(int i=0;i<ACTIONS.length;i++){
            int w=WIDTHS[i];
            g.fill(x,y,x+w,y+height,0xffe9dfc5);
            g.fill(x,y,x+w,y+1,INK);g.fill(x,y+height-1,x+w,y+height,INK);
            String label=i==4?"SCOPE: "+(scope==JournalUi.Scope.INVENTORY?"INV":scope==JournalUi.Scope.BACKPACK?"PACK":"BOTH"):ACTIONS[i];
            g.drawString(mc.font,label,x+4,y+(height-8)/2,INK,false);
            x+=w+5;
        }
    }
    @SubscribeEvent public static void mouse(ScreenEvent.MouseButtonPressed.Pre e){
        if(e.getButton()!=0)return;
        Screen s=e.getScreen();boolean isJournal=journal(s),isPack=backpack(s);
        if(!isJournal&&!isPack)return;
        double mx=e.getMouseX(),my=e.getMouseY();
        if(isJournal){mx*=720d/s.width;my*=450d/s.height;}
        int x=isJournal?53:8,y=isJournal?408:s.height-22,height=isJournal?18:16;
        if(my<y||my>=y+height)return;
        for(int i=0;i<WIDTHS.length;i++){
            if(mx>=x&&mx<x+WIDTHS[i]){
                activate(i);e.setCanceled(true);return;
            }
            x+=WIDTHS[i]+5;
        }
    }
    private static void activate(int action){
        Minecraft mc=Minecraft.getInstance();
        switch(action){
            case 0 -> mc.setScreen(new StatsScreen());
            case 1 -> mc.setScreen(new DietScreen(true));
            case 2 -> com.bettercontent.downedplayerrevival.client.ClientRevivalInput.openOwnBody();
            case 3 -> { if(ModList.get().isLoaded("epicfight")) mc.setScreen(new StyleScreen()); }
            case 4 -> scope=JournalUi.Scope.values()[(scope.ordinal()+1)%3];
            case 5 -> JournalUi.send(JournalUi.Kind.SORT,scope);
            case 6 -> JournalUi.send(JournalUi.Kind.STACK,scope);
            case 7 -> JournalUi.send(JournalUi.Kind.TRASH,scope);
            case 8 -> JournalUi.send(JournalUi.Kind.RESTORE,scope);
        }
    }
}
