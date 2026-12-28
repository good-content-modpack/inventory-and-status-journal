package com.goodcontent.statusjournal;
import net.minecraft.core.registries.BuiltInRegistries;
import com.goodcontent.crossmodfixes.compat.epicfight.StyleScreen;
import com.goodcontent.crossmodfixes.compat.epicfight.StyleClientState;
import com.goodcontent.deathsdoor.client.ClientRevivalState;
import com.goodcontent.deathsdoor.client.ClientRevivalInput;
import com.goodcontent.deathsdoor.client.MendUi;
import com.goodcontent.deathsdoor.network.BodyView;
import com.goodcontent.perliferpgstats.client.cache.ClientCache;
import com.goodcontent.perliferpgstats.client.cache.ClientStatDef;
import com.goodcontent.perliferpgstats.common.network.Network;
import com.goodcontent.perliferpgstats.common.network.packets.C2SApplyStats;
import com.goodcontent.nutritionandmetabolism.client.ClientMetabolicState;
import com.goodcontent.nutritionandmetabolism.presentation.AspectIdentity;
import com.goodcontent.autofadingsurvivalhud.client.physiology.DietBenefits;
import com.goodcontent.autofadingsurvivalhud.client.physiology.DietPresentation;
import com.goodcontent.nutritionandmetabolism.metabolism.MetabolicMath;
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


import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

