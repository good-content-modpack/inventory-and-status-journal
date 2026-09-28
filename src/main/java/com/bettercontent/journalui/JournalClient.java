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
import com.relyon.configui.client.ConfigurableMainScreen;
import com.relyon.configui.client.CuriosBridge;
import com.relyon.configui.client.UiRenderer;
import com.relyon.configui.config.UIConfig;
import com.relyon.configui.model.SlotGroup;
import com.relyon.configui.model.SlotPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.InventoryMenu;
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
    private static final int INK = 0xff30483e, MUTED = 0xff776c55, PAPER = 0xffeadfc5;
    private static final int RULE = 0xffaa946c;
    private static JournalUi.Scope scope = JournalUi.Scope.INVENTORY;
    private static boolean openingPack;
    private static boolean pendingBackpackOpen;
    private static boolean pendingOpenSound;
    private static long suppressInventoryUntil;
    private static int dietScroll;
    private JournalClient() {}

    private record Action(String label, int x, int y, int width, int height, Runnable run) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + width && my >= y && my < y + height; }
    }

    private static boolean journal(Screen screen) { return screen instanceof ConfigurableMainScreen; }
    private static boolean backpack(Screen screen) { return screen instanceof BackpackScreen; }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void opening(ScreenEvent.Opening event) {
        if (Minecraft.getInstance().screen == null &&
                (event.getNewScreen() instanceof InventoryScreen || journal(event.getNewScreen()) || backpack(event.getNewScreen())))
            pendingOpenSound = true;
        if (!(event.getNewScreen() instanceof InventoryScreen || journal(event.getNewScreen())) || openingPack) return;
        if (System.currentTimeMillis() < suppressInventoryUntil) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        boolean equipped = CuriosApi.getCuriosInventory(mc.player).map(handler -> handler.getStacksHandler("back")
                .map(back -> back.getStacks().getStackInSlot(0).getItem() instanceof BackpackItem).orElse(false)).orElse(false);
        if (equipped) {
            event.setCanceled(true);
            openingPack = true;
            pendingBackpackOpen = true;
            pendingOpenSound = true;
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !pendingBackpackOpen) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            pendingBackpackOpen = false;
            openingPack = false;
            return;
        }
        if (mc.options.keyInventory.isDown()) return;
        pendingBackpackOpen = false;
        SBPPacketHandler.INSTANCE.sendToServer(new BackpackOpenMessage(0, "back", "curios"));
    }

    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (journal(screen)) {
            layoutCurios((ConfigurableMainScreen) screen);
            scope = JournalUi.Scope.INVENTORY;
        }
        if (backpack(screen)) {
            openingPack = false;
            scope = JournalUi.Scope.BACKPACK;
        }
        if ((journal(screen) || backpack(screen)) && pendingOpenSound) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.92f, 0.28f));
            pendingOpenSound = false;
        }
    }


    /** Configurable UI exposes the live Curios slots through its effective InventoryMenu. */
    static void layoutCurios(ConfigurableMainScreen screen) {
        var layout = UIConfig.current();
        if (layout == null || layout.groups == null) return;
        InventoryMenu menu = (InventoryMenu) screen.getMenu();
        Map<String, List<net.minecraft.world.inventory.Slot>> buckets = UiRenderer.bucketSlots(menu);
        var groups = layout.groups;
        var byId = new HashMap<String, SlotGroup>();
        for (SlotGroup group : groups) byId.put(group.id, group);
        List<String> ids = buckets.keySet().stream().filter(id -> id.startsWith("curios:") && !buckets.get(id).isEmpty())
                .sorted(Comparator.naturalOrder()).toList();
        int index = 0;
        for (String id : ids) {
            SlotGroup group = byId.get(id);
            if (group == null) { group = new SlotGroup(id); groups.add(group); }
            group.main = true;
            group.label = "";
            group.slots = new ArrayList<>();
            for (int i = 0; i < buckets.get(id).size(); i++, index++) {
                SlotPos pos = new SlotPos(35 + (index % 8) * 20, 305 + (index / 8) * 20);
                pos.size = 18;
                pos.visible = true;
                pos.frame = "textures/journal-slot.png";
                pos.borderColor = "#b49e77";
                group.slots.add(pos);
            }
        }
        for (SlotGroup group : groups) if (group.id.startsWith("curios:") && !ids.contains(group.id)) group.slots.clear();
        screen.resyncLayout();
    }

    @SubscribeEvent public static void closing(ScreenEvent.Closing event) {
        if (backpack(event.getScreen())) suppressInventoryUntil = System.currentTimeMillis() + 750;
    }

    @SubscribeEvent public static void render(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        boolean isJournal = journal(screen), isPack = backpack(screen);
        if (!isJournal && !isPack) return;
        GuiGraphics g = event.getGuiGraphics();
        Minecraft mc = Minecraft.getInstance();
        if (isJournal) {
            g.pose().pushPose();
            g.pose().scale(screen.width / 720f, screen.height / 450f, 1);
            renderSideContent(g, mc, 25, 505, 190, true);
            for (Action action : actions(true, screen)) drawAction(g, mc, action);
            g.pose().popPose();
        } else {
            renderBackpackPanels(g, mc, screen);
            for (Action action : actions(false, screen)) drawAction(g, mc, action);
            int margin = Math.min(25, Math.max(12, screen.width / 30));
            int column = (event.getMouseX() - margin - 8) / 20;
            int row = (event.getMouseY() - 305) / 20;
            if (event.getMouseX() >= margin + 8 && event.getMouseY() >= 305 && column >= 0 && column < 8 && row >= 0 && row < 4
                    && (event.getMouseX() - margin - 8) % 20 < 18 && (event.getMouseY() - 305) % 20 < 18) {
                int order = row * 8 + column;
                var cells = curioCells(mc);
                if (order < cells.size()) {
                    var cell = cells.get(order);
                    g.renderTooltip(mc.font, cell.stack().isEmpty() ? Component.literal(cell.type()) : cell.stack().getHoverName(),
                            event.getMouseX(), event.getMouseY());
                }
            }
        }
    }

    private static void renderBackpackPanels(GuiGraphics g, Minecraft mc, Screen screen) {
        if (screen.width < 600 || screen.height < 380) return;
        int margin = Math.min(25, Math.max(12, screen.width / 30));
        int panelWidth = Math.min(190, Math.max(145, (screen.width - 290 - margin * 2 - 20) / 2));
        int left = margin, right = screen.width - margin - panelWidth;
        panel(g, left, 25, panelWidth, screen.height - 50);
        panel(g, right, 25, panelWidth, screen.height - 50);
        renderSideContent(g, mc, left, right, panelWidth, false);
    }

    private static void panel(GuiGraphics g, int x, int y, int width, int height) {
        g.fill(x, y, x + width, y + height, 0xf0eadfc5);
        g.fill(x, y, x + width, y + 1, RULE);
        g.fill(x, y + height - 1, x + width, y + height, RULE);
        g.fill(x, y, x + 1, y + height, RULE);
        g.fill(x + width - 1, y, x + width, y + height, RULE);
    }

    private static void renderSideContent(GuiGraphics g, Minecraft mc, int left, int right, int width, boolean journal) {
        g.drawString(mc.font, "EQUIPMENT", left + 8, 35, INK, false);
        g.drawString(mc.font, "ATTRIBUTES", left + 8, 57, MUTED, false);
        renderStats(g, mc, left + 8, 70, width - 16);
        g.drawString(mc.font, "ARMOR / OFFHAND", left + 8, 193, MUTED, false);
        if (!journal) renderEquipment(g, mc, left, width);
        g.drawString(mc.font, "CURIOS", left + 8, 289, MUTED, false);
        if (!journal) renderBackpackCurios(g, mc, left, width);
        if (journal) g.drawString(mc.font, "PACK", (left + width + right) / 2 + 4, 35, INK, false);
        g.drawString(mc.font, "RECORD", right + 8, 35, INK, false);
        g.drawString(mc.font, "NUTRITION / DIET", right + 8, 57, MUTED, false);
        renderNutrition(g, mc, right + 8, 73, width - 16, 216);
        g.drawString(mc.font, "BODY / MAIMS", right + 8, 311, MUTED, false);
        renderBody(g, mc, right + 8, 327, width - 16);
    }

    private static void renderEquipment(GuiGraphics g, Minecraft mc, int x, int width) {
        if (mc.player == null) return;
        String[] armorNames = {"Head", "Chest", "Legs", "Feet"};
        for (int i = 0; i < 4; i++) {
            ItemStack stack = mc.player.getInventory().armor.get(3 - i);
            int rowY = 211 + i * 19;
            if (!stack.isEmpty()) g.renderItem(stack, x + 12, rowY);
            String label = stack.isEmpty() ? armorNames[i] + ": empty" : stack.getHoverName().getString();
            g.drawString(mc.font, mc.font.plainSubstrByWidth(label, width - 40), x + 34, rowY + 4, MUTED, false);
        }
    }

    private static void renderBackpackCurios(GuiGraphics g, Minecraft mc, int x, int width) {
        for (CurioCell cell : curioCells(mc)) {
            int i = cell.order();
            int cellX = x + 8 + (i % 8) * 20;
            int cellY = 305 + (i / 8) * 20;
            if (cellX + 18 > x + width - 6 || cellY + 18 > 384) break;
            g.fill(cellX, cellY, cellX + 18, cellY + 18, PAPER);
            g.fill(cellX, cellY, cellX + 18, cellY + 1, RULE);
            g.fill(cellX, cellY + 17, cellX + 18, cellY + 18, RULE);
            g.fill(cellX, cellY, cellX + 1, cellY + 18, RULE);
            g.fill(cellX + 17, cellY, cellX + 18, cellY + 18, RULE);
            if (!cell.stack().isEmpty()) {
                g.renderItem(cell.stack(), cellX + 1, cellY + 1);
                g.renderItemDecorations(mc.font, cell.stack(), cellX + 1, cellY + 1);
            } else g.drawCenteredString(mc.font, cell.type().substring(0, 1).toUpperCase(), cellX + 9, cellY + 5, 0xffa69778);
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

    private static void renderStats(GuiGraphics g, Minecraft mc, int x, int y, int width) {
        var snapshot = ClientCache.INSTANCE.getStats();
        g.drawString(mc.font, "Unspent: " + snapshot.getUnspent(), x, y, INK, false);
        int row = 0;
        for (ClientStatDef def : ClientCache.INSTANCE.getDefs()) {
            if (row >= 8) break;
            String name = Component.translatable(def.getNameKey()).getString();
            int points = snapshot.getAllocations().getOrDefault(def.getId(), 0);
            int lineY = y + 14 + row * 12;
            g.drawString(mc.font, mc.font.plainSubstrByWidth(name, width - 45), x, lineY, MUTED, false);
            g.drawString(mc.font, Integer.toString(points), x + width - 34, lineY, INK, false);
            if (snapshot.getUnspent() > 0 && (def.getMaxPoints() < 0 || points < def.getMaxPoints())) {
                int buttonX = x + width - 17;
                g.fill(buttonX, lineY - 2, buttonX + 14, lineY + 10, PAPER);
                g.drawCenteredString(mc.font, "+", buttonX + 7, lineY, INK);
            }
            row++;
        }
        if (row == 0) g.drawString(mc.font, "Stats syncing...", x, y + 17, MUTED, false);
    }

    private static void renderNutrition(GuiGraphics g, Minecraft mc, int x, int y, int width, int height) {
        if (!ClientMetabolicState.isReady()) { g.drawString(mc.font, "Diet syncing...", x, y, MUTED, false); return; }
        var state = ClientMetabolicState.snapshot();
        g.enableScissor(x, y, x + width, y + height);
        for (int i = 0; i < AspectIdentity.values().length; i++) {
            AspectIdentity aspect = AspectIdentity.values()[i];
            int lineY = y + i * 27 - dietScroll;
            if (lineY + 27 < y || lineY >= y + height) continue;
            float value = DietBenefits.value(state, aspect);
            String name = aspect.representative.equals("sugar") ? "Sugar" : Character.toUpperCase(aspect.representative.charAt(0)) + aspect.representative.substring(1);
            String percent = Math.round(value * 100) + "%";
            g.drawString(mc.font, name, x, lineY, INK, false);
            g.drawString(mc.font, percent, x + width - mc.font.width(percent), lineY, INK, false);
            g.fill(x, lineY + 10, x + width, lineY + 13, 0xffc7b995);
            g.fill(x, lineY + 10, x + Math.round(width * Math.max(0, Math.min(1, value))), lineY + 13, 0xff617d69);
            g.drawString(mc.font, mc.font.plainSubstrByWidth(DietBenefits.current(aspect, state), width), x, lineY + 16, MUTED, false);
        }
        g.disableScissor();
        if (AspectIdentity.values().length * 27 > height)
            g.drawString(mc.font, "Scroll for more", x, y + height + 2, MUTED, false);
    }

    private static void renderBody(GuiGraphics g, Minecraft mc, int x, int y, int width) {
        if (mc.player == null) return;
        Optional<BodyView> current = ClientRevivalState.get(mc.player.getUUID());
        if (current.isEmpty()) { g.drawString(mc.font, "Body record syncing...", x, y, MUTED, false); return; }
        var entries = MendUi.entries(current.get());
        if (entries.isEmpty()) g.drawString(mc.font, "No maims recorded", x, y, INK, false);
        for (int i = 0; i < Math.min(3, entries.size()); i++) {
            var entry = entries.get(i);
            g.drawString(mc.font, mc.font.plainSubstrByWidth(entry.region() + " / " + entry.type() + " ×" + entry.count(), width),
                    x, y + i * 14, INK, false);
        }
        g.fill(x - 1, y + 53, x + width + 1, y + 69, 0xff40564a);
        MendUi.progress(g, mc.font, current.get(), x, y + 55, width);
    }

    private static List<Action> actions(boolean isJournal, Screen screen) {
        List<Action> result = new ArrayList<>();
        int left, right, width;
        if (isJournal) {
            left = 25; right = 505; width = 190;
            packActions(result, 239, 345, true);
        } else {
            if (screen.width < 600 || screen.height < 380) return result;
            int margin = Math.min(25, Math.max(12, screen.width / 30));
            width = Math.min(190, Math.max(145, (screen.width - 290 - margin * 2 - 20) / 2));
            left = margin; right = screen.width - margin - width;
            packActions(result, (screen.width - 242) / 2, screen.height - 70, false);
        }
        result.add(new Action("DETAILS", left + width - 72, 52, 62, 17, () -> Minecraft.getInstance().setScreen(new StatsScreen())));
        result.add(new Action("STANCES", left + 8, 396, 82, 18, () -> { if (ModList.get().isLoaded("epicfight")) Minecraft.getInstance().setScreen(new StyleScreen()); }));
        result.add(new Action("MEND", right + width - 76, 397, 66, 18, JournalClient::mend));
        return result;
    }

    private static void packActions(List<Action> actions, int x, int y, boolean journal) {
        int h = 18;
        if (!journal) {
            actions.add(new Action("SCOPE: " + scopeName(), x, y, 75, h, JournalClient::cycleScope)); x += 79;
        }
        actions.add(new Action("SORT", x, y, 46, h, () -> JournalUi.send(JournalUi.Kind.SORT, scope)));
        actions.add(new Action("QUICK STACK", x + 50, y, 88, h, () -> JournalUi.send(JournalUi.Kind.STACK, scope)));
        int secondX = journal ? x : x - 79;
        actions.add(new Action("TRASH CURSOR", secondX, y + 24, 108, h, () -> JournalUi.send(JournalUi.Kind.TRASH, scope)));
        actions.add(new Action("UNDO", secondX + 112, y + 24, 50, h, () -> JournalUi.send(JournalUi.Kind.RESTORE, scope)));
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
    private static void drawAction(GuiGraphics g, Minecraft mc, Action action) {
        g.fill(action.x(), action.y(), action.x() + action.width(), action.y() + action.height(), PAPER);
        g.fill(action.x(), action.y(), action.x() + action.width(), action.y() + 1, RULE);
        g.fill(action.x(), action.y() + action.height() - 1, action.x() + action.width(), action.y() + action.height(), RULE);
        g.drawCenteredString(mc.font, action.label(), action.x() + action.width() / 2, action.y() + (action.height() - 8) / 2, INK);
    }

    @SubscribeEvent public static void mouse(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() != 0 && event.getButton() != 1) return;
        Screen screen = event.getScreen();
        boolean isJournal = journal(screen);
        if (!isJournal && !backpack(screen)) return;
        double x = event.getMouseX(), y = event.getMouseY();
        if (isJournal) { x *= 720d / screen.width; y *= 450d / screen.height; }
        int left = isJournal ? 25 : Math.min(25, Math.max(12, screen.width / 30));
        int panelWidth = isJournal ? 190 : Math.min(190, Math.max(145, (screen.width - 290 - left * 2 - 20) / 2));
        if (!isJournal && x >= left + 8 && x < left + panelWidth - 6 && y >= 305 && y < 385) {
            int column = (int) (x - left - 8) / 20;
            int row = (int) (y - 305) / 20;
            if ((x - left - 8) % 20 < 18 && (y - 305) % 20 < 18 && column < 8) {
                int order = row * 8 + column;
                var cells = curioCells(Minecraft.getInstance());
                if (order < cells.size()) {
                    var cell = cells.get(order);
                    JournalUi.clickCurio(cell.type(), cell.index(), event.getButton());
                    event.setCanceled(true);
                    return;
                }
            }
        }
        if (event.getButton() != 0) return;
        if (x >= left + panelWidth - 25 && x < left + panelWidth - 7 && y >= 81 && y < 177) {
            int row = (int) ((y - 81) / 12);
            var defs = ClientCache.INSTANCE.getDefs();
            if (row < defs.size() && row < 8) { allocate(defs.get(row)); event.setCanceled(true); return; }
        }
        for (Action action : actions(isJournal, screen)) if (action.contains(x, y)) {
            action.run().run(); event.setCanceled(true); return;
        }
    }

    @SubscribeEvent public static void scroll(ScreenEvent.MouseScrolled.Pre event) {
        Screen screen = event.getScreen();
        boolean isJournal = journal(screen);
        if (!isJournal && !backpack(screen)) return;
        double x = event.getMouseX(), y = event.getMouseY();
        if (isJournal) { x *= 720d / screen.width; y *= 450d / screen.height; }
        int margin = isJournal ? 25 : Math.min(25, Math.max(12, screen.width / 30));
        int width = isJournal ? 190 : Math.min(190, Math.max(145, (screen.width - 290 - margin * 2 - 20) / 2));
        int right = isJournal ? 505 : screen.width - margin - width;
        if (x < right + 8 || x > right + width - 8 || y < 73 || y > 289) return;
        dietScroll = Math.max(0, Math.min(Math.max(0, AspectIdentity.values().length * 27 - 216),
                dietScroll + (event.getScrollDelta() < 0 ? 27 : -27)));
        event.setCanceled(true);
    }
}
