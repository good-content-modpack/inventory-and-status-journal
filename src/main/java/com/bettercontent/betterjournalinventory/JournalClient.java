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
import com.bettercontent.bettersurvivalphysiology.presentation.DietPresentation;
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
    static final int INK=JournalPalette.TEXT, MUTED=JournalPalette.MUTED_TEXT, PAPER=JournalPalette.BACKGROUND;
    static final int RULE=JournalPalette.BORDER, FIELD=JournalPalette.SURFACE, GREEN=JournalPalette.BUTTON_OVERLAY;
    private static final ResourceLocation ASPECT_BADGES=new ResourceLocation("better_survival_physiology","textures/gui/aspect_badges.png");
    private static int recordScroll;
    private static java.util.UUID recordSubject;
    private static final ThreadLocal<PresentationFrame> FRAME = new ThreadLocal<>();
    private static Screen warnedScreen;
    private static String warnedSize;
    private static final class PresentationFrame {
        final Screen screen; final JournalPanelFrame panels = new JournalPanelFrame();
        final List<TruncatedLabel> labels = new ArrayList<>();
        JournalEffects.View effects;
        boolean effectsDrawn;
        List<net.minecraft.util.FormattedCharSequence> injuries;
        PresentationFrame(Screen screen) { this.screen = screen; }
    }
    private record TruncatedLabel(String text, int x, int y, int width) {}
    private static void narrowText(GuiGraphics graphics, Minecraft mc, String text, int x, int y, int width, int color) {
        boolean truncated=mc.font.width(text)>width;
        String shown=truncated ? mc.font.plainSubstrByWidth(text,Math.max(0,width-mc.font.width("…")))+"…" : text;
        graphics.drawString(mc.font,shown,x,y,color,false);
        var frame=FRAME.get(); if(truncated && frame!=null) frame.labels.add(new TruncatedLabel(text,x,y-recordScroll,width));
    }
    public static void withPresentationFrame(Screen screen, Runnable render) {
        var previous = FRAME.get(); FRAME.set(new PresentationFrame(screen));
        try { render.run(); } finally { if (previous == null) FRAME.remove(); else FRAME.set(previous); }
    }
    private static JournalPanelLayout snapshot(Screen screen) {
        var frame = FRAME.get();
        return frame != null && frame.screen == screen ? frame.panels.snapshot(() -> computeSnapshot(screen)) : computeSnapshot(screen);
    }
    private static JournalPanelLayout computeSnapshot(Screen screen) {
        var nativeScreen = (AbstractContainerScreen<?>)screen;
        int left = nativeScreen.getGuiLeft(), right = left + nativeScreen.getXSize(), bottom = nativeScreen.getGuiTop() + nativeScreen.getYSize();
        if (screen instanceof net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener recipe && recipe.getRecipeBookComponent().isVisible()) {
            var book=(com.bettercontent.betterjournalinventory.mixin.NativeRecipeBookVisibilityAccess)recipe.getRecipeBookComponent();
            // Native book origin is independent of Curios' main frame. Include protruding category tabs.
            left=Math.min(left,(book.journal$width()-147)/2-book.journal$xOffset()-30);
        }
        if (screen.getClass().getName().startsWith("top.theillusivec4.curios.client.gui.CuriosScreen")) left = Math.min(left, NativeScreenBounds.curiosDecorationLeft(nativeScreen));
        return JournalPanelLayout.fit(screen.width, screen.height, left, right, bottom);
    }
    static JournalEffects.View effects(Screen screen) {
        var frame = FRAME.get();
        if (frame != null && frame.screen == screen) {
            if (frame.effects == null) frame.effects = JournalEffects.snapshot(screen, snapshot(screen));
            return frame.effects;
        }
        return JournalEffects.snapshot(screen, snapshot(screen));
    }
    private record Layout(int x,int y,int width,int height,int centerX,int centerWidth,int emiX,int emiWidth) {
        static Layout forScreen(Screen screen) {
            var panels = snapshot(screen); var record = panels.record(); var emi = panels.emi();
            int left = record.right() + 8, right = emi.x() - 8;
            return new Layout(record.x(), record.y(), record.width(), record.height(), left, right-left, emi.x(), emi.width());
        }
        int contentX(){return x+12;}
        int innerWidth(){return width-24;}
        boolean narrow(){return width < 260;}
        int columnWidth(){return narrow() ? innerWidth() : (innerWidth()-10)/2;}
        int secondX(){return narrow() ? contentX() : contentX()+columnWidth()+10;}
    }
    private JournalClient(){}
    public static boolean owned(Screen s){return s instanceof AbstractContainerScreen<?>
        && (s instanceof InventoryScreen || s.getClass().getName().startsWith("top.theillusivec4.curios.client.gui.CuriosScreen"));}
    static boolean showRecord(Screen s){return owned(s) && snapshot(s).supported();}
    static boolean showEmi(Screen s){return showRecord(s);}
    static int panelTop(Screen s){return Layout.forScreen(s).y();}
    static int panelHeight(Screen s){return Layout.forScreen(s).height();}
    static int centerWidth(Screen s){return Layout.forScreen(s).centerWidth();}
    static int emiPanelX(Screen s){return Layout.forScreen(s).emiX();}
    static int emiPanelWidth(Screen s){return Layout.forScreen(s).emiWidth();}
    static int emiContentWidth(Screen s){return Math.max(18,(emiPanelWidth(s)-24)/18*18);}
    static int emiContentX(Screen s){return emiPanelX(s)+(emiPanelWidth(s)-emiContentWidth(s))/2;}
    static int emiRightInset(Screen s){return showEmi(s)?Math.max(0,s.width-emiContentX(s)-emiContentWidth(s)):s.width;}
    public static boolean managesBodyPanel(Screen s){return owned(s);}
    public static java.awt.Rectangle panelBounds(Screen s){
        if(!owned(s))return new java.awt.Rectangle();
        Layout l=Layout.forScreen(s);return showRecord(s)?new java.awt.Rectangle(l.x(),l.y(),l.width(),l.height()):new java.awt.Rectangle();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void suppressNativeInventoryEffects(ScreenEvent.RenderInventoryMobEffects event){
        // Journal owns personal-inventory effects presentation, including compact icons/tooltips.
        // Do not touch active effects, HUD icons, or separate backpack/foreign screens.
        if(owned(event.getScreen()))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void suppressNativeBookButton(ScreenEvent.Init.Post event){
        NativeCuriosRecipeBook.suppressNativeButton(event.getScreen());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void init(ScreenEvent.Init.Post event){
        ClientRevivalInput.setJournalPanelHost(JournalClient::managesBodyPanel);
        com.bettercontent.betterrpgprogression.client.ui.InventoryStatsOverlay.setJournalPanelHost(JournalClient::managesBodyPanel);
        if(!owned(event.getScreen()))return;
        recordScroll=0;
        recordSubject=null;
        JournalEffects.clear();
        MendUi.clear();
        var player = Minecraft.getInstance().player;
        if (player != null) MendUi.observe(ClientRevivalState.get(player.getUUID()).orElse(null));
        ClientRevivalInput.openOwnBody();
    }
    private static void warnFit(Screen screen) {
        var layout = snapshot(screen); String size = screen.width + "x" + screen.height;
        if (layout.supported()) { if (warnedScreen == screen) { warnedScreen = null; warnedSize = null; } return; }
        if (warnedScreen == screen && size.equals(warnedSize)) return;
        warnedScreen = screen; warnedSize = size;
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Component.literal("Journal panels need GUI space of at least " + layout.minimumWidth() + "x" + layout.minimumHeight() + "; current " + size + ". Native inventory remains unchanged."), false);
    }
    @SubscribeEvent public static void background(ScreenEvent.BackgroundRendered event){
        if(!owned(event.getScreen()))return;
        var screen=(AbstractContainerScreen<?>)event.getScreen();var g=event.getGuiGraphics();
        // Exterior lines only: native interface, slots and controls draw above them.
        int x=screen.getGuiLeft(),y=screen.getGuiTop(),w=screen.getXSize(),h=screen.getYSize();
        g.fill(x-2,y-2,x+w+2,y,RULE);g.fill(x-2,y+h,x+w+2,y+h+2,RULE);
        g.fill(x-2,y,x,y+h,RULE);g.fill(x+w,y,x+w+2,y+h,RULE);
        // Essential panels are rendered in the container foreground, not this optional background event.
    }
    private static void drawRecord(GuiGraphics g,Screen screen,GuiGraphics ignored,int mx,int my,boolean input){
        Layout l=Layout.forScreen(screen);var mc=Minecraft.getInstance();
        var subject = mc.player == null ? null : mc.player.getUUID();
        if (!java.util.Objects.equals(recordSubject, subject)) { recordScroll = 0; recordSubject = subject; }
        panel(g,l.x(),l.y(),l.width(),l.height());
        g.enableScissor(l.x()+3,l.y()+3,l.x()+l.width()-3,l.y()+l.height()-3);
        recordScroll = Math.min(recordScroll, Math.max(0, recordContentHeight(mc,l)-l.height()));
        g.pose().pushPose();
        try {
            g.pose().translate(0,-recordScroll,0);
            if (l.narrow()) renderNarrowRecord(g,mc,l); else renderJournalContent(g,mc,l);
            for(Action action:actions(l))drawAction(g,mc,action);
        } finally { g.pose().popPose(); g.disableScissor(); }
    }
    @SubscribeEvent public static void render(ScreenEvent.Render.Post event){
        // Modal book branches may bypass AbstractContainerScreen.render; the frame marker prevents double drawing.
        var presentationFrame=FRAME.get();
        boolean modalFallback=presentationFrame!=null && presentationFrame.screen==event.getScreen() && !presentationFrame.panels.drawn();
        renderPersistentPanels(event.getScreen(), event.getGuiGraphics());
        renderUnsupportedNotice(event.getScreen(), event.getGuiGraphics(), event.getMouseX(), event.getMouseY());
        if(modalFallback && showEmi(event.getScreen()) && ModList.get().isLoaded("emi")) EmiJournalBounds.renderModal(event.getGuiGraphics(),event.getMouseX(),event.getMouseY(),event.getPartialTick());
        if(showEmi(event.getScreen()) && ModList.get().isLoaded("emi"))renderEmiNavigation(event.getGuiGraphics(),Minecraft.getInstance(),event.getScreen());
        if(showRecord(event.getScreen())) {
            var layout=Layout.forScreen(event.getScreen());
            renderNutritionTooltip(event.getGuiGraphics(),Minecraft.getInstance(),layout,event.getMouseX(),event.getMouseY());
            if (panelBounds(event.getScreen()).contains(event.getMouseX(), event.getMouseY()))
                for (Action action : actions(layout))
                    if (!action.explanation().isBlank() && action.contains(event.getMouseX(), event.getMouseY() + recordScroll))
                        event.getGuiGraphics().renderTooltip(Minecraft.getInstance().font,
                            Component.literal(action.explanation()), event.getMouseX(), event.getMouseY());
            var frame=FRAME.get();
            int contentY=event.getMouseY()+recordScroll-layout.y();
            boolean nutritionHover=layout.narrow() && contentY>=RecordGeometry.nutritionTop(true) && contentY<RecordGeometry.nutritionTop(true)+nutritionCount(Minecraft.getInstance())*34;
            if(frame!=null && !nutritionHover && panelBounds(event.getScreen()).contains(event.getMouseX(),event.getMouseY())) for(var label:frame.labels) {
                if(event.getMouseX()>=label.x() && event.getMouseX()<label.x()+label.width() && event.getMouseY()>=label.y() && event.getMouseY()<label.y()+10) {
                    event.getGuiGraphics().renderTooltip(Minecraft.getInstance().font,Component.literal(label.text()),event.getMouseX(),event.getMouseY());
                    break;
                }
            }
        }
        if (owned(event.getScreen()) && snapshot(event.getScreen()).supported()) {
            var nativeScreen = (AbstractContainerScreen<?>)event.getScreen();
            if (nativeScreen.getMenu().getCarried().isEmpty())
                JournalEffects.tooltip(event.getGuiGraphics(), effects(event.getScreen()), event.getMouseX(), event.getMouseY());
        }
    }
    private static void renderUnsupportedNotice(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (!owned(screen)) return;
        var layout = snapshot(screen);
        if (layout.supported()) return;
        var font = Minecraft.getInstance().font;
        String message = screen.getTitle().getString() + " (" + screen.getClass().getSimpleName()
            + "): Journal panels require GUI " + layout.minimumWidth() + "x" + layout.minimumHeight()
            + "; current " + screen.width + "x" + screen.height + ". Native inventory remains available.";
        var effectView = effects(screen);
        if (!effectView.effects().isEmpty()) message += " Effects: hover this notice for details.";
        int width = Math.max(1, screen.width - 32);
        var lines = font.split(Component.literal(message), width - 12);
        int height = lines.size() * font.lineHeight + 12;
        graphics.pose().pushPose();
        try {
            // Foreground diagnostic, not chat hidden beneath the native menu.
            graphics.pose().translate(0, 0, 600);
            panel(graphics, 16, 8, width, height);
            for (int i = 0; i < lines.size(); i++)
                graphics.drawString(font, lines.get(i), 22, 14 + i * font.lineHeight, INK, false);
            if (mouseX >= 16 && mouseX < 16 + width && mouseY >= 8 && mouseY < 8 + height
                    && ((AbstractContainerScreen<?>)screen).getMenu().getCarried().isEmpty())
                JournalEffects.tooltipAll(graphics, effectView, mouseX, mouseY);
        } finally { graphics.pose().popPose(); }
    }
    public static void renderPersistentPanels(Screen screen,GuiGraphics graphics){
        if (!owned(screen)) return;
        warnFit(screen);
        var frame = FRAME.get();
        if (frame == null || frame.screen != screen || !frame.effectsDrawn) {
            JournalEffects.draw(graphics, screen, effects(screen));
            if (frame != null && frame.screen == screen) frame.effectsDrawn = true;
        }
        if (!showRecord(screen)) return;
        if (frame != null && frame.screen == screen && frame.panels.drawn()) return;
        drawRecord(graphics,screen,graphics,0,0,false); drawEmiPanel(graphics,screen);
        if (frame != null && frame.screen == screen) frame.panels.markDrawn();
    }
    @SubscribeEvent public static void closing(ScreenEvent.Closing event){
        if(warnedScreen==event.getScreen()){warnedScreen=null;warnedSize=null;}
        if(!owned(event.getScreen()))return;
        JournalEffects.clear();
        MendUi.clear();
        var player=Minecraft.getInstance().player;
        if(player!=null)com.bettercontent.betterdeathsdoor.network.RevivalNetwork.CHANNEL.sendToServer(new com.bettercontent.betterdeathsdoor.network.BodyActionPacket(player.getUUID(),com.bettercontent.betterdeathsdoor.network.BodyActionPacket.CLOSE));
    }
    private record Action(String label,int x,int y,int width,int height,Runnable run,
                          boolean enabled,String explanation){
        Action(String label,int x,int y,int width,int height,Runnable run) {
            this(label,x,y,width,height,run,true,"");
        }
        boolean contains(double mx,double my){return mx>=x&&mx<x+width&&my>=y&&my<y+height;}
    }
    private static Action mendAction(int x, int y, int width) {
        var player = Minecraft.getInstance().player;
        BodyView body = player == null ? null : ClientRevivalState.get(player.getUUID()).orElse(null);
        var view = MendUi.presentation(body);
        return new Action(view.action(), x, y, width, 18, () -> {
            var currentPlayer = Minecraft.getInstance().player;
            if (currentPlayer != null) ClientRevivalState.get(currentPlayer.getUUID()).ifPresent(MendUi::toggle);
        }, view.enabled(), view.detail() + " / " + view.status());
    }
    private static List<Action> actions(Layout l){
        int w=(l.innerWidth()-12)/2;
        if (l.narrow()) return List.of(
            new Action("STATS",l.contentX(),l.y()+RecordGeometry.afterHeader(208),l.innerWidth(),18,()->Minecraft.getInstance().setScreen(new StatsScreen(Minecraft.getInstance().screen))),
            new Action("PLAN",l.contentX(),l.y()+RecordGeometry.afterHeader(232),l.innerWidth(),18,()->Minecraft.getInstance().setScreen(new AutoAllocationScreen(Minecraft.getInstance().screen))),
            new Action("STANCES",l.contentX(),l.y()+RecordGeometry.afterHeader(256),l.innerWidth(),18,()->{if(ModList.get().isLoaded("epicfight"))Minecraft.getInstance().setScreen(new StyleScreen(Minecraft.getInstance().screen));}),
            mendAction(l.contentX(),l.y()+healthTop(l)+63,l.innerWidth())
        );
        return List.of(
            new Action("STATS",l.contentX()+4,l.y()+RecordGeometry.afterHeader(116),w,18,()->Minecraft.getInstance().setScreen(new StatsScreen(Minecraft.getInstance().screen))),
            new Action("PLAN",l.contentX()+8+w,l.y()+RecordGeometry.afterHeader(116),w,18,()->Minecraft.getInstance().setScreen(new AutoAllocationScreen(Minecraft.getInstance().screen))),
            new Action("STANCES",l.contentX()+l.innerWidth()-79,l.y()+RecordGeometry.afterHeader(141),75,18,()->{if(ModList.get().isLoaded("epicfight"))Minecraft.getInstance().setScreen(new StyleScreen(Minecraft.getInstance().screen));}),
            mendAction(l.secondX(),l.y()+modelTop(l)+63,Math.min(92,l.columnWidth()))
        );
    }
    private static void drawAction(GuiGraphics g, Minecraft mc, Action a) {
        g.fill(a.x(), a.y(), a.x() + a.width(), a.y() + a.height(), a.enabled() ? GREEN : FIELD);
        g.fill(a.x(), a.y(), a.x() + a.width(), a.y() + 1, RULE);
        g.drawString(mc.font, a.label(), a.x() + (a.width() - mc.font.width(a.label())) / 2,
            a.y() + 5, a.enabled() ? INK : MUTED, false);
    }
    private static void allocate(ClientStatDef def) {
        var stats = ClientCache.INSTANCE.getStats();
        if (stats.getUnspent() <= 0 || (def.getMaxPoints() >= 0 && stats.getAllocations().getOrDefault(def.getId(), 0) >= def.getMaxPoints())) return;
        Map<String, Integer> requested = new HashMap<>(stats.getAllocations());
        requested.merge(def.getId(), 1, Integer::sum);
        Network.INSTANCE.sendToServer(new C2SApplyStats(requested));
    }
    private static void drawEmiPanel(GuiGraphics g, Screen screen) {
        Layout l=Layout.forScreen(screen);
        panel(g,l.emiX(),l.y(),l.emiWidth(),l.height());
        int contentX=emiContentX(screen), contentRight=contentX+emiContentWidth(screen);
        if(ModList.get().isLoaded("emi")) {
            int searchY=EmiJournalBounds.searchY(screen);
            g.fill(contentX,searchY,contentRight,searchY+17,FIELD);
            g.fill(contentX,searchY,contentRight,searchY+1,RULE);
            int headerY=EmiJournalBounds.indexHeaderY(screen);
            g.fill(contentX,headerY,contentRight,headerY+18,GREEN);
        }
        g.drawString(Minecraft.getInstance().font,"INDEX / EMI",contentX,l.y()+9,INK,false);
    }
    private static void renderEmiNavigation(GuiGraphics g, Minecraft mc, Screen screen) {
        var panel = EmiScreenManager.getPanelFor(SidebarSide.RIGHT);
        if (panel == null || panel.space == null) return;
        int contentX = emiContentX(screen), contentRight = contentX + emiContentWidth(screen);
        int sectionY = EmiJournalBounds.favoritesHeaderY(screen);
        int favoritesY = EmiJournalBounds.favoritesY(screen);
        g.pose().pushPose();
        g.pose().translate(0, 0, 250);
        // Original journal rules replace EMI's dotted empty subpanel separators.
        g.fill(contentX, sectionY - 3, contentRight, sectionY + 3, PAPER);
        g.fill(contentX, sectionY - 1, contentRight, sectionY, RULE);
        g.fill(contentX, favoritesY - 3, contentRight, favoritesY + 1, PAPER);
        g.drawString(mc.font, "FAVORITES", contentX, favoritesY - 13, INK, false);
        var search = EmiScreenManager.search;
        if (search != null && search.getValue().isEmpty() && !search.isFocused()) {
            int searchY = EmiJournalBounds.searchY(screen);
            g.fill(contentX + 2, searchY + 1, contentRight - 2, searchY + 16, FIELD);
            g.drawString(mc.font, Component.translatable("emi.search"), search.getX(), search.getY(), INK, false);
        }
        if (EmiScreenManager.emi != null) {
            g.fill(EmiScreenManager.emi.getX() - 1, EmiScreenManager.emi.getY() + 16,
                EmiScreenManager.emi.getX() + 18, EmiScreenManager.emi.getY() + 21, PAPER);
            journalEmiButton(g, EmiScreenManager.emi.getX(), EmiScreenManager.emi.getY(), "E", true);
        }
        if (EmiScreenManager.tree != null) {
            g.fill(EmiScreenManager.tree.getX() - 1, EmiScreenManager.tree.getY() + 16,
                EmiScreenManager.tree.getX() + 18, EmiScreenManager.tree.getY() + 21, PAPER);
            journalEmiButton(g, EmiScreenManager.tree.getX(), EmiScreenManager.tree.getY(), "T", true);
        }
        journalEmiButton(g, panel.pageLeft.getX(), panel.pageLeft.getY(), "<", panel.page > 0);
        boolean nextPage = panel.space.pageSize > 0 &&
            panel.page < (panel.space.getStacks().size() - 1) / panel.space.pageSize;
        journalEmiButton(g, panel.pageRight.getX(), panel.pageRight.getY(), ">", nextPage);
        int cx = panel.cycle.getX(), cy = panel.cycle.getY();
        g.fill(cx, cy, cx + 16, cy + 16, RULE);
        g.fill(cx + 1, cy + 1, cx + 15, cy + 15, FIELD);
        g.fill(cx + 4, cy + 3, cx + 9, cy + 4, INK);
        g.fill(cx + 3, cy + 4, cx + 4, cy + 9, INK);
        g.fill(cx + 9, cy + 4, cx + 10, cy + 9, INK);
        g.fill(cx + 4, cy + 9, cx + 9, cy + 10, INK);
        g.fill(cx + 9, cy + 9, cx + 11, cy + 11, INK);
        g.fill(cx + 11, cy + 11, cx + 13, cy + 13, INK);
        g.pose().popPose();
    }
    private static void journalEmiButton(GuiGraphics g, int x, int y, String symbol, boolean enabled) {
        g.fill(x, y, x + 16, y + 16, RULE);
        g.fill(x + 1, y + 1, x + 15, y + 15, FIELD);
        var font = Minecraft.getInstance().font;
        g.drawString(font, symbol, x + 8 - font.width(symbol) / 2, y + 4,
            enabled ? INK : MUTED, false);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void click(ScreenEvent.MouseButtonPressed.Pre e){
        if (owned(e.getScreen()) && JournalEffects.contains(effects(e.getScreen()), e.getMouseX(), e.getMouseY())) { e.setCanceled(true); return; }
        if(!showRecord(e.getScreen()))return;
        if(snapshot(e.getScreen()).emi().contains(e.getMouseX(),e.getMouseY())) { e.setCanceled(true); return; }
        if(!panelBounds(e.getScreen()).contains(e.getMouseX(),e.getMouseY()))return;
        e.setCanceled(true); // Panel whitespace must not become a native outside-click/drop.
        if(e.getButton()!=0)return;
        Layout l=Layout.forScreen(e.getScreen());double y=e.getMouseY()+recordScroll;
        var defs=ClientCache.INSTANCE.getDefs();
        for(int i=0;i<Math.min(8,defs.size());i++) {
            int bx=l.contentX()+5+(l.narrow()?0:(i%2)*(l.innerWidth()/2)), by=l.y()+RecordGeometry.afterHeader(62)+(l.narrow()?i*17:(i/2)*13);
            if(e.getMouseX()>=bx && e.getMouseX()<bx+27 && y>=by && y<by+12){allocate(defs.get(i));e.setCanceled(true);return;}
        }
        for(Action a:actions(l))if(a.contains(e.getMouseX(),y)){if(a.enabled())a.run().run();e.setCanceled(true);return;}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void scroll(ScreenEvent.MouseScrolled.Pre e){
        if (owned(e.getScreen()) && JournalEffects.scroll(effects(e.getScreen()), e.getMouseX(), e.getMouseY(), e.getScrollDelta())) { e.setCanceled(true); return; }
        if(!showRecord(e.getScreen())||!panelBounds(e.getScreen()).contains(e.getMouseX(),e.getMouseY())) return;
        Layout l=Layout.forScreen(e.getScreen());int max=Math.max(0,recordContentHeight(Minecraft.getInstance(),l)-l.height());
        recordScroll=Math.max(0,Math.min(max,recordScroll-(int)Math.signum(e.getScrollDelta())*28));e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void release(ScreenEvent.MouseButtonReleased.Pre e){
        if (owned(e.getScreen()) && JournalEffects.contains(effects(e.getScreen()), e.getMouseX(), e.getMouseY())) { e.setCanceled(true); return; }
        if(showRecord(e.getScreen()) && (panelBounds(e.getScreen()).contains(e.getMouseX(),e.getMouseY()) || snapshot(e.getScreen()).emi().contains(e.getMouseX(),e.getMouseY())))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void drag(ScreenEvent.MouseDragged.Pre e){
        if (owned(e.getScreen()) && JournalEffects.contains(effects(e.getScreen()), e.getMouseX(), e.getMouseY())) { e.setCanceled(true); return; }
        if(showRecord(e.getScreen()) && (panelBounds(e.getScreen()).contains(e.getMouseX(),e.getMouseY()) || snapshot(e.getScreen()).emi().contains(e.getMouseX(),e.getMouseY())))e.setCanceled(true);
    }
    private static void panel(GuiGraphics g,int x,int y,int w,int h){g.fill(x,y,x+w,y+h,PAPER);g.fill(x,y,x+w,y+2,RULE);g.fill(x,y+h-2,x+w,y+h,RULE);g.fill(x,y,x+2,y+h,RULE);g.fill(x+w-2,y,x+w,y+h,RULE);}
    private static void divider(GuiGraphics g, Layout l, int y) { g.fill(l.contentX(), y, l.x() + l.width() - 12, y + 1, RULE); }
    private static void renderJournalContent(GuiGraphics g, Minecraft mc, Layout l) {
        int x = l.contentX();
        g.drawString(mc.font, "RECORD", x, l.y() + 9, JournalPalette.HEADING, false);
        divider(g, l, l.y() + 25);
        renderExperience(g, mc, l);
        g.fill(x, l.y() + RecordGeometry.ATTRIBUTE_TOP - 4, x + l.innerWidth(), l.y() + RecordGeometry.afterHeader(136), FIELD);
        renderAttributeLabels(g, mc, l, x + 4, l.innerWidth() - 8);
        renderStats(g, mc, l);
        g.fill(x, l.y() + RecordGeometry.afterHeader(140), x + l.innerWidth(), l.y() + RecordGeometry.afterHeader(161), FIELD);
        String stance = StyleClientState.snapshot().selected();
        String stanceName = StyleClientState.snapshot().rows().stream()
            .filter(row -> row.id().equals(stance)).map(row -> row.name()).findFirst().orElse("Default");
        g.drawString(mc.font, "STANCE", x + 4, l.y() + RecordGeometry.afterHeader(146), JournalPalette.HEADING, false);
        g.drawString(mc.font, mc.font.plainSubstrByWidth(stanceName, l.innerWidth() - 100), x + 55, l.y() + RecordGeometry.afterHeader(146), MUTED, false);
        divider(g, l, l.y() + RecordGeometry.afterHeader(167));
        g.drawString(mc.font, "NUTRITION", x, l.y() + RecordGeometry.afterHeader(175), JournalPalette.HEADING, false);
        renderNutrition(g, mc, l);
        renderRecordModel(g, mc, l);
    }
    private static void renderExperience(GuiGraphics g, Minecraft mc, Layout l) {
        int x = l.contentX(), y = l.y() + RecordGeometry.XP_TOP, width = l.innerWidth();
        var player = mc.player;
        if (player == null) narrowText(g, mc, "XP unavailable", x, y, width, MUTED);
        else attributeValue(g, mc, "XP level", Integer.toString(player.experienceLevel), x, y, width);
        g.fill(x, y + 14, x + width, y + 20, FIELD);
        if (player != null) g.fill(x, y + 14, x + RecordGeometry.xpFill(width, player.experienceProgress), y + 20, JournalPalette.PROGRESS);
        divider(g, l, y + 29);
    }
    private static void renderAttributeLabels(GuiGraphics g, Minecraft mc, Layout l, int x, int width) {
        var stats = ClientCache.INSTANCE.getStats();
        narrowText(g, mc, "ATTRIBUTES", x, l.y() + RecordGeometry.ATTRIBUTE_TOP, width, JournalPalette.HEADING);
        attributeValue(g, mc, "Attribute points", Integer.toString(stats.getUnspent()), x, l.y() + RecordGeometry.POINTS_TOP, width);
        attributeValue(g, mc, "Life peak", Integer.toString(stats.getLifePeak()), x, l.y() + RecordGeometry.PEAK_TOP, width);
    }
    private static void attributeValue(GuiGraphics g, Minecraft mc, String label, String value, int x, int y, int width) {
        int valueWidth = mc.font.width(value);
        narrowText(g, mc, label, x, y, Math.max(1, width - valueWidth - 6), MUTED);
        g.drawString(mc.font, value, x + width - valueWidth, y, INK, false);
    }
    private static List<net.minecraft.util.FormattedCharSequence> injuryLines(Minecraft mc, Layout l) {
        var frame = FRAME.get();
        if (frame != null && frame.injuries != null) return frame.injuries;
        var body = mc.player == null ? null : ClientRevivalState.get(mc.player.getUUID()).orElse(null);
        List<net.minecraft.util.FormattedCharSequence> lines = new ArrayList<>();
        for (var line : JournalInjuries.lines(body, ModList.get().isLoaded("epicfight"))) {
            lines.addAll(mc.font.split(line, Math.max(1, l.columnWidth())));
            lines.add(net.minecraft.util.FormattedCharSequence.EMPTY);
        }
        if (frame != null) frame.injuries = List.copyOf(lines);
        return lines;
    }
    private static int injuryHeight(Layout l) {
        var mc = Minecraft.getInstance();
        return injuryLines(mc, l).size() * (mc.font.lineHeight + 1);
    }
    private static int healthTop(Layout l) {
        return RecordGeometry.healthTop(modelTop(l), l.narrow(), injuryHeight(l));
    }
    private static int recordContentHeight(Minecraft mc, Layout l) {
        return RecordGeometry.injuryContentHeight(modelTop(l), l.narrow(), injuryHeight(l));
    }
    private static void renderInjuries(GuiGraphics g, Minecraft mc, Layout l) {
        int y = l.y() + modelTop(l) + 4;
        for (var line : injuryLines(mc, l)) {
            g.drawString(mc.font, line, l.contentX(), y, INK, false);
            y += mc.font.lineHeight + 1;
        }
    }
    private static int nutritionCount(Minecraft mc) { return DietPresentation.groups(mc.player).map(List::size).orElse(8); }
    private static int modelTop(Layout l) { return RecordGeometry.modelTop(l.narrow(), nutritionCount(Minecraft.getInstance()), nutritionRowHeight(l)); }
    private static void renderNarrowRecord(GuiGraphics g, Minecraft mc, Layout l) {
        int x=l.contentX(), y=l.y(), width=l.innerWidth();
        g.drawString(mc.font,"RECORD",x,y+9,JournalPalette.HEADING,false); divider(g,l,y+25);
        renderExperience(g, mc, l);
        renderAttributeLabels(g, mc, l, x, width);
        var defs=ClientCache.INSTANCE.getDefs();
        if(defs.isEmpty()) narrowText(g,mc,"Attributes syncing...",x,y+RecordGeometry.afterHeader(63),width,MUTED);
        for(int i=0;i<Math.min(8,defs.size());i++) {
            var def=defs.get(i); int row=y+RecordGeometry.afterHeader(63)+i*17;
            String value=Integer.toString(ClientCache.INSTANCE.getStats().getAllocations().getOrDefault(def.getId(),0));
            g.fill(x,row+2,x+5,row+8,readableBadgeColor(def.getColor()));
            narrowText(g,mc,Component.translatable(def.getNameKey()).getString(),x+9,row+1,Math.max(1,width-20-mc.font.width(value)),INK);
            g.drawString(mc.font,value,x+width-mc.font.width(value),row+1,INK,false);
        }
        var stance=StyleClientState.snapshot();
        String stanceName=stance.rows().stream().filter(row->row.id().equals(stance.selected())).map(row->row.name()).findFirst().orElse("Default");
        narrowText(g,mc,stanceName,x,y+RecordGeometry.afterHeader(279),width,MUTED);
        g.drawString(mc.font,"NUTRITION",x,y+RecordGeometry.afterHeader(291),JournalPalette.HEADING,false);
        var nutrition = DietPresentation.groups(mc.player);
        if(nutrition.isEmpty()) narrowText(g,mc,"Diet syncing...",x,y+RecordGeometry.nutritionTop(true),width,MUTED);
        if(nutrition.isPresent()) for(int i=0;i<nutrition.get().size();i++) {
            var group=nutrition.get().get(i);var aspect=group.aspect();
            int row=y+RecordGeometry.nutritionTop(true)+i*34;
            g.fill(x,row,x+width,row+32,FIELD);
            if(aspect!=null)g.blit(ASPECT_BADGES,x+2,row+1,aspect.icon*18+1,1,16,16,144,18);
            else g.fill(x+2,row+2,x+18,row+18,0xff000000|group.color());
            narrowText(g,mc,group.name().getString(),x+21,row+5,Math.max(1,width-23),INK);
            int barX=x+4, barWidth=width-8;
            g.fill(barX,row+23,barX+barWidth,row+27,JournalPalette.BACKGROUND);
            g.fill(barX,row+23,barX+Math.round(barWidth*Math.max(0,Math.min(1,group.value()))),row+27,0xff000000|group.color());
            for(float threshold:nutritionThresholds(aspect)) { int marker=barX+Math.round(barWidth*threshold); g.fill(marker,row+21,marker+1,row+29,RULE); }
        }
        divider(g,l,y+modelTop(l)-6);
        renderInjuries(g,mc,l);
        int bodyY=y+healthTop(l); divider(g,l,bodyY-6);
        g.drawString(mc.font,"HEALTH",x,bodyY+4,JournalPalette.HEADING,false);
        var player=mc.player;
        var body=player==null ? Optional.<BodyView>empty() : ClientRevivalState.get(player.getUUID());
        if(body.isEmpty()) narrowText(g,mc,"Body syncing...",x,bodyY+25,width,MUTED);
        else {
            int maims=body.get().regions().stream().mapToInt(BodyView.RegionView::total).sum();
            narrowText(g,mc,maims+(maims==1?" maim":" maims"),x,bodyY+25,width,maims>0?JournalPalette.WARNING:INK);
        }
        MendUi.progress(g, mc.font, body.orElse(null), x, bodyY+39, width);
    }
    private static void renderRecordModel(GuiGraphics g, Minecraft mc, Layout l) {
        if (mc.player == null) return;
        int top = l.y() + modelTop(l);
        divider(g, l, top - 6);
        // The native center owns the player model; preserve the original health/body column.
        renderInjuries(g, mc, l);
        int healthX = l.secondX();
        g.drawString(mc.font, "HEALTH", healthX, top + 4, JournalPalette.HEADING, false);
        renderBody(g, mc, healthX, top + 25, l.columnWidth());
    }
    private static int nutritionRowHeight(Layout l) {
        return RecordGeometry.nutritionRowHeight(l.height(), nutritionCount(Minecraft.getInstance()));
    }
    private static void renderStats(GuiGraphics g, Minecraft mc, Layout l) {
        var stats = ClientCache.INSTANCE.getStats();
        var defs = ClientCache.INSTANCE.getDefs();
        for (int i = 0; i < Math.min(8, defs.size()); i++) {
            var def = defs.get(i);
            int col = i % 2, row = i / 2;
            int x = l.contentX() + 5 + col * (l.innerWidth() / 2), y = l.y() + RecordGeometry.afterHeader(63) + row * 13;
            String name = Component.translatable(def.getNameKey()).getString();
            int points = stats.getAllocations().getOrDefault(def.getId(), 0);
            int color = readableBadgeColor(def.getColor());
            int halfWidth = l.innerWidth() / 2;
            g.fill(x, y + 2, x + 5, y + 8, color);
            g.drawString(mc.font, name, x + 9, y + 1, INK, false);
            String value = Integer.toString(points);
            g.drawString(mc.font, value, x + halfWidth - 8 - mc.font.width(value), y + 1, INK, false);
        }
        if (defs.isEmpty()) g.drawString(mc.font, "Attributes syncing...", l.contentX() + 5, l.y() + RecordGeometry.afterHeader(63), MUTED, false);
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
    private static void renderBody(GuiGraphics g, Minecraft mc, int x, int y, int width) {
        if (mc.player == null) return;
        Optional<BodyView> current = ClientRevivalState.get(mc.player.getUUID());
        if (current.isEmpty()) {
            g.drawString(mc.font, "Body syncing...", x, y, MUTED, false);
            MendUi.progress(g, mc.font, null, x, y + 14, width);
            return;
        }
        BodyView body = current.get();
        int maims = body.regions().stream().mapToInt(BodyView.RegionView::total).sum();
        g.drawString(mc.font, maims + (maims == 1 ? " maim" : " maims"), x, y,
            maims > 0 ? JournalPalette.WARNING : INK, false);
        MendUi.progress(g, mc.font, body, x, y + 14, width);
    }
    private static void renderNutrition(GuiGraphics g, Minecraft mc, Layout l) {
        var nutrition = DietPresentation.groups(mc.player);
        if (nutrition.isEmpty()) { g.drawString(mc.font, "Diet syncing...", l.contentX(), l.y() + RecordGeometry.nutritionTop(false), MUTED, false); return; }
        int rowHeight = nutritionRowHeight(l);
        int x = l.contentX(), width = l.innerWidth();
        for (int index = 0; index < nutrition.get().size(); index++) {
            var group = nutrition.get().get(index); var aspect = group.aspect();
            int y = l.y() + RecordGeometry.nutritionTop(false) + index * rowHeight;
            int fillColor = 0xff000000 | group.color();
            g.fill(x, y, x + width, y + rowHeight - 1, FIELD);
            g.fill(x, y, x + 2, y + rowHeight - 1, fillColor);
            if (aspect != null) g.blit(ASPECT_BADGES, x + 4, y + Math.max(1, (rowHeight - 16) / 2), aspect.icon * 18 + 1, 1, 16, 16, 144, 18);
            else g.fill(x + 4, y + 3, x + 20, y + 19, fillColor);
            g.drawString(mc.font, group.name(), x + 23, y + (rowHeight - 8) / 2, INK, false);
            int barX = x + 91, barY = y + (rowHeight - 4) / 2, barWidth = width - 99;
            g.fill(barX, barY, barX + barWidth, barY + 4, JournalPalette.BACKGROUND);
            g.fill(barX, barY, barX + Math.round(barWidth * Math.max(0, Math.min(1, group.value()))), barY + 4, fillColor);
            for (float threshold : nutritionThresholds(aspect)) {
                int marker = barX + Math.round(barWidth * threshold);
                g.fill(marker - 1, barY - 3, marker + 2, barY + 7, RULE);
                g.fill(marker, barY - 2, marker + 1, barY + 6, group.value() >= threshold ? INK : FIELD);
            }
        }
    }
    private static float[] nutritionThresholds(AspectIdentity aspect) { return new float[]{.20f, .40f, .60f, .80f}; }
    private static void renderNutritionTooltip(GuiGraphics g, Minecraft mc, Layout l, int mouseX, int mouseY) {
        var nutrition = DietPresentation.groups(mc.player);
        if (nutrition.isEmpty()) return;
        var state = ClientMetabolicState.isReady() ? ClientMetabolicState.snapshot() : null;
        int rowHeight = nutritionRowHeight(l);
        for (int index = 0; index < nutrition.get().size(); index++) {
            var group = nutrition.get().get(index); var aspect = group.aspect();
            int y = l.y() + (RecordGeometry.nutritionTop(l.narrow()) + index * (l.narrow() ? 34 : rowHeight)) - recordScroll;
            int barX = l.contentX() + (l.narrow() ? 4 : 91), barWidth = l.innerWidth() - (l.narrow() ? 8 : 99);
            if (l.narrow()) rowHeight = 34;
            if (mouseY < y || mouseY >= y + rowHeight - 1 || mouseX < l.contentX() || mouseX >= l.x() + l.width() - 12) continue;
            if (mouseY < l.y() + 3 || mouseY >= l.y() + l.height() - 3) return;
            float[] thresholds = nutritionThresholds(aspect);
            for (float threshold : thresholds) {
                int marker = barX + Math.round(barWidth * threshold);
                if (Math.abs(mouseX - marker) > 4) continue;
                String effect = aspect == null ? "Unsupported nutrition effect" : state == null ? "Effects syncing..." : DietBenefits.current(aspect, state);
                if (aspect != null && state != null) for (var tier : DietBenefits.guide(aspect, state)) {
                    if (Float.compare(tier.value(), threshold) == 0) { effect = tier.effect(); break; }
                }
                g.renderComponentTooltip(mc.font, List.of(Component.literal(group.name().getString() + " / " + Math.round(threshold * 100) + "%"),
                    Component.literal(effect)), mouseX, mouseY);
                return;
            }
            g.renderComponentTooltip(mc.font, List.of(Component.literal(group.name().getString() + " / " + Math.round(group.value() * 100) + "%"),
                Component.literal(aspect == null ? "Unsupported nutrition effect" : state == null ? "Effects syncing..." : DietBenefits.current(aspect, state))), mouseX, mouseY);
            return;
        }
    }
    static boolean scrollNutrition(Screen screen, double mouseX, double mouseY, double delta) {
        Layout l = Layout.forScreen(screen);
        if (!showRecord(screen) || mouseX < l.x() || mouseX >= l.x() + l.width() || mouseY >= l.y() + l.height()) return false;
        recordScroll = Math.max(0, Math.min(Math.max(0, recordContentHeight(Minecraft.getInstance(),l)-l.height()), recordScroll - (int) Math.signum(delta) * 28));
        return true;
    }

}
