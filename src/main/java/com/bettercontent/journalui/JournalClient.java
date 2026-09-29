package com.bettercontent.journalui;

import com.bettercontent.bettercontentfixes.compat.epicfight.StyleScreen;
import com.bettercontent.downedplayerrevival.client.ClientRevivalState;
import com.bettercontent.downedplayerrevival.client.MendUi;
import com.bettercontent.downedplayerrevival.network.BodyView;
import com.bettercontent.rpgstats.client.cache.ClientCache;
import com.bettercontent.rpgstats.client.cache.ClientStatDef;
import com.bettercontent.rpgstats.client.ui.StatsScreen;
import com.bettercontent.rpgstats.common.network.Network;
import com.bettercontent.rpgstats.common.network.packets.C2SApplyStats;
import com.bettercontent.systemicsalience.client.ClientMetabolicState;
import com.bettercontent.systemicsalience.presentation.AspectIdentity;
import com.bettercontent.systemicsalience.presentation.DietBenefits;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import net.p3pp3rf1y.sophisticatedbackpacks.network.BackpackOpenMessage;
import net.p3pp3rf1y.sophisticatedbackpacks.network.SBPPacketHandler;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class JournalClient {
    static final int INK = 0xff254637, MUTED = 0xff58654b, PAPER = 0xffefe3c4;
    static final int RULE = 0xffa48657, FIELD = 0xfff9efd7, GREEN = 0xff405d49;
    private static JournalUi.Scope scope = JournalUi.Scope.INVENTORY;
    private static int previousGuiScale = -1;
    private static long pendingSince;
    private static boolean pendingSent;
    private static boolean pendingSound;

    private JournalClient() {}
    private record Action(String label, int x, int y, int width, int height, Runnable run) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + width && my >= y && my < y + height; }
    }
    static boolean owned(Screen screen) { return screen instanceof JournalInventoryScreen || screen instanceof BackpackScreen || screen instanceof JournalOpeningScreen; }
    private static boolean backpack(Screen screen) { return screen instanceof BackpackScreen; }
    private record Layout(int x, int y, int width, int height, int emiX, int emiWidth) {
        static Layout forScreen(Screen screen) {
            int width = Math.min(390, Math.max(332, screen.width * 34 / 100));
            int emiWidth = Math.min(340, Math.max(260, screen.width * 28 / 100));
            return new Layout(8, 8, width, screen.height - 16, screen.width - emiWidth - 8, emiWidth);
        }
        int contentX() { return x + 12; }
        int innerWidth() { return width - 24; }
        int columnWidth() { return (innerWidth() - 10) / 2; }
        int secondX() { return contentX() + columnWidth() + 10; }
    }

    private static void enterScale(Minecraft mc) {
        if (previousGuiScale >= 0) return;
        int current = mc.options.guiScale().get();
        int fit = Math.max(1, Math.min(mc.getWindow().getWidth() / 960, mc.getWindow().getHeight() / 540));
        previousGuiScale = current;
        if (current > fit) { mc.options.guiScale().set(fit); mc.resizeDisplay(); }
    }
    private static void leaveScale(Minecraft mc) {
        if (previousGuiScale < 0) return;
        int old = previousGuiScale;
        previousGuiScale = -1;
        if (mc.options.guiScale().get() != old) { mc.options.guiScale().set(old); mc.resizeDisplay(); }
    }
    private static boolean equippedBackpack(Minecraft mc) {
        if (mc.player == null) return false;
        return CuriosApi.getCuriosInventory(mc.player)
            .map(handler -> handler.getStacksHandler("back")
                .map(back -> back.getStacks().getSlots() > 0 && back.getStacks().getStackInSlot(0).getItem() instanceof BackpackItem)
                .orElse(false)).orElse(false);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void opening(ScreenEvent.Opening event) {
        var mc = Minecraft.getInstance();
        Screen next = event.getNewScreen();
        if (next instanceof InventoryScreen && !(next instanceof JournalInventoryScreen) && mc.player != null) {
            enterScale(mc);
            pendingSound = true;
            if (equippedBackpack(mc)) {
                pendingSince = System.currentTimeMillis();
                pendingSent = false;
                event.setNewScreen(new JournalOpeningScreen());
            } else event.setNewScreen(new JournalInventoryScreen(mc.player));
        } else if (backpack(next)) {
            enterScale(mc);
            pendingSince = 0;
            pendingSent = false;
            pendingSound = event.getCurrentScreen() == null || event.getCurrentScreen() instanceof JournalOpeningScreen;
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof JournalOpeningScreen) {
            if (mc.player == null || !equippedBackpack(mc) || System.currentTimeMillis() - pendingSince > 3500) {
                pendingSince = 0;
                pendingSent = false;
                if (mc.player != null) mc.setScreen(new JournalInventoryScreen(mc.player));
                else mc.setScreen(null);
            } else if (!pendingSent && !mc.options.keyInventory.isDown()) {
                pendingSent = true;
                SBPPacketHandler.INSTANCE.sendToServer(new BackpackOpenMessage(0, "back", "curios"));
            }
        } else if (!owned(mc.screen)) {
            pendingSince = 0;
            pendingSent = false;
            leaveScale(mc);
        }
    }

    @SubscribeEvent public static void init(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (screen instanceof JournalInventoryScreen) scope = JournalUi.Scope.INVENTORY;
        if (backpack(screen)) scope = JournalUi.Scope.BACKPACK;
        if (owned(screen) && pendingSound && !(screen instanceof JournalOpeningScreen)) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.92f, 0.28f));
            pendingSound = false;
        }
    }

    @SubscribeEvent public static void background(ScreenEvent.BackgroundRendered event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof JournalInventoryScreen || backpack(screen))) return;
        var mc = Minecraft.getInstance();
        var g = event.getGuiGraphics();
        Layout l = Layout.forScreen(screen);
        panel(g, l.x(), l.y(), l.width(), l.height());
        panel(g, l.emiX(), l.y(), l.emiWidth(), l.height());
        renderJournal(g, mc, l, backpack(screen));
        g.drawString(mc.font, "INDEX / EMI", l.emiX() + 12, l.y() + 11, INK, false);
        for (Action action : actions(l, backpack(screen))) drawAction(g, mc, action);
    }
    @SubscribeEvent public static void render(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof JournalInventoryScreen || backpack(screen))) return;
        var mc = Minecraft.getInstance();
        var g = event.getGuiGraphics();
        Layout l = Layout.forScreen(screen);
        renderCurioTooltip(g, mc, l, event.getMouseX(), event.getMouseY());
    }
    private static void panel(GuiGraphics g, int x, int y, int width, int height) {
        g.fill(x, y, x + width, y + height, PAPER);
        g.fill(x, y, x + width, y + 2, RULE);
        g.fill(x, y + height - 2, x + width, y + height, RULE);
        g.fill(x, y, x + 2, y + height, RULE);
        g.fill(x + width - 2, y, x + width, y + height, RULE);
    }
    private static void divider(GuiGraphics g, Layout l, int y) { g.fill(l.contentX(), y, l.x() + l.width() - 12, y + 1, RULE); }
    private static void renderJournal(GuiGraphics g, Minecraft mc, Layout l, boolean hasBag) {
        int x = l.contentX(), second = l.secondX(), half = l.columnWidth();
        g.drawString(mc.font, "JOURNAL / EQUIPMENT", x, 19, INK, false);
        g.drawString(mc.font, hasBag ? "BACKPACK OPEN" : "PLAYER INVENTORY", l.x() + l.width() - 111, 19, MUTED, false);
        divider(g, l, 32);
        g.drawString(mc.font, "LIFE ATTRIBUTES", x, 40, INK, false);
        var stats = ClientCache.INSTANCE.getStats();
        g.drawString(mc.font, "Unspent " + stats.getUnspent() + "  ·  Peak " + stats.getLifePeak(), second, 40, MUTED, false);
        renderStats(g, mc, l);
        divider(g, l, 128);
        g.drawString(mc.font, "ARMOR / OFFHAND", x, 137, INK, false);
        g.drawString(mc.font, "BODY RECORD", second, 137, INK, false);
        renderEquipment(g, mc, x, half);
        renderBody(g, mc, second, 153, half);
        divider(g, l, 237);
        g.drawString(mc.font, "NUTRITION / DIET", x, 246, INK, false);
        renderNutrition(g, mc, l);
        divider(g, l, 336);
        g.drawString(mc.font, "CURIOS", x, 344, INK, false);
        renderCurios(g, mc, l);
        int actionsTop = l.y() + l.height() - 144;
        divider(g, l, actionsTop - 8);
        g.drawString(mc.font, "ACTIONS", x, actionsTop - 4, INK, false);
    }
    private static void renderStats(GuiGraphics g, Minecraft mc, Layout l) {
        var stats = ClientCache.INSTANCE.getStats();
        var defs = ClientCache.INSTANCE.getDefs();
        for (int i = 0; i < Math.min(8, defs.size()); i++) {
            var def = defs.get(i);
            int col = i % 2, row = i / 2;
            int x = col == 0 ? l.contentX() : l.secondX(), y = 56 + row * 17;
            String name = Component.translatable(def.getNameKey()).getString();
            int points = stats.getAllocations().getOrDefault(def.getId(), 0);
            g.drawString(mc.font, mc.font.plainSubstrByWidth(name, l.columnWidth() - 38), x, y, MUTED, false);
            g.drawString(mc.font, Integer.toString(points), x + l.columnWidth() - 31, y, INK, false);
            if (stats.getUnspent() > 0 && (def.getMaxPoints() < 0 || points < def.getMaxPoints())) {
                g.fill(x + l.columnWidth() - 17, y - 2, x + l.columnWidth() - 2, y + 11, GREEN);
                g.drawCenteredString(mc.font, "+", x + l.columnWidth() - 9, y, FIELD);
            }
        }
        if (defs.isEmpty()) g.drawString(mc.font, "Stats syncing...", l.contentX(), 57, MUTED, false);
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
        for (int i = 0; i < Math.min(6, body.regions().size()); i++) {
            var region = body.regions().get(i);
            int cx = x + (i % 2) * ((width - 5) / 2), cy = y + (i / 2) * 19;
            g.fill(cx, cy, cx + 8, cy + 8, region.total() > 0 ? 0xffa44f46 : GREEN);
            g.drawString(mc.font, mc.font.plainSubstrByWidth(BodyView.label(region.region()) + " " + region.total(), (width - 5) / 2 - 13), cx + 11, cy, INK, false);
        }
        g.fill(x, y + 61, x + width, y + 76, GREEN);
        MendUi.progress(g, mc.font, body, x + 4, y + 64, width - 8);
    }
    private static void renderNutrition(GuiGraphics g, Minecraft mc, Layout l) {
        if (!ClientMetabolicState.isReady()) { g.drawString(mc.font, "Diet syncing...", l.contentX(), 265, MUTED, false); return; }
        var state = ClientMetabolicState.snapshot();
        var aspects = AspectIdentity.values();
        for (int i = 0; i < aspects.length; i++) {
            var aspect = aspects[i];
            int x = i % 2 == 0 ? l.contentX() : l.secondX(), y = 263 + (i / 2) * 17;
            float value = DietBenefits.value(state, aspect);
            String name = aspect.representative.equals("sugar") ? "Sugar" : Character.toUpperCase(aspect.representative.charAt(0)) + aspect.representative.substring(1);
            g.drawString(mc.font, name, x, y, INK, false);
            String percent = Math.round(value * 100) + "%";
            g.drawString(mc.font, percent, x + l.columnWidth() - mc.font.width(percent), y, INK, false);
            g.fill(x, y + 10, x + l.columnWidth(), y + 13, 0xffd0bd94);
            g.fill(x, y + 10, x + Math.round(l.columnWidth() * Math.max(0, Math.min(1, value))), y + 13, GREEN);
        }
    }
    private record CurioCell(String type, int index, int order, ItemStack stack) {}
    private static List<CurioCell> curioCells(Minecraft mc) {
        List<CurioCell> cells = new ArrayList<>();
        if (mc.player == null) return cells;
        CuriosApi.getCuriosInventory(mc.player).ifPresent(handler -> {
            List<String> types = new ArrayList<>(handler.getCurios().keySet());
            types.sort(Comparator.naturalOrder());
            for (String type : types) {
                var stacks = handler.getCurios().get(type).getStacks();
                for (int index = 0; index < stacks.getSlots(); index++)
                    cells.add(new CurioCell(type, index, cells.size(), stacks.getStackInSlot(index)));
            }
        });
        return cells;
    }
    private static void renderCurios(GuiGraphics g, Minecraft mc, Layout l) {
        List<CurioCell> cells = curioCells(mc);
        int columns = Math.max(8, Math.min(16, l.innerWidth() / 19));
        int rows = Math.max(1, (cells.size() + columns - 1) / columns);
        int gap = Math.max(1, Math.min(4, (l.innerWidth() - columns * 16) / Math.max(1, columns - 1)));
        int rowHeight = Math.max(16, Math.min(19, 70 / rows));
        for (CurioCell cell : cells) {
            int x = l.contentX() + (cell.order() % columns) * (16 + gap), y = 359 + (cell.order() / columns) * rowHeight;
            if (y + 16 > l.y() + l.height() - 123) break;
            g.fill(x, y, x + 16, y + 16, FIELD);
            g.fill(x, y, x + 16, y + 1, RULE);
            if (cell.stack().isEmpty()) g.drawCenteredString(mc.font, cell.type().substring(0, 1).toUpperCase(), x + 8, y + 4, MUTED);
            else { g.renderItem(cell.stack(), x, y); g.renderItemDecorations(mc.font, cell.stack(), x, y); }
        }
    }
    private static void renderCurioTooltip(GuiGraphics g, Minecraft mc, Layout l, int mouseX, int mouseY) {
        int index = curioIndex(l, mouseX, mouseY, mc);
        List<CurioCell> cells = curioCells(mc);
        if (index >= 0 && index < cells.size()) {
            var cell = cells.get(index);
            g.renderTooltip(mc.font, cell.stack().isEmpty() ? Component.literal(cell.type()) : cell.stack().getHoverName(), mouseX, mouseY);
        }
    }
    private static int curioIndex(Layout l, double mx, double my, Minecraft mc) {
        List<CurioCell> cells = curioCells(mc);
        int columns = Math.max(8, Math.min(16, l.innerWidth() / 19));
        int rows = Math.max(1, (cells.size() + columns - 1) / columns);
        int gap = Math.max(1, Math.min(4, (l.innerWidth() - columns * 16) / Math.max(1, columns - 1)));
        int rowHeight = Math.max(16, Math.min(19, 70 / rows));
        for (int i = 0; i < cells.size(); i++) {
            int x = l.contentX() + (i % columns) * (16 + gap), y = 359 + (i / columns) * rowHeight;
            if (mx >= x && mx < x + 16 && my >= y && my < y + 16) return i;
        }
        return -1;
    }
    private static List<Action> actions(Layout l, boolean hasBag) {
        int x = l.contentX(), y = l.y() + l.height() - 139;
        List<Action> actions = new ArrayList<>();
        actions.add(new Action("DETAILS", x, y, 72, 18, () -> Minecraft.getInstance().setScreen(new StatsScreen())));
        actions.add(new Action("STANCES", x + 77, y, 72, 18, () -> { if (ModList.get().isLoaded("epicfight")) Minecraft.getInstance().setScreen(new StyleScreen()); }));
        actions.add(new Action("MEND", x + 154, y, 72, 18, JournalClient::mend));
        actions.add(new Action("SCOPE " + (hasBag ? scopeName() : "INV"), x + 231, y, 85, 18, () -> { if (hasBag) cycleScope(); }));
        y += 23;
        actions.add(new Action("SORT", x, y, 68, 18, () -> JournalUi.send(JournalUi.Kind.SORT, scope)));
        actions.add(new Action("QUICK STACK", x + 73, y, 100, 18, () -> JournalUi.send(JournalUi.Kind.STACK, scope)));
        actions.add(new Action("TRASH CURSOR", x + 178, y, 101, 18, () -> JournalUi.send(JournalUi.Kind.TRASH, scope)));
        actions.add(new Action("UNDO", x + 284, y, 32, 18, () -> JournalUi.send(JournalUi.Kind.RESTORE, scope)));
        return actions;
    }
    private static void drawAction(GuiGraphics g, Minecraft mc, Action a) {
        g.fill(a.x(), a.y(), a.x() + a.width(), a.y() + a.height(), GREEN);
        g.fill(a.x(), a.y(), a.x() + a.width(), a.y() + 1, RULE);
        g.drawCenteredString(mc.font, a.label(), a.x() + a.width() / 2, a.y() + 5, FIELD);
    }
    private static String scopeName() { return switch (scope) { case INVENTORY -> "INV"; case BACKPACK -> "PACK"; case BOTH -> "BOTH"; }; }
    private static void cycleScope() { scope = JournalUi.Scope.values()[(scope.ordinal() + 1) % 3]; }
    private static void mend() {
        var mc = Minecraft.getInstance();
        if (mc.player != null) ClientRevivalState.get(mc.player.getUUID()).ifPresent(MendUi::toggle);
    }
    private static void allocate(ClientStatDef def) {
        var stats = ClientCache.INSTANCE.getStats();
        if (stats.getUnspent() <= 0 || (def.getMaxPoints() >= 0 && stats.getAllocations().getOrDefault(def.getId(), 0) >= def.getMaxPoints())) return;
        Map<String, Integer> requested = new HashMap<>(stats.getAllocations());
        requested.merge(def.getId(), 1, Integer::sum);
        Network.INSTANCE.sendToServer(new C2SApplyStats(requested));
    }

    @SubscribeEvent public static void mouse(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() != 0 && event.getButton() != 1) return;
        Screen screen = event.getScreen();
        if (!(screen instanceof JournalInventoryScreen || backpack(screen))) return;
        Layout l = Layout.forScreen(screen);
        double x = event.getMouseX(), y = event.getMouseY();
        int curio = curioIndex(l, x, y, Minecraft.getInstance());
        var cells = curioCells(Minecraft.getInstance());
        if (curio >= 0 && curio < cells.size()) {
            var cell = cells.get(curio);
            JournalUi.clickCurio(cell.type(), cell.index(), event.getButton());
            event.setCanceled(true); return;
        }
        if (x >= l.contentX() && x < l.contentX() + 17 && y >= 152 && y < 233) {
            int row = (int) ((y - 152) / 16);
            if (row < 5) { JournalUi.clickEquipment(row, event.getButton()); event.setCanceled(true); return; }
        }
        if (event.getButton() != 0) return;
        var defs = ClientCache.INSTANCE.getDefs();
        for (int i = 0; i < Math.min(8, defs.size()); i++) {
            int bx = (i % 2 == 0 ? l.contentX() : l.secondX()) + l.columnWidth() - 17;
            int by = 54 + (i / 2) * 17;
            if (x >= bx && x < bx + 15 && y >= by && y < by + 13) { allocate(defs.get(i)); event.setCanceled(true); return; }
        }
        for (Action action : actions(l, backpack(screen))) if (action.contains(x, y)) {
            action.run().run(); event.setCanceled(true); return;
        }
    }
}
