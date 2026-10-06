package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.mixin.SlotPositionAccessor;
import com.bettercontent.betterdeathsdoor.client.ClientRevivalInput;
import com.bettercontent.betterdeathsdoor.network.BodyActionPacket;
import com.bettercontent.betterdeathsdoor.network.RevivalNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.common.inventory.CurioSlot;

/**
 * The journal inventory screen: a themed presentation over {@link JournalMenu}.
 * Every cell is a real menu slot, so all interaction semantics — pickup, split,
 * drag, shift-click, number keys, throw, recipe book — are exactly vanilla.
 * This class only positions slots onto the journal page and paints the paper
 * chrome. Nothing scrolls: the bag grid is sized to the equipped bag.
 */
public final class JournalInventoryScreen extends EffectRenderingInventoryScreen<JournalMenu>
    implements RecipeUpdateListener, JournalResultOverlay {
    private static final ResourceLocation RECIPE_BUTTON_LOCATION = new ResourceLocation("textures/gui/recipe_button.png");
    private static int BORDER = 0xff987750;
    private static int PAPER = 0xff182b26;
    private static int SLOT = 0xff263a30;
    private static int INK = 0xfff4e6c7;

    private final RecipeBookComponent recipeBookComponent = new RecipeBookComponent();
    private boolean widthTooNarrow;
    private boolean bodyViewOpened;

    public JournalInventoryScreen(JournalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 218;
    }

    @Override
    protected void init() {
        this.imageWidth = JournalClient.centerWidth(this);
        this.imageHeight = JournalClient.centerLayout(this).height();
        super.init();
        this.topPos = JournalClient.centerTop(this);
        this.widthTooNarrow = this.width < 420;
        this.recipeBookComponent.init(this.width, this.height, this.minecraft, this.widthTooNarrow, (RecipeBookMenu<?>) this.menu);
        this.addRenderableWidget(new ImageButton(this.leftPos + this.imageWidth - 24, this.topPos + 4, 20, 18, 0, 0, 19,
            RECIPE_BUTTON_LOCATION, button -> {
                this.recipeBookComponent.toggleVisibility();
                button.setPosition(this.leftPos + this.imageWidth - 24, this.topPos + 4);
            }));
        this.addWidget(this.recipeBookComponent);
        positionSlots();
        if (!bodyViewOpened) { ClientRevivalInput.openOwnBody(); bodyViewOpened = true; }
    }

    private void positionSlots() {
        var layout = JournalClient.centerLayout(this);
        int hotbarX = hotbarX();
        int armorX = JournalClient.equipmentArmorX(imageWidth);
        int craftX = JournalClient.equipmentCraftX(imageWidth);
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            int x = -2000, y = -2000;
            if (JournalClient.showInventory(this)) {
                if (i == JournalMenu.RESULT) { x = craftX + 40; y = layout.craftY() + 10; }
                else if (i >= JournalMenu.CRAFT_START && i < JournalMenu.HOTBAR_START) {
                    int input = i - JournalMenu.CRAFT_START;
                    x = craftX + (input % 2) * 20;
                    y = layout.craftY() + (input / 2) * 20;
                } else if (i >= JournalMenu.HOTBAR_START && i < JournalMenu.BAG_START) {
                    x = hotbarX + (i - JournalMenu.HOTBAR_START) * 20;
                    y = layout.hotbarY();
                } else if (i >= JournalMenu.BAG_START && i < JournalMenu.ARMOR_START) {
                    int bagIndex = i - JournalMenu.BAG_START;
                    if (bagIndex < bagCapacity()) {
                        int columns = JournalClient.BAG_COLUMNS;
                        x = bagGridLeft() + (bagIndex % columns) * 20;
                        y = bagGridTop() + (bagIndex / columns) * 20;
                    }
                } else if (i >= JournalMenu.ARMOR_START && i < JournalMenu.OFFHAND) {
                    int armor = i - JournalMenu.ARMOR_START;
                    x = armorX + (armor % 2) * 20;
                    y = layout.craftY() + (armor / 2) * 20;
                } else if (i == JournalMenu.OFFHAND) {
                    x = hotbarX + 193;
                    y = layout.hotbarY();
                } else if (i >= JournalMenu.CURIOS_START && slot instanceof CurioSlot) {
                    int curio = i - JournalMenu.CURIOS_START;
                    x = leftPos + JournalClient.equipmentCuriosX(imageWidth) + (curio % 4) * 20;
                    y = JournalClient.centerTop(this) + layout.curiosY() + (curio / 4) * 20;
                }
            }
            ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
            ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
        }
    }

    /** Active storage cells of the currently equipped bag (the block is fixed-size). */
    private int bagCapacity() {
        var bag = minecraft == null ? null : EquippedBackpackView.of(minecraft.player);
        return bag == null ? 0 : Math.min(bag.storageSlots(), JournalMenu.BAG_COUNT);
    }

    @Override
    public void removed() {
        bodyViewOpened = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.getConnection() != null)
            RevivalNetwork.CHANNEL.sendToServer(new BodyActionPacket(mc.player.getUUID(), BodyActionPacket.CLOSE));
        super.removed();
    }

    @Override
    public void containerTick() {
        super.containerTick();
        this.recipeBookComponent.tick();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        BORDER = JournalClient.RULE; PAPER = JournalClient.PAPER;
        SLOT = JournalClient.FIELD; INK = JournalClient.INK;
        if (!JournalClient.showInventory(this) && !JournalClient.showTools(this)) return;
        int x = leftPos, y = topPos;
        var layout = JournalClient.centerLayout(this);
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PAPER);
        graphics.fill(x, y, x + imageWidth, y + 2, BORDER);
        graphics.fill(x, y + imageHeight - 2, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x, y, x + 2, y + imageHeight, BORDER);
        graphics.fill(x + imageWidth - 2, y, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x + 12, y + 20, x + imageWidth - 12, y + 21, BORDER);
        if (JournalClient.showTools(this)) return;
        graphics.fill(x + 12, y + layout.hotbarY() - 18, x + imageWidth - 12, y + layout.hotbarY() - 17, BORDER);
        graphics.fill(x + 12, y + layout.craftY() - 18, x + imageWidth - 12, y + layout.craftY() - 17, BORDER);
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (slot.x < 0 || slot.y < 0) continue;
            int sx = x + slot.x - 1, sy = y + slot.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, BORDER);
            graphics.fill(sx + 2, sy + 2, sx + 16, sy + 16,
                i >= JournalMenu.ARMOR_START && i <= JournalMenu.OFFHAND ? JournalClient.equipmentSlotFill() : SLOT);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!JournalClient.showInventory(this) && !JournalClient.showTools(this)) return;
        graphics.drawString(font, "INVENTORY / EQUIPMENT", 12, 8, INK, false);
        if (JournalClient.showTools(this)) return;
        var layout = JournalClient.centerLayout(this);
        graphics.drawString(font, "HOTBAR", hotbarX(), layout.hotbarY() - 13, INK, false);
        graphics.drawString(font, "CRAFT", JournalClient.equipmentCraftX(imageWidth), layout.craftY() - 13, INK, false);
        graphics.drawString(font, "ARMOR", JournalClient.equipmentArmorX(imageWidth), layout.craftY() - 13, INK, false);
        if (bagCapacity() > 0)
            graphics.drawString(font, "BACKPACK / " + bagCapacity() + " SLOTS",
                leftPos + 16, bagGridTop() - 15, INK, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        if (this.recipeBookComponent.isVisible() && this.widthTooNarrow) {
            this.renderBg(graphics, partialTick, mouseX, mouseY);
            this.recipeBookComponent.render(graphics, mouseX, mouseY, partialTick);
        } else {
            this.recipeBookComponent.render(graphics, mouseX, mouseY, partialTick);
            super.render(graphics, mouseX, mouseY, partialTick);
            this.recipeBookComponent.renderGhostRecipe(graphics, this.leftPos, this.topPos, false, partialTick);
        }
        this.renderTooltip(graphics, mouseX, mouseY);
        this.recipeBookComponent.renderTooltip(graphics, this.leftPos, this.topPos, mouseX, mouseY);
    }

    @Override
    public void slotClicked(Slot slot, int slotId, int button, ClickType type) {
        super.slotClicked(slot, slotId, button, type);
        this.recipeBookComponent.slotClicked(slot);
    }

    @Override public void recipesUpdated() { this.recipeBookComponent.recipesUpdated(); }
    @Override public RecipeBookComponent getRecipeBookComponent() { return this.recipeBookComponent; }

    /**
     * Some screen overlays render after the menu slots and hide the result
     * stack. JournalClient re-stamps it after every overlay while retaining the
     * menu's normal vanilla click logic.
     */
    @Override
    public void betterjournalinventory$drawCraftResultOnTop(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!JournalClient.showInventory(this)) return;
        Slot result = menu.getSlot(JournalMenu.RESULT);
        if (result.x < 0 || result.y < 0 || !result.hasItem()) return;
        int x = leftPos + result.x, y = topPos + result.y;
        if (!menu.getCarried().isEmpty() && mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) return;
        graphics.renderItem(result.getItem(), x, y);
        graphics.renderItemDecorations(font, result.getItem(), x, y);
    }

    private int hotbarX() { return (imageWidth - 206) / 2; }
    private int bagGridLeft() { return (imageWidth - JournalClient.BAG_COLUMNS * 20) / 2 + 1; }
    private int bagGridTop() { return topPos + JournalClient.centerLayout(this).storageY(); }
}
