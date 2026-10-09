package com.bettercontent.betterjournalinventory;
import net.minecraft.core.registries.BuiltInRegistries;
import com.bettercontent.bettercompatfixes.compat.epicfight.StyleScreen;
import com.bettercontent.bettercompatfixes.compat.epicfight.StyleClientState;
import com.bettercontent.betterdeathsdoor.client.ClientRevivalState;
import com.bettercontent.betterdeathsdoor.client.ClientRevivalInput;
import com.bettercontent.betterdeathsdoor.client.MendUi;
import com.bettercontent.betterdeathsdoor.network.BodyView;
import com.bettercontent.betterrpgprogression.client.cache.ClientCache;
import com.bettercontent.betterrpgprogression.client.cache.ClientStatDef;
import com.bettercontent.betterrpgprogression.client.ui.StatsScreen;
import com.bettercontent.betterrpgprogression.client.ui.AutoAllocationScreen;
import com.bettercontent.betterrpgprogression.common.network.Network;
import com.bettercontent.betterrpgprogression.common.network.packets.C2SApplyStats;
import com.bettercontent.bettersurvivalphysiology.client.ClientMetabolicState;
import com.bettercontent.bettersurvivalphysiology.presentation.AspectIdentity;
import com.bettercontent.bettersurvivalphysiology.presentation.DietBenefits;
import com.bettercontent.bettersurvivalphysiology.metabolism.MetabolicMath;
import dev.emi.emi.config.SidebarSide;
import dev.emi.emi.screen.EmiScreenManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;


import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

