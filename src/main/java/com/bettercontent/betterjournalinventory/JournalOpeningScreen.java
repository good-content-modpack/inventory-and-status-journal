package com.bettercontent.betterjournalinventory;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Holds the journal frame while the server opens an equipped Curios backpack. */
public final class JournalOpeningScreen extends Screen {
    public JournalOpeningScreen() { super(Component.literal("Opening backpack")); }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        JournalClient.refreshTheme();
        renderBackground(graphics);
        int x = width / 2 - 105, y = height / 2 - 25;
        graphics.fill(x, y, x + 210, y + 50, JournalClient.PAPER);
        graphics.fill(x, y, x + 210, y + 2, JournalClient.RULE);
        String title = "JOURNAL / OPENING BACKPACK";
        graphics.drawString(font, title, width / 2 - font.width(title) / 2, y + 19, JournalClient.INK, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
