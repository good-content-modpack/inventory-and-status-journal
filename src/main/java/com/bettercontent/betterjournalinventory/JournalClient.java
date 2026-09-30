package com.bettercontent.betterjournalinventory;

import com.bettercontent.bettercompatfixes.compat.epicfight.StyleScreen;
import com.bettercontent.betterdeathsdoor.client.ClientRevivalState;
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
    private static long pendingSince;
    private static boolean pendingSent;
    private static boolean pendingSound;

    private JournalClient() {}
    private record Action(String label, int x, int y, int width, int height, Runnable run) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + width && my >= y && my < y + height; }
    }
    static boolean owned(Screen screen) { return screen instanceof JournalInventoryScreen || screen instanceof BackpackScreen || screen instanceof JournalOpeningScreen; }
    private static boolean backpack(Screen screen) { return screen instanceof BackpackScreen; }
    private record Layout(int x, int y, int width, int height, int centerX, int centerWidth, int emiX, int emiWidth) {
        static Layout forScreen(Screen screen) {
            int centerWidth = 218;
            int gap = 8;
            int sideWidth = Math.max(94, (screen.width - centerWidth - 2 * gap - 8) / 2);
            int centerX = (screen.width - centerWidth) / 2;
            return new Layout(4, 8, sideWidth, screen.height - 8, centerX, centerWidth,
                centerX + centerWidth + gap, sideWidth);
        }
        int contentX() { return x + 12; }
        int innerWidth() { return width - 24; }
        int columnWidth() { return (innerWidth() - 10) / 2; }
        int secondX() { return contentX() + columnWidth() + 10; }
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
            pendingSound = true;
            event.setNewScreen(new JournalInventoryScreen(mc.player));
        } else if (backpack(next)) {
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
        g.fill(l.emiX() + 12, l.y() + 29, l.emiX() + l.emiWidth() - 12, l.y() + 53, GREEN);
        renderJournal(g, mc, l, backpack(screen));
        g.drawString(mc.font, "INDEX / EMI", l.emiX() + 10, l.y() + 9, INK, false);
    }
    @SubscribeEvent public static void render(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof JournalInventoryScreen || backpack(screen))) return;
        var mc = Minecraft.getInstance();
        var g = event.getGuiGraphics();
        Layout l = Layout.forScreen(screen);
        if (!backpack(screen)) {
            g.drawString(mc.font, "CURIOS", l.centerX() + 12, l.y() + 262, INK, false);
            renderCurios(g, mc, l);
            for (Action action : actions(l, false)) drawAction(g, mc, action);
            renderCurioTooltip(g, mc, l, event.getMouseX(), event.getMouseY());
        }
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
        int x = l.contentX();
        g.drawString(mc.font, "RECORD", x, l.y() + 9, INK, false);
        divider(g, l, l.y() + 25);
        g.drawString(mc.font, "RPG STATS", x, l.y() + 34, INK, false);
        var stats = ClientCache.INSTANCE.getStats();
        g.drawString(mc.font, "Unspent " + stats.getUnspent() + "  ·  Peak " + stats.getLifePeak(), x, l.y() + 49, MUTED, false);
        renderStats(g, mc, l);
        divider(g, l, l.y() + 152);
        g.drawString(mc.font, "HEALTH", x, l.y() + 161, INK, false);
        renderBody(g, mc, x, l.y() + 177, l.innerWidth());
        divider(g, l, l.y() + 236);
        g.drawString(mc.font, "NUTRITION", x, l.y() + 245, INK, false);
        renderNutrition(g, mc, l);
    }
    private static void renderStats(GuiGraphics g, Minecraft mc, Layout l) {
        var stats = ClientCache.INSTANCE.getStats();
        var defs = ClientCache.INSTANCE.getDefs();
        for (int i = 0; i < Math.min(8, defs.size()); i++) {
            var def = defs.get(i);
            int col = i % 2, row = i / 2;
            int x = l.contentX() + col * (l.columnWidth() + 10), y = l.y() + 65 + row * 15;
            String name = Component.translatable(def.getNameKey()).getString();
            int points = stats.getAllocations().getOrDefault(def.getId(), 0);
            int color = 0xff805d3f + (i % 4) * 0x000b1204;
            g.fill(x, y - 2, x + 14, y + 12, FIELD);
            g.fill(x, y - 2, x + 14, y - 1, RULE);
            g.drawCenteredString(mc.font, name.substring(0, 1).toUpperCase(), x + 7, y, color);
            g.drawString(mc.font, Integer.toString(points), x + 18, y, INK, false);
        }
        if (defs.isEmpty()) g.drawString(mc.font, "Stats syncing...", l.contentX(), l.y() + 66, MUTED, false);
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
        g.drawString(mc.font, maims + (maims == 1 ? " maim" : " maims"), x, y, maims > 0 ? 0xff9a4b42 : INK, false);
        String estimate = maims == 0 ? "No mend needed" : "Mend ~" + Math.round(body.treatmentSeconds() * maims) + "s";
        g.drawString(mc.font, estimate, x, y + 14, MUTED, false);
    }
    private static void renderNutrition(GuiGraphics g, Minecraft mc, Layout l) {
        if (!ClientMetabolicState.isReady()) { g.drawString(mc.font, "Diet syncing...", l.contentX(), l.y() + 262, MUTED, false); return; }
        var state = ClientMetabolicState.snapshot();
        var aspects = AspectIdentity.values();
        for (int i = 0; i < aspects.length; i++) {
            var aspect = aspects[i];
            int x = i % 2 == 0 ? l.contentX() : l.secondX(), y = l.y() + 264 + (i / 2) * 17;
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
        int columns = 10;
        int rows = Math.max(1, (cells.size() + columns - 1) / columns);
        int gap = 3;
        int rowHeight = Math.max(16, Math.min(19, 80 / rows));
        for (CurioCell cell : cells) {
            int x = l.centerX() + 12 + (cell.order() % columns) * (16 + gap), y = l.y() + 278 + (cell.order() / columns) * rowHeight;
            if (y + 16 > l.y() + l.height() - 106) break;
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
        int columns = 10;
        int rows = Math.max(1, (cells.size() + columns - 1) / columns);
        int gap = 3;
        int rowHeight = Math.max(16, Math.min(19, 80 / rows));
        for (int i = 0; i < cells.size(); i++) {
            int x = l.centerX() + 12 + (i % columns) * (16 + gap), y = l.y() + 278 + (i / columns) * rowHeight;
            if (mx >= x && mx < x + 16 && my >= y && my < y + 16) return i;
        }
        return -1;
    }
    private static List<Action> actions(Layout l, boolean hasBag) {
        int x = l.centerX() + 8, y = l.y() + l.height() - 140;
        List<Action> actions = new ArrayList<>();
        actions.add(new Action("STATS", l.contentX(), l.y() + 129, 63, 18, () -> Minecraft.getInstance().setScreen(new StatsScreen())));
        actions.add(new Action("PLAN", l.contentX() + 68, l.y() + 129, 63, 18,
            () -> Minecraft.getInstance().setScreen(new AutoAllocationScreen(Minecraft.getInstance().screen))));
        actions.add(new Action("MEND", l.contentX(), l.y() + 207, 65, 18, JournalClient::mend));
        actions.add(new Action("STANCES", l.contentX(), l.y() + 341, 76, 18,
            () -> { if (ModList.get().isLoaded("epicfight")) Minecraft.getInstance().setScreen(new StyleScreen()); }));
        actions.add(new Action("SORT", x, y, 62, 18, () -> JournalUi.send(JournalUi.Kind.SORT, scope)));
        actions.add(new Action("STACK", x + 66, y, 62, 18, () -> JournalUi.send(JournalUi.Kind.STACK, scope)));
        actions.add(new Action(hasBag ? scopeName() : "HOTBAR", x + 132, y, 70, 18, () -> { if (hasBag) cycleScope(); }));
        y += 22;
        actions.add(new Action("TRASH CURSOR", x, y, 119, 18, () -> JournalUi.send(JournalUi.Kind.TRASH, scope)));
        actions.add(new Action("UNDO", x + 123, y, 79, 18, () -> JournalUi.send(JournalUi.Kind.RESTORE, scope)));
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
        if (x >= l.emiX() && x < l.emiX() + l.emiWidth() && y >= l.y() && y < l.y() + l.height()) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f, 0.24f));
            return;
        }
        if (backpack(screen)) return;
        int curio = curioIndex(l, x, y, Minecraft.getInstance());
        var cells = curioCells(Minecraft.getInstance());
        if (curio >= 0 && curio < cells.size()) {
            var cell = cells.get(curio);
            JournalUi.clickCurio(cell.type(), cell.index(), event.getButton());
            event.setCanceled(true); return;
        }
        if (event.getButton() != 0) return;
        var defs = ClientCache.INSTANCE.getDefs();
        for (int i = 0; i < Math.min(8, defs.size()); i++) {
            int bx = l.contentX() + (i % 2) * (l.columnWidth() + 10);
            int by = l.y() + 63 + (i / 2) * 15;
            if (x >= bx && x < bx + 14 && y >= by && y < by + 14) { allocate(defs.get(i)); event.setCanceled(true); return; }
        }
        for (Action action : actions(l, backpack(screen))) if (action.contains(x, y)) {
            action.run().run(); event.setCanceled(true); return;
        }
    }
}