/** Read-only character presentation attached to native screens. No menu/storage replacement. */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class JournalClient {
    static final int INK=0xfff4e6c7, MUTED=0xffc4b99e, PAPER=0xff182b26;
    static final int RULE=0xff987750, FIELD=0xff263a30, GREEN=0xcc243b2e;
    private static final ResourceLocation ASPECT_BADGES=new ResourceLocation("better_survival_physiology","textures/gui/aspect_badges.png");
    private static int recordScroll;
    private static boolean collapsedOpen;
    private record Layout(int x,int y,int width,int height,int centerX,int centerWidth,int emiX,int emiWidth) {
        static Layout forScreen(Screen screen) {
            AbstractContainerScreen<?> nativeScreen=(AbstractContainerScreen<?>)screen;
            int left=nativeScreen.getGuiLeft();
            for(var child:screen.children()) if(child instanceof AbstractWidget widget && widget.visible)left=Math.min(left,widget.getX());
            int available=Math.max(0,left-12);
            if(available>=220)return new Layout(6,8,Math.min(300,available),screen.height-16,nativeScreen.getGuiLeft(),nativeScreen.getXSize(),0,0);
            int width=Math.min(300,screen.width-16);
            return new Layout(8,32,width,Math.max(1,screen.height-40),nativeScreen.getGuiLeft(),nativeScreen.getXSize(),0,0);
        }
        int contentX(){return x+12;}
        int innerWidth(){return width-24;}
        int columnWidth(){return (innerWidth()-10)/2;}
        int secondX(){return contentX()+columnWidth()+10;}
    }
    private JournalClient(){}
    static boolean owned(Screen s){return s instanceof AbstractContainerScreen<?> && JournalPresentationConfig.ENABLED.get();}
    static boolean compact(Screen s){return owned(s) && Layout.forScreen(s).x()==8;}
    static boolean showRecord(Screen s){return owned(s) && (!compact(s)||collapsedOpen);}
    public static boolean managesBodyPanel(Screen s){return owned(s);}
    public static java.awt.Rectangle panelBounds(Screen s){
        if(!owned(s))return new java.awt.Rectangle();
        Layout l=Layout.forScreen(s);return showRecord(s)?new java.awt.Rectangle(l.x(),l.y(),l.width(),l.height()):new java.awt.Rectangle(8,8,80,20);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void init(ScreenEvent.Init.Post event){
        ClientRevivalInput.setJournalPanelHost(JournalClient::managesBodyPanel);
        com.bettercontent.betterrpgprogression.client.ui.InventoryStatsOverlay.setJournalPanelHost(JournalClient::managesBodyPanel);
        if(!owned(event.getScreen()))return;
        collapsedOpen=false;recordScroll=0;ClientRevivalInput.openOwnBody();
        if(compact(event.getScreen()) && tabSafe(event.getScreen()))event.addListener(net.minecraft.client.gui.components.Button.builder(Component.literal("RECORD"),b->collapsedOpen=!collapsedOpen).bounds(8,8,80,20).build());
    }
    private static boolean tabSafe(Screen s){
        var c=(AbstractContainerScreen<?>)s;var r=new java.awt.Rectangle(8,8,80,20);
        if(r.intersects(new java.awt.Rectangle(c.getGuiLeft(),c.getGuiTop(),c.getXSize(),c.getYSize())))return false;
        for(var child:s.children())if(child instanceof AbstractWidget w && w.visible && r.intersects(new java.awt.Rectangle(w.getX(),w.getY(),w.getWidth(),w.getHeight())))return false;
        return true;
    }
    @SubscribeEvent public static void background(ScreenEvent.BackgroundRendered event){
        if(!owned(event.getScreen()))return;
        var screen=(AbstractContainerScreen<?>)event.getScreen();var g=event.getGuiGraphics();
        // Exterior lines only: native interface, slots and controls draw above them.
        int x=screen.getGuiLeft(),y=screen.getGuiTop(),w=screen.getXSize(),h=screen.getYSize();
        g.fill(x-2,y-2,x+w+2,y,RULE);g.fill(x-2,y+h,x+w+2,y+h+2,RULE);
        g.fill(x-2,y,x,y+h,RULE);g.fill(x+w,y,x+w+2,y+h,RULE);
        if(showRecord(screen) && !compact(screen))drawRecord(g,screen,event.getGuiGraphics(),0,0,false);
    }
    private static void drawRecord(GuiGraphics g,Screen screen,GuiGraphics ignored,int mx,int my,boolean input){
        Layout l=Layout.forScreen(screen);var mc=Minecraft.getInstance();
        panel(g,l.x(),l.y(),l.width(),l.height());
        g.enableScissor(l.x()+3,l.y()+3,l.x()+l.width()-3,l.y()+l.height()-3);
        g.pose().pushPose();g.pose().translate(0,-recordScroll,0);
        renderJournalContent(g,mc,l);
        for(Action action:actions(l))drawAction(g,mc,action);
        g.pose().popPose();g.disableScissor();
    }
    @SubscribeEvent public static void render(ScreenEvent.Render.Post event){
        if(showRecord(event.getScreen()))renderNutritionTooltip(event.getGuiGraphics(),Minecraft.getInstance(),Layout.forScreen(event.getScreen()),event.getMouseX(),event.getMouseY());
    }
    public static void renderCollapsedPanel(Screen screen,GuiGraphics graphics){
        if(showRecord(screen)&&compact(screen))drawRecord(graphics,screen,graphics,0,0,false);
    }
    @SubscribeEvent public static void closing(ScreenEvent.Closing event){
        if(!owned(event.getScreen()))return;
        var player=Minecraft.getInstance().player;
        if(player!=null)com.bettercontent.betterdeathsdoor.network.RevivalNetwork.CHANNEL.sendToServer(new com.bettercontent.betterdeathsdoor.network.BodyActionPacket(player.getUUID(),com.bettercontent.betterdeathsdoor.network.BodyActionPacket.CLOSE));
    }
    private record Action(String label,int x,int y,int width,int height,Runnable run){
        boolean contains(double mx,double my){return mx>=x&&mx<x+width&&my>=y&&my<y+height;}
    }
    private static List<Action> actions(Layout l){
        int w=(l.innerWidth()-12)/2;
        return List.of(
            new Action("STATS",l.contentX()+4,l.y()+116,w,18,()->Minecraft.getInstance().setScreen(new StatsScreen(Minecraft.getInstance().screen))),
            new Action("PLAN",l.contentX()+8+w,l.y()+116,w,18,()->Minecraft.getInstance().setScreen(new AutoAllocationScreen(Minecraft.getInstance().screen))),
            new Action("STANCES",l.contentX()+l.innerWidth()-79,l.y()+141,75,18,()->{if(ModList.get().isLoaded("epicfight"))Minecraft.getInstance().setScreen(new StyleScreen(Minecraft.getInstance().screen));}),
            new Action("MEND",l.secondX(),l.y()+modelTop(l)+63,Math.min(92,l.columnWidth()),18,()->{var p=Minecraft.getInstance().player;if(p!=null)ClientRevivalState.get(p.getUUID()).ifPresent(MendUi::toggle);})
        );
    }
    private static void drawAction(GuiGraphics g,Minecraft mc,Action a){g.fill(a.x(),a.y(),a.x()+a.width(),a.y()+a.height(),RULE);g.fill(a.x()+1,a.y()+1,a.x()+a.width()-1,a.y()+a.height()-1,FIELD);g.drawString(mc.font,a.label(),a.x()+4,a.y()+5,INK,false);}
    @SubscribeEvent public static void click(ScreenEvent.MouseButtonPressed.Pre e){
        if(!showRecord(e.getScreen()) || !panelBounds(e.getScreen()).contains(e.getMouseX(),e.getMouseY()))return;
        Layout l=Layout.forScreen(e.getScreen());double y=e.getMouseY()+recordScroll;
        for(Action a:actions(l))if(a.contains(e.getMouseX(),y)){a.run().run();e.setCanceled(true);return;}
        if(compact(e.getScreen()) && panelBounds(e.getScreen()).contains(e.getMouseX(),e.getMouseY()))e.setCanceled(true);
    }
    @SubscribeEvent public static void scroll(ScreenEvent.MouseScrolled.Pre e){
        if(!showRecord(e.getScreen())||!panelBounds(e.getScreen()).contains(e.getMouseX(),e.getMouseY()))return;
        Layout l=Layout.forScreen(e.getScreen());int max=Math.max(0,recordContentHeight(Minecraft.getInstance(),l)-l.height());
        recordScroll=Math.max(0,Math.min(max,recordScroll-(int)Math.signum(e.getScrollDelta())*28));e.setCanceled(true);
    }
    @SubscribeEvent public static void key(ScreenEvent.KeyPressed.Pre e){
        if(!owned(e.getScreen()))return;
        if(compact(e.getScreen()) && e.getKeyCode()==GLFW.GLFW_KEY_J && Screen.hasControlDown() && !(e.getScreen().getFocused() instanceof EditBox) && !(ModList.get().isLoaded("emi") && dev.emi.emi.api.EmiApi.isSearchFocused())){collapsedOpen=!collapsedOpen;e.setCanceled(true);return;}
        if(collapsedOpen&&e.getKeyCode()==GLFW.GLFW_KEY_ESCAPE){collapsedOpen=false;e.setCanceled(true);}
    }
    private static void panel(GuiGraphics g,int x,int y,int w,int h){g.fill(x,y,x+w,y+h,PAPER);g.fill(x,y,x+w,y+2,RULE);g.fill(x,y+h-2,x+w,y+h,RULE);g.fill(x,y,x+2,y+h,RULE);g.fill(x+w-2,y,x+w,y+h,RULE);}
    private static void divider(GuiGraphics g, Layout l, int y) { g.fill(l.contentX(), y, l.x() + l.width() - 12, y + 1, RULE); }
    private static void renderJournal(GuiGraphics g, Minecraft mc, Layout l, boolean ignored) {
        if (mc.screen != null && compact(mc.screen)) {
            int max = Math.max(0, recordContentHeight(mc, l) - l.height());
            recordScroll = Math.max(0, Math.min(recordScroll, max));
            g.enableScissor(l.x() + 3, l.y() + 3, l.x() + l.width() - 3, l.y() + l.height() - 3);
            g.pose().pushPose();
            g.pose().translate(0, -recordScroll, 0);
            renderJournalContent(g, mc, l);
            g.pose().popPose();
            g.disableScissor();
        } else renderJournalContent(g, mc, l);
    }
    private static void renderJournalContent(GuiGraphics g, Minecraft mc, Layout l) {
        int x = l.contentX();
        g.drawString(mc.font, "RECORD", x, l.y() + 9, INK, false);
        divider(g, l, l.y() + 25);
        g.fill(x, l.y() + 30, x + l.innerWidth(), l.y() + 136, FIELD);
        g.drawString(mc.font, "ATTRIBUTES", x + 4, l.y() + 34, INK, false);
        var stats = ClientCache.INSTANCE.getStats();
        g.drawString(mc.font, "Points " + stats.getUnspent() + " / Peak " + stats.getLifePeak(), x + 4, l.y() + 47, MUTED, false);
        renderStats(g, mc, l);
        g.fill(x, l.y() + 140, x + l.innerWidth(), l.y() + 161, FIELD);
        String stance = StyleClientState.snapshot().selected();
        String stanceName = StyleClientState.snapshot().rows().stream()
            .filter(row -> row.id().equals(stance)).map(row -> row.name()).findFirst().orElse("Default");
        g.drawString(mc.font, "STANCE", x + 4, l.y() + 146, INK, false);
        g.drawString(mc.font, mc.font.plainSubstrByWidth(stanceName, l.innerWidth() - 100), x + 55, l.y() + 146, MUTED, false);
        divider(g, l, l.y() + 167);
        g.drawString(mc.font, "NUTRITION", x, l.y() + 175, INK, false);
        renderNutrition(g, mc, l);
        renderRecordModel(g, mc, l);
    }
    private static int recordContentHeight(Minecraft mc, Layout l) {
        return modelTop(l) + modelHeight(l) + 12;
    }
    private static int modelTop(Layout l) { return 198 + AspectIdentity.values().length * nutritionRowHeight(l); }
    private static int modelHeight(Layout l) { return Math.max(110, Math.min(350, l.height() - modelTop(l) - 12)); }
    private static void renderRecordModel(GuiGraphics g, Minecraft mc, Layout l) {
        if (mc.player == null) return;
        int top = l.y() + modelTop(l), height = modelHeight(l);
        divider(g, l, top - 6);
        g.drawString(mc.font, "ADVENTURER", l.contentX(), top + 3, INK, false);
        int centerX = l.contentX() + l.columnWidth() / 2;
        int scale = Math.max(22, Math.min(100, (height - 26) / 2));
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, centerX, top + height - 5, scale,
            0, 0, mc.player);
        int healthX = l.secondX();
        g.drawString(mc.font, "HEALTH", healthX, top + 4, INK, false);
        renderBody(g, mc, healthX, top + 25, l.columnWidth());
    }
    private static int nutritionRowHeight(Layout l) {
        return Math.max(14, Math.min(20, (l.height() - 198) / AspectIdentity.values().length));
    }
    private static void renderStats(GuiGraphics g, Minecraft mc, Layout l) {
        var stats = ClientCache.INSTANCE.getStats();
        var defs = ClientCache.INSTANCE.getDefs();
        for (int i = 0; i < Math.min(8, defs.size()); i++) {
            var def = defs.get(i);
            int col = i % 2, row = i / 2;
            int x = l.contentX() + 5 + col * (l.innerWidth() / 2), y = l.y() + 63 + row * 13;
            String name = Component.translatable(def.getNameKey()).getString();
            int points = stats.getAllocations().getOrDefault(def.getId(), 0);
            int color = readableBadgeColor(def.getColor());
            int halfWidth = l.innerWidth() / 2;
            g.fill(x, y + 2, x + 5, y + 8, color);
            g.drawString(mc.font, name, x + 9, y + 1, INK, false);
            String value = Integer.toString(points);
            g.drawString(mc.font, value, x + halfWidth - 8 - mc.font.width(value), y + 1, INK, false);
        }
        if (defs.isEmpty()) g.drawString(mc.font, "Attributes syncing...", l.contentX() + 5, l.y() + 63, MUTED, false);
    }
    private static int readableBadgeColor(int rgb) {
        int red = (rgb >>> 16) & 255, green = (rgb >>> 8) & 255, blue = rgb & 255;
        double brightness = red * .2126 + green * .7152 + blue * .0722;
        if (brightness < 185) {
            double blend = (185 - brightness) / (255 - brightness);
            red += (int) Math.round((255 - red) * blend);
            green += (int) Math.round((255 - green) * blend);
            blue += (int) Math.round((255 - blue) * blend);
        }
        return 0xff000000 | red << 16 | green << 8 | blue;
    }
    private static void renderEquipment(GuiGraphics g, Minecraft mc, int x, int width) {
        if (mc.player == null) return;
        String[] names = {"Head", "Chest", "Legs", "Feet", "Offhand"};
        for (int i = 0; i < names.length; i++) {
            ItemStack stack = i == 4 ? mc.player.getInventory().offhand.get(0) : mc.player.getInventory().armor.get(3 - i);
            int y = 153 + i * 16;
            g.fill(x, y - 1, x + 17, y + 15, FIELD);
            if (!stack.isEmpty()) g.renderItem(stack, x, y - 1);
            String label = stack.isEmpty() ? names[i] + " · empty" : stack.getHoverName().getString();
            g.drawString(mc.font, mc.font.plainSubstrByWidth(label, width - 24), x + 21, y + 3, stack.isEmpty() ? MUTED : INK, false);
        }
    }
    private static void renderBody(GuiGraphics g, Minecraft mc, int x, int y, int width) {
        if (mc.player == null) return;
        Optional<BodyView> current = ClientRevivalState.get(mc.player.getUUID());
        if (current.isEmpty()) { g.drawString(mc.font, "Body syncing...", x, y, MUTED, false); return; }
        BodyView body = current.get();
        int maims = body.regions().stream().mapToInt(BodyView.RegionView::total).sum();
        g.drawString(mc.font, maims + (maims == 1 ? " maim" : " maims"), x, y,
            maims > 0 ? 0xffed957e : INK, false);
        String estimate = maims == 0 ? "No mend needed" : "Mend ~" + Math.round(body.treatmentSeconds() * maims) + "s";
        g.drawString(mc.font, estimate, x, y + 14, MUTED, false);
    }
    private static void renderNutrition(GuiGraphics g, Minecraft mc, Layout l) {
        if (!ClientMetabolicState.isReady()) { g.drawString(mc.font, "Diet syncing...", l.contentX(), l.y() + 190, MUTED, false); return; }
        var state = ClientMetabolicState.snapshot();
        int rowHeight = nutritionRowHeight(l);
        int x = l.contentX(), width = l.innerWidth();
        for (var aspect : AspectIdentity.values()) {
            int y = l.y() + 190 + aspect.icon * rowHeight;
            int fillColor = 0xff000000 | aspect.color;
            g.fill(x, y, x + width, y + rowHeight - 1, FIELD);
            g.fill(x, y, x + 2, y + rowHeight - 1, fillColor);
            g.blit(ASPECT_BADGES, x + 4, y + Math.max(1, (rowHeight - 16) / 2), aspect.icon * 18 + 1, 1, 16, 16, 144, 18);
            float value = DietBenefits.value(state, aspect);
            g.drawString(mc.font, aspect.displayName, x + 23, y + (rowHeight - 8) / 2, INK, false);
            int barX = x + 91, barY = y + (rowHeight - 4) / 2, barWidth = width - 99;
            g.fill(barX, barY, barX + barWidth, barY + 4, 0xffd0bd94);
            g.fill(barX, barY, barX + Math.round(barWidth * Math.max(0, Math.min(1, value))), barY + 4,
                fillColor);
            for (float threshold : nutritionThresholds(aspect)) {
                int marker = barX + Math.round(barWidth * threshold);
                g.fill(marker - 1, barY - 3, marker + 2, barY + 7, RULE);
                g.fill(marker, barY - 2, marker + 1, barY + 6, value >= threshold ? INK : FIELD);
            }
        }
    }
    private static float[] nutritionThresholds(AspectIdentity aspect) { return new float[]{.20f, .40f, .60f, .80f}; }
    private static void renderNutritionTooltip(GuiGraphics g, Minecraft mc, Layout l, int mouseX, int mouseY) {
        if (!ClientMetabolicState.isReady()) return;
        var state = ClientMetabolicState.snapshot();
        int rowHeight = nutritionRowHeight(l);
        for (var aspect : AspectIdentity.values()) {
            int y = l.y() + 190 + aspect.icon * rowHeight - recordScroll;
            int barX = l.contentX() + 91, barWidth = l.innerWidth() - 99;
            if (mouseY < y || mouseY >= y + rowHeight - 1 || mouseX < l.contentX() || mouseX >= l.x() + l.width() - 12) continue;
            if (compact(mc.screen) && (mouseY < l.y() + 3 || mouseY >= l.y() + l.height() - 3)) return;
            float[] thresholds = nutritionThresholds(aspect);
            for (int i = 0; i < thresholds.length; i++) {
                float threshold = thresholds[i];
                int marker = barX + Math.round(barWidth * threshold);
                if (Math.abs(mouseX - marker) > 4) continue;
                String effect = DietBenefits.guide(aspect, state).get(i).effect();
                g.renderComponentTooltip(mc.font, List.of(Component.literal(aspect.displayName + " / " + Math.round(threshold * 100) + "%"),
                    Component.literal(effect)), mouseX, mouseY);
                return;
            }
            g.renderComponentTooltip(mc.font, List.of(Component.literal(aspect.displayName + " / " + Math.round(DietBenefits.value(state, aspect) * 100) + "%"),
                Component.literal(DietBenefits.current(aspect, state))), mouseX, mouseY);
            return;
        }
    }
    static boolean scrollNutrition(Screen screen, double mouseX, double mouseY, double delta) {
        Layout l = Layout.forScreen(screen);
        if (!showRecord(screen) || mouseX < l.x() || mouseX >= l.x() + l.width() || mouseY >= l.y() + l.height()) return false;
        if (compact(screen)) {
            recordScroll = Math.max(0, recordScroll - (int) Math.signum(delta) * 28);
            return true;
        }
        return false;
    }

}
