package com.bettercontent.betterjournalinventory;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Holds the journal frame while the server opens an equipped Curios backpack. */
public final class JournalOpeningScreen extends Screen {
    public JournalOpeningScreen() { super(Component.literal("Opening backpack")); }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int x = width / 2 - 105, y = height / 2 - 25;
        graphics.fill(x, y, x + 210, y + 50, 0xffeadfc5);
        graphics.fill(x, y, x + 210, y + 2, 0xffa88d5f);
        graphics.drawCenteredString(font, "JOURNAL / OPENING BACKPACK", width / 2, y + 19, 0xff254637);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
