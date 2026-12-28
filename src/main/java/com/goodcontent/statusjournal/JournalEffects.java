package com.goodcontent.statusjournal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraftforge.client.extensions.common.IClientMobEffectExtensions;
import java.util.ArrayList;
import java.util.List;

/** Essential, read-only native-effect presentation. Separate backpacks never enter this host. */
final class JournalEffects {
    record View(List<MobEffectInstance> effects, JournalEffectLayout layout, int screenHeight) {}
    private static int firstRow, tooltipPage;
    private static Screen subject;
    private static Object playerSubject;
    static void clear() { firstRow = 0; tooltipPage = 0; subject = null; playerSubject = null; }
    static View snapshot(Screen screen, JournalPanelLayout panels) {
        var mc = Minecraft.getInstance();
        var effects = mc.player == null ? List.<MobEffectInstance>of() : mc.player.getActiveEffects().stream()
            .filter(effect -> IClientMobEffectExtensions.of(effect).isVisibleInInventory(effect)).sorted().toList();
        int left = panels.record().right() + JournalPanelLayout.GAP;
        int right = panels.emi().x() - JournalPanelLayout.GAP;
        var layout = JournalEffectLayout.fit(screen.width, left, right, occupiedTop(screen, left, right), effects.size());
        if (subject != screen || playerSubject != mc.player) { firstRow = 0; tooltipPage = 0; }
        subject = screen; playerSubject = mc.player;
        if (layout.mode() == JournalEffectLayout.Mode.ROWS)
            firstRow = Math.max(0, Math.min(firstRow, layout.maxScroll(effects.size())));
        return new View(effects, layout, screen.height);
    }
    static int occupiedTop(Screen screen, int left, int right) {
        int top = NativeScreenBounds.occupiedTop((AbstractContainerScreen<?>) screen);
        // Recipe-book origin is independent of the native main frame; include its upper edge.
        if (screen instanceof net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener recipe
                && recipe.getRecipeBookComponent().isVisible())
            top = Math.min(top, (screen.height - 166) / 2);
        // Native controls can protrude above the main frame (Quark, Curios, other integrations).
        for (var child : screen.children()) if (child instanceof AbstractWidget widget && widget.visible
                && widget.getX() < right && widget.getX() + widget.getWidth() > left)
            top = Math.min(top, widget.getY());
        return Math.min(screen.height, top);
    }
    static boolean scroll(View view, double x, double y, double amount) {
        if (!contains(view, x, y) || amount == 0) return false;
        if (view.layout().mode() == JournalEffectLayout.Mode.ROWS) {
            int max = view.layout().maxScroll(view.effects().size());
            if (max == 0) return false;
            int before = firstRow;
            firstRow = Math.max(0, Math.min(max, firstRow - (int) Math.signum(amount)));
            return firstRow != before;
        }
        if (view.layout().mode() == JournalEffectLayout.Mode.UNSUPPORTED) return pageBy(view, 0, 1, amount);
        int icon = ((int) (x - view.layout().box().x())) / JournalEffectLayout.ICON;
        return icon >= iconCount(view) && pageBy(view, iconCount(view), 0, amount);
    }
    static boolean contains(View view, double x, double y) {
        return view.layout().mode() != JournalEffectLayout.Mode.EMPTY && view.layout().box().contains(x, y);
    }
    static void draw(GuiGraphics g, Screen screen, View view) {
        var mc = Minecraft.getInstance(); var layout = view.layout(); var box = layout.box();
        if (layout.mode() == JournalEffectLayout.Mode.EMPTY || box.height() == 0) return;
        if (layout.mode() == JournalEffectLayout.Mode.UNSUPPORTED) {
            g.fill(box.x(), box.y(), box.right(), box.y() + box.height(), JournalClient.PAPER);
            String notice = Component.translatable("journal.status_journal.effects_no_room").getString();
            g.drawString(mc.font, mc.font.width(notice) <= box.width() ? notice : "!", box.x(), box.y() + 4, JournalClient.INK, false);
            return;
        }
        g.enableScissor(box.x(), box.y(), box.right(), box.y() + box.height());
        try {
            g.fill(box.x(), box.y(), box.right(), box.y() + box.height(), JournalClient.PAPER);
            if (layout.mode() == JournalEffectLayout.Mode.ROWS) {
                for (int row = 0; row < layout.capacity(); row++) {
                    var effect = view.effects().get(firstRow + row); int y = box.y() + row * JournalEffectLayout.ROW;
                    icon(g, screen, effect, box.x(), y + 3);
                    var extension = IClientMobEffectExtensions.of(effect);
                    if (!(screen instanceof EffectRenderingInventoryScreen<?> host)
                            || !extension.renderInventoryText(effect, host, g, box.x(), y - 5, 0)) {
                        g.drawString(mc.font, mc.font.plainSubstrByWidth(name(effect).getString(), Math.max(1, box.width() - 24)), box.x() + 22, y + 2, JournalClient.INK, false);
                        g.drawString(mc.font, MobEffectUtil.formatDuration(effect, 1), box.x() + 22, y + 13, JournalClient.MUTED, false);
                    }
                }
                if (layout.maxScroll(view.effects().size()) > 0)
                    g.drawString(mc.font, "↕", box.right() - 7, box.y(), JournalClient.MUTED, false);
            } else {
                int shown = iconCount(view);
                for (int i = 0; i < shown; i++) icon(g, screen, view.effects().get(i), box.x() + i * JournalEffectLayout.ICON, box.y());
                if (shown < view.effects().size()) g.drawString(mc.font, "+", box.x() + shown * JournalEffectLayout.ICON + 5, box.y() + 5, JournalClient.INK, false);
            }
        } finally { g.disableScissor(); }
    }
    private static int iconCount(View view) {
        int capacity = view.layout().capacity();
        return Math.min(view.effects().size(), view.effects().size() > capacity ? capacity - 1 : capacity);
    }
    private static void icon(GuiGraphics g, Screen screen, MobEffectInstance effect, int x, int y) {
        var extension = IClientMobEffectExtensions.of(effect);
        // Forge's hook receives rowY and positions its 18px icon seven pixels below it.
        if (!(screen instanceof EffectRenderingInventoryScreen<?> host)
                || !extension.renderInventoryIcon(effect, host, g, x, y - 7, 0))
            g.blit(x, y, 0, 18, 18, Minecraft.getInstance().getMobEffectTextures().get(effect.getEffect()));
    }
    static Component name(MobEffectInstance effect) {
        var name = effect.getEffect().getDisplayName().copy();
        if (effect.getAmplifier() > 0) name.append(" ").append(effect.getAmplifier() < 10
            ? Component.translatable("enchantment.level." + (effect.getAmplifier() + 1))
            : Component.literal(Integer.toString(effect.getAmplifier() + 1)));
        return name;
    }
    static void tooltip(GuiGraphics g, View view, int x, int y) {
        if (!contains(view, x, y)) return;
        var layout = view.layout(); var box = layout.box();
        List<Component> lines = new ArrayList<>();
        if (layout.mode() == JournalEffectLayout.Mode.ROWS) {
            int index = firstRow + (y - box.y()) / JournalEffectLayout.ROW;
            describe(lines, view.effects().get(index));
        } else if (layout.mode() == JournalEffectLayout.Mode.ICONS) {
            int index = (x - box.x()) / JournalEffectLayout.ICON, shown = iconCount(view);
            if (index < shown) describe(lines, view.effects().get(index));
            else if (index == shown) appendPage(lines, view, shown);
        } else {
            lines.add(Component.translatable("journal.status_journal.effects_no_room"));
            appendPage(lines, view, 0);
        }
        if (!lines.isEmpty()) g.renderComponentTooltip(Minecraft.getInstance().font, lines, x, y);
    }
    static void tooltipAll(GuiGraphics g, View view, int x, int y, List<Component> header) {
        List<Component> lines = new ArrayList<>(header);
        appendPage(lines, view, 0);
        if (!lines.isEmpty()) g.renderComponentTooltip(Minecraft.getInstance().font, lines, x, y);
    }
    static boolean scrollAll(View view, int headerSize, double amount) { return pageBy(view, 0, headerSize, amount); }
    private static boolean pageBy(View view, int start, int headerSize, double amount) {
        if (amount == 0) return false;
        var page = page(view, start, headerSize, tooltipPage);
        if (page.count() <= 1) return false;
        tooltipPage = page(view, start, headerSize, page.index() - (int) Math.signum(amount)).index();
        return tooltipPage != page.index();
    }
    private static void appendPage(List<Component> lines, View view, int start) {
        var page = page(view, start, lines.size(), tooltipPage);
        for (int i = page.from(); i < page.to(); i++) describe(lines, view.effects().get(start + i));
        if (page.count() > 1) lines.add(Component.translatable("journal.status_journal.effect_pages", page.index() + 1, page.count()));
    }
    private static EffectTooltipPage page(View view, int start, int headerSize, int requested) {
        return EffectTooltipPage.select(view.effects().size() - start, requested, view.screenHeight(),
                Minecraft.getInstance().font.lineHeight, headerSize);
    }
    private static void describe(List<Component> lines, MobEffectInstance effect) {
        lines.add(name(effect).copy().append(" — ").append(MobEffectUtil.formatDuration(effect, 1)));
    }
    private JournalEffects() {}
}