/** Read-only character presentation attached to native screens. No menu/storage replacement. */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class JournalClient {
    static final int INK=JournalPalette.TEXT, MUTED=JournalPalette.MUTED_TEXT, PAPER=JournalPalette.BACKGROUND;
    static final int RULE=JournalPalette.BORDER, FIELD=JournalPalette.SURFACE, GREEN=JournalPalette.BUTTON_OVERLAY;
    private static final ResourceLocation ASPECT_BADGES=new ResourceLocation("nutrition_and_metabolism","textures/gui/aspect_badges.png");
    private static int recordScroll;
    private static java.util.UUID recordSubject;
    private static final JournalScreenSession SESSION = new JournalScreenSession();
    private static final ThreadLocal<PresentationFrame> FRAME = new ThreadLocal<>();
    private static Screen warnedScreen;
    private static String warnedSize;
    private static final class PresentationFrame {
        final Screen screen; final JournalPanelFrame panels = new JournalPanelFrame();
        final List<TruncatedLabel> labels = new ArrayList<>();
        JournalEffects.View effects;
        boolean effectsDrawn;
        RecordGeometry record;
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
            var book=(com.goodcontent.statusjournal.mixin.NativeRecipeBookVisibilityAccess)recipe.getRecipeBookComponent();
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
    private record Layout(int x,int y,int width,int height,int centerX,int centerWidth,int emiX,int emiWidth,boolean narrow) {
        static Layout forScreen(Screen screen) {
            var panels = snapshot(screen); var record = panels.record(); var emi = panels.emi();
            int left = record.right() + 8, right = emi.x() - 8;
            return new Layout(record.x(), record.y(), record.width(), record.height(), left, right-left, emi.x(), emi.width(), panels.narrow());
        }
        int contentX(){return x+12;}
        int innerWidth(){return width-24;}
        JournalPanelLayout.Box viewport(){return JournalPanelLayout.recordViewport(new JournalPanelLayout.Box(x,y,width,height));}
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
        var screen = event.getScreen();
        if (owned(screen) && (noticeBox(screen).height() > 0 || effects(screen).layout().box().height() > 0))
            event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void init(ScreenEvent.Init.Post event){
        ClientRevivalInput.setJournalPanelHost(JournalClient::managesBodyPanel);
        com.goodcontent.perliferpgstats.client.ui.InventoryStatsOverlay.setJournalPanelHost(JournalClient::managesBodyPanel);
        var mc = Minecraft.getInstance();
        var screen = event.getScreen();
        if (screen != mc.screen) return;
        if (!owned(screen)) { observeSession(mc); return; }
        var player = mc.player;
        if (!SESSION.enter(screen, player)) return;
        recordScroll=0;
        recordSubject=null;
        JournalEffects.clear();
        MendUi.clear();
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
        var viewport = l.viewport();
        g.enableScissor(viewport.x(),viewport.y(),viewport.right(),viewport.y()+viewport.height());
        recordScroll = Math.min(recordScroll, Math.max(0, recordContentHeight(mc,l)-l.height()));
        g.pose().pushPose();
        try {
            g.pose().translate(0,-recordScroll,0);
            renderJournalContent(g,mc,l);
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
            if (layout.viewport().contains(event.getMouseX(), event.getMouseY()))
                for (Action action : actions(layout))
                    if (!action.explanation().isBlank() && action.contains(event.getMouseX(), event.getMouseY() + recordScroll))
                        event.getGuiGraphics().renderTooltip(Minecraft.getInstance().font,
                            Component.literal(action.explanation()), event.getMouseX(), event.getMouseY());
            var frame=FRAME.get();
            int contentY=event.getMouseY()+recordScroll-layout.y();
            var record = geometry(layout);
            boolean nutritionHover=contentY>=record.nutritionTop() && contentY<record.nutritionTop()+nutritionCount(Minecraft.getInstance())*record.rowHeight();
            if(frame!=null && !nutritionHover && panelBounds(event.getScreen()).contains(event.getMouseX(),event.getMouseY())) for(var label:frame.labels) {
                if(event.getMouseX()>=label.x() && event.getMouseX()<label.x()+label.width() && event.getMouseY()>=label.y() && event.getMouseY()<label.y()+10) {
                    event.getGuiGraphics().renderTooltip(Minecraft.getInstance().font,Component.literal(label.text()),event.getMouseX(),event.getMouseY());
                    break;
                }
            }
        }
        if (owned(event.getScreen()) && noticeBox(event.getScreen()).height() == 0) {
            var nativeScreen = (AbstractContainerScreen<?>)event.getScreen();
            if (nativeScreen.getMenu().getCarried().isEmpty())
                JournalEffects.tooltip(event.getGuiGraphics(), effects(event.getScreen()), event.getMouseX(), event.getMouseY());
        }
    }
    private static JournalPanelLayout.Box noticeBox(Screen screen) {
        if (!owned(screen) || snapshot(screen).supported()) return new JournalPanelLayout.Box(0, 0, 0, 0);
        var font = Minecraft.getInstance().font;
        return JournalNoticeLayout.fit(screen.width, JournalEffects.occupiedTop(screen, 16, screen.width - 16), font.lineHeight);
    }
    private static List<Component> noticeDetails(Screen screen) {
        var layout = snapshot(screen);
        return List.of(screen.getTitle(), Component.literal(screen.getClass().getSimpleName()),
                Component.translatable("journal.status_journal.layout_size",
                layout.minimumWidth(), layout.minimumHeight(), screen.width, screen.height),
                Component.translatable("journal.status_journal.layout_native_available"));
    }
    private static boolean effectOrNoticeAt(Screen screen, double x, double y) {
        var notice = noticeBox(screen);
        return notice.height() > 0 ? notice.contains(x, y) : JournalEffects.contains(effects(screen), x, y);
    }
    private static void renderUnsupportedNotice(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        var box = noticeBox(screen);
        if (box.height() == 0) return;
        var font = Minecraft.getInstance().font;
        var view = effects(screen);
        String title = Component.translatable(view.effects().isEmpty() ? "journal.status_journal.layout_unavailable"
                : "journal.status_journal.layout_unavailable_effects").getString();
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, 0, 600);
            panel(graphics, box.x(), box.y(), box.width(), box.height());
            graphics.drawString(font, font.plainSubstrByWidth(title, box.width()-12), box.x()+6, box.y()+3, INK, false);
            if (box.contains(mouseX, mouseY) && ((AbstractContainerScreen<?>)screen).getMenu().getCarried().isEmpty())
                JournalEffects.tooltipAll(graphics, view, mouseX, mouseY, noticeDetails(screen));
        } finally { graphics.pose().popPose(); }
    }
    public static void renderPersistentPanels(Screen screen,GuiGraphics graphics){
        if (!owned(screen)) return;
        warnFit(screen);
        var frame = FRAME.get();
        if (frame == null || frame.screen != screen || !frame.effectsDrawn) {
            if (noticeBox(screen).height() == 0) JournalEffects.draw(graphics, screen, effects(screen));
            if (frame != null && frame.screen == screen) frame.effectsDrawn = true;
        }
        if (!showRecord(screen)) return;
        if (frame != null && frame.screen == screen && frame.panels.drawn()) return;
        drawRecord(graphics,screen,graphics,0,0,false); drawEmiPanel(graphics,screen);
        if (frame != null && frame.screen == screen) frame.panels.markDrawn();
    }
    @SubscribeEvent public static void closing(ScreenEvent.Closing event){
        if(warnedScreen==event.getScreen()){warnedScreen=null;warnedSize=null;}
        var player=Minecraft.getInstance().player;
        boolean sameContext = SESSION.matches(event.getScreen(), player);
        if (!SESSION.end(event.getScreen())) return;
        JournalEffects.clear();
        MendUi.clear();
        if(sameContext && player!=null)com.goodcontent.deathsdoor.network.RevivalNetwork.CHANNEL.sendToServer(new com.goodcontent.deathsdoor.network.BodyActionPacket(player.getUUID(),com.goodcontent.deathsdoor.network.BodyActionPacket.CLOSE));
    }
    @SubscribeEvent public static void observeJournalSession(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        observeSession(Minecraft.getInstance());
    }
    private static void observeSession(Minecraft mc) {
        if (!SESSION.observe(mc.screen, mc.player)) return;
        JournalEffects.clear();
        MendUi.clear();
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
        }, view.enabled(), view.status());
    }
    private static List<Action> actions(Layout l){
        var record = geometry(l);
        var stance = StyleClientState.snapshot();
        String name = stance.rows().stream().filter(row -> row.id().equals(stance.selected()))
            .map(row -> row.name()).findFirst().orElse("Default");
        Action select = new Action("Stance: " + name + " ›", l.contentX(), l.y()+record.stanceTop(), l.innerWidth(), 18,
            () -> Minecraft.getInstance().setScreen(new StyleScreen(Minecraft.getInstance().screen)), ModList.get().isLoaded("epicfight"), name);
        return record.mend() ? List.of(select, mendAction(l.contentX(), l.y()+record.mendTop(), l.innerWidth())) : List.of(select);
    }
    private static void drawAction(GuiGraphics g, Minecraft mc, Action a) {
        g.fill(a.x(), a.y(), a.x() + a.width(), a.y() + a.height(), a.enabled() ? GREEN : FIELD);
        g.fill(a.x(), a.y(), a.x() + a.width(), a.y() + 1, RULE);
        String label = mc.font.plainSubstrByWidth(a.label(), a.width() - 6);
        g.drawString(mc.font, label, a.x() + (a.width() - mc.font.width(label)) / 2,
            a.y() + 5, a.enabled() ? INK : MUTED, false);
    }
    private static boolean canAllocate(ClientStatDef def) {
        var stats = ClientCache.INSTANCE.getStats();
        return stats.getManualBasis() != null && stats.getUnspent() > 0
                && (def.getMaxPoints() < 0 || stats.getAllocations().getOrDefault(def.getId(), 0) < def.getMaxPoints());
    }
    private static void allocate(ClientStatDef def) {
        if (!canAllocate(def)) return;
        var stats = ClientCache.INSTANCE.getStats();
        var basis = stats.getManualBasis();
        if (basis == null) return;
        Map<String, Integer> requested = new HashMap<>(stats.getAllocations());
        requested.merge(def.getId(), 1, Integer::sum);
        Network.INSTANCE.sendToServer(new C2SApplyStats(requested, basis, java.util.UUID.randomUUID()));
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
        if (owned(e.getScreen()) && effectOrNoticeAt(e.getScreen(), e.getMouseX(), e.getMouseY())) { e.setCanceled(true); return; }
        if(!showRecord(e.getScreen()))return;
        if(snapshot(e.getScreen()).emi().contains(e.getMouseX(),e.getMouseY())) { e.setCanceled(true); return; }
        if(!panelBounds(e.getScreen()).contains(e.getMouseX(),e.getMouseY()))return;
        e.setCanceled(true); // Panel whitespace must not become a native outside-click/drop.
        if(e.getButton()!=0)return;
        Layout l=Layout.forScreen(e.getScreen());
        if(!l.viewport().contains(e.getMouseX(),e.getMouseY()))return;
        double y=e.getMouseY()+recordScroll;
        var defs=ClientCache.INSTANCE.getDefs();
        var record = geometry(l);
        for(int i=0;i<Math.min(8,defs.size());i++) {
            var row = record.statBox(l.contentX(), l.y(), l.innerWidth(), i);
            if (row.contains(e.getMouseX(), y)) { allocate(defs.get(i)); return; }
        }
        for(Action a:actions(l))if(a.contains(e.getMouseX(),y)){if(a.enabled())a.run().run();e.setCanceled(true);return;}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void scroll(ScreenEvent.MouseScrolled.Pre e){
        var screen = e.getScreen();
        if (owned(screen)) {
            var notice = noticeBox(screen);
            boolean moved = notice.height() > 0
                    ? notice.contains(e.getMouseX(), e.getMouseY()) && ((AbstractContainerScreen<?>)screen).getMenu().getCarried().isEmpty()
                        && JournalEffects.scrollAll(effects(screen), noticeDetails(screen).size(), e.getScrollDelta())
                    : JournalEffects.scroll(effects(screen), e.getMouseX(), e.getMouseY(), e.getScrollDelta());
            if (moved) { e.setCanceled(true); return; }
        }
        if(!showRecord(e.getScreen())||!panelBounds(e.getScreen()).contains(e.getMouseX(),e.getMouseY())) return;
        Layout l=Layout.forScreen(e.getScreen());int max=Math.max(0,recordContentHeight(Minecraft.getInstance(),l)-l.height());
        recordScroll=Math.max(0,Math.min(max,recordScroll-(int)Math.signum(e.getScrollDelta())*28));e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void release(ScreenEvent.MouseButtonReleased.Pre e){
        if (owned(e.getScreen()) && effectOrNoticeAt(e.getScreen(), e.getMouseX(), e.getMouseY())) { e.setCanceled(true); return; }
        if(showRecord(e.getScreen()) && (panelBounds(e.getScreen()).contains(e.getMouseX(),e.getMouseY()) || snapshot(e.getScreen()).emi().contains(e.getMouseX(),e.getMouseY())))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void drag(ScreenEvent.MouseDragged.Pre e){
        if (owned(e.getScreen()) && effectOrNoticeAt(e.getScreen(), e.getMouseX(), e.getMouseY())) { e.setCanceled(true); return; }
        if(showRecord(e.getScreen()) && (panelBounds(e.getScreen()).contains(e.getMouseX(),e.getMouseY()) || snapshot(e.getScreen()).emi().contains(e.getMouseX(),e.getMouseY())))e.setCanceled(true);
    }
    private static void panel(GuiGraphics g,int x,int y,int w,int h){g.fill(x,y,x+w,y+h,PAPER);g.fill(x,y,x+w,y+2,RULE);g.fill(x,y+h-2,x+w,y+h,RULE);g.fill(x,y,x+2,y+h,RULE);g.fill(x+w-2,y,x+w,y+h,RULE);}
    private static void divider(GuiGraphics g, Layout l, int y) { g.fill(l.contentX(), y, l.x() + l.width() - 12, y + 1, RULE); }
    private static void renderJournalContent(GuiGraphics g, Minecraft mc, Layout l) {
        int x = l.contentX();
        var record = geometry(l);
        renderExperience(g, mc, l);
        divider(g, l, l.y()+RecordGeometry.ATTRIBUTE_TOP-6);
        renderAttributeLabels(g, mc, l, x, l.innerWidth());
        renderStats(g, mc, l);
        int y = l.y() + record.bodyTop();
        g.drawString(mc.font, "HEALTH", x, y, JournalPalette.HEADING, false);
        var body = currentBody(mc);
        String status = body == null ? "Body syncing..." : "No injuries or maims";
        if (record.mend()) {
            var view = MendUi.presentation(body);
            status = view.active() ? "Mending " + Math.round(view.progress()*100) + "%" : "Injured";
        }
        narrowText(g, mc, status, x, y+13, l.innerWidth(), record.mend() ? JournalPalette.WARNING : MUTED);
        g.drawString(mc.font, "NUTRITION", x, l.y()+record.nutritionHeading(), JournalPalette.HEADING, false);
        renderNutrition(g, mc, l);
    }
    private static void renderExperience(GuiGraphics g, Minecraft mc, Layout l) {
        int x = l.contentX(), y = l.y() + RecordGeometry.XP_TOP, width = l.innerWidth();
        var player = mc.player;
        String label = player == null ? "XP unavailable" : "Level " + player.experienceLevel;
        int bar = x + mc.font.width(label) + 8;
        g.drawString(mc.font,label,x,y,INK,false);
        if (bar < x + width) {
            g.fill(bar, y+2, x+width, y+7, FIELD);
            if (player != null) g.fill(bar,y+2,bar+RecordGeometry.xpFill(x+width-bar, player.experienceProgress),y+7,JournalPalette.PROGRESS);
        }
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
    private static BodyView currentBody(Minecraft mc) {
        return mc.player == null ? null : ClientRevivalState.get(mc.player.getUUID()).orElse(null);
    }
    private static RecordGeometry geometry(Layout l) {
        var frame = FRAME.get();
        if (frame != null && frame.record != null) return frame.record;
        var body = currentBody(Minecraft.getInstance());
        boolean mend = body != null && MendUi.presentation(body).enabled();
        var result = new RecordGeometry(l.narrow(), ClientCache.INSTANCE.getDefs().size(), mend);
        if (frame != null) frame.record = result;
        return result;
    }
    private static int recordContentHeight(Minecraft mc, Layout l) {
        return geometry(l).contentHeight(nutritionCount(mc));
    }
    private static int nutritionCount(Minecraft mc) { return DietPresentation.groups(mc.player).map(List::size).orElse(8); }
    private static void renderStats(GuiGraphics g, Minecraft mc, Layout l) {
        var stats = ClientCache.INSTANCE.getStats();
        var defs = ClientCache.INSTANCE.getDefs();
        var record = geometry(l);
        for (int i = 0; i < Math.min(8, defs.size()); i++) {
            var def = defs.get(i);
            var row = record.statBox(l.contentX(), l.y(), l.innerWidth(), i);
            int x = row.x(), y = row.y();
            if (canAllocate(def)) {
                g.fill(x, y, row.right(), y + row.height(), FIELD);
                g.drawString(mc.font, "+", row.right() - 7, y + 1, INK, false);
            }
            String name = Component.translatable(def.getNameKey()).getString();
            int points = stats.getAllocations().getOrDefault(def.getId(), 0);
            int color = readableBadgeColor(def.getColor());
            int halfWidth = row.width();
            g.fill(x, y + 2, x + 5, y + 8, color);
            String value = Integer.toString(points);
            narrowText(g,mc,name,x+9,y+1,Math.max(1,halfWidth-20-mc.font.width(value)),INK);
            g.drawString(mc.font, value, x + halfWidth - 8 - mc.font.width(value), y + 1, INK, false);
        }
        if (defs.isEmpty()) g.drawString(mc.font, "Attributes syncing...", l.contentX(), l.y() + RecordGeometry.STAT_TOP, MUTED, false);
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
    private static int barOffset(Layout l) { return l.narrow() ? Math.min(67,l.innerWidth()/2) : 91; }
    private static void renderNutrition(GuiGraphics g, Minecraft mc, Layout l) {
        var nutrition = DietPresentation.groups(mc.player);
        if (nutrition.isEmpty()) { g.drawString(mc.font, "Diet syncing...", l.contentX(), l.y() + geometry(l).nutritionTop(), MUTED, false); return; }
        var record = geometry(l);
        int rowHeight = record.rowHeight();
        int x = l.contentX(), width = l.innerWidth();
        for (int index = 0; index < nutrition.get().size(); index++) {
            var group = nutrition.get().get(index); var aspect = group.aspect();
            int y = l.y() + record.nutritionTop() + index * rowHeight;
            int fillColor = 0xff000000 | group.color();
            g.fill(x, y, x + width, y + rowHeight - 1, FIELD);
            g.fill(x, y, x + 2, y + rowHeight - 1, fillColor);
            if (!l.narrow() && aspect != null) g.blit(ASPECT_BADGES, x+4, y+2, aspect.icon*18+1, 1, 16, 16, 144, 18);
            int labelX = x + (l.narrow() ? 5 : 23);
            int barX = x + barOffset(l), barY = y + (rowHeight - 4) / 2, barWidth = width - barOffset(l) - 5;
            narrowText(g,mc,group.name().getString(),labelX,y+(rowHeight-8)/2,barX-labelX-2,INK);
            g.fill(barX, barY, barX + barWidth, barY + 4, JournalPalette.BACKGROUND);
            g.fill(barX, barY, barX + Math.round(barWidth * Math.max(0, Math.min(1, group.value()))), barY + 4, fillColor);
            for (float threshold : nutritionThresholds(aspect)) {
                var marker = RecordGeometry.nutritionMarker(barX, barY, barWidth, threshold);
                g.fill(marker.x(), marker.y(), marker.right(), marker.y() + marker.height(), RULE);
                g.fill(marker.x() + 1, marker.y() + 1, marker.right() - 1, marker.y() + marker.height() - 1,
                        group.value() >= threshold ? INK : FIELD);
            }
        }
    }
    private static float[] nutritionThresholds(AspectIdentity aspect) { return new float[]{.20f, .40f, .60f, .80f}; }
    private static void renderNutritionTooltip(GuiGraphics g, Minecraft mc, Layout l, int mouseX, int mouseY) {
        var nutrition = DietPresentation.groups(mc.player);
        if (nutrition.isEmpty()) return;
        var state = ClientMetabolicState.isReady() ? ClientMetabolicState.snapshot() : null;
        var record = geometry(l);
        int rowHeight = record.rowHeight();
        for (int index = 0; index < nutrition.get().size(); index++) {
            var group = nutrition.get().get(index); var aspect = group.aspect();
            int y = l.y() + record.nutritionTop() + index * rowHeight - recordScroll;
            int barX = l.contentX() + barOffset(l), barWidth = l.innerWidth() - barOffset(l) - 5;
            if (mouseY < y || mouseY >= y + rowHeight - 1 || mouseX < l.contentX() || mouseX >= l.x() + l.width() - 12) continue;
            if (mouseY < l.y() + 3 || mouseY >= l.y() + l.height() - 3) return;
            float[] thresholds = nutritionThresholds(aspect);
            for (float threshold : thresholds) {
                int barY = y + (rowHeight - 4) / 2;
                if (!RecordGeometry.nutritionMarker(barX, barY, barWidth, threshold).contains(mouseX, mouseY)) continue;
                String effect = aspect == null ? "Unsupported nutrition effect" : state == null ? "Effects syncing..."
                        : NutritionMarkerTooltip.forTier(threshold, DietBenefits.guide(aspect, state), tier -> tier.value(), tier -> tier.effect());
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
