package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.mixin.SlotPositionAccessor;
import com.bettercontent.betterjournalinventory.core.JournalPacking;
import com.bettercontent.betterjournalinventory.core.StoragePages;
import com.bettercontent.betterjournalinventory.core.StorageIntent;
import com.bettercontent.betterdeathsdoor.client.ClientRevivalInput;
import com.bettercontent.betterdeathsdoor.network.BodyActionPacket;
import com.bettercontent.betterdeathsdoor.network.RevivalNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Button;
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
 * chrome. The frame grows within the viewport, then pages real storage slots without changing
 * any logical slot IDs or active flags. Storage never scrolls or changes the global GUI scale.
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
    private final StoragePages storagePages = new StoragePages();
    private Button previousPage, nextPage;
    private ImageButton recipeButton;
    private final StorageIntent storageIntent = new StorageIntent();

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
        recipeButton = this.addRenderableWidget(new ImageButton(this.leftPos + this.imageWidth - 24, this.topPos + 4, 20, 18, 0, 0, 19,
            RECIPE_BUTTON_LOCATION, button -> this.recipeBookComponent.toggleVisibility()));
        previousPage = this.addRenderableWidget(Button.builder(Component.literal("<"), button -> changeStoragePage(-1))
            .bounds(0, 0, 16, 16).build());
        nextPage = this.addRenderableWidget(Button.builder(Component.literal(">"), button -> changeStoragePage(1))
            .bounds(0, 0, 16, 16).build());
        this.addWidget(this.recipeBookComponent);
        positionSlots();
        if (!bodyViewOpened) { ClientRevivalInput.openOwnBody(); bodyViewOpened = true; }
    }

    private void positionSlots() {
        var layout = JournalClient.centerLayout(this);
        int oldFirst = storagePages.first();
        StorageBinding oldBinding = presentationBinding;
        storagePages.configure(menu.binding(), menu.bagCount(), layout.pageSize());
        presentationBinding = menu.binding();
        int frameWidth = JournalClient.centerWidth(this), frameTop = JournalClient.centerTop(this);
        boolean changedGeometry = !java.util.Objects.equals(presentationLayout, layout)
            || this.imageWidth != frameWidth || this.leftPos != (width - frameWidth) / 2 || this.topPos != frameTop;
        if (!java.util.Objects.equals(oldBinding, presentationBinding) || oldFirst != storagePages.first() || changedGeometry)
            storageIntent.clear();
        if (oldFirst != storagePages.first() || !java.util.Objects.equals(oldBinding, presentationBinding) || changedGeometry)
            clearPresentationInput();
        presentationLayout = layout;
        this.imageWidth = frameWidth;
        this.imageHeight = layout.height();
        this.leftPos = (width - imageWidth) / 2;
        this.topPos = JournalClient.centerTop(this);
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            int x = -2000, y = -2000;
            if (JournalClient.showInventory(this)) {
                JournalPacking.Cell cell = null;
                if (i == JournalMenu.RESULT) cell = layout.result();
                else if (i >= JournalMenu.CRAFT_START && i < JournalMenu.HOTBAR_START)
                    cell = layout.input(i - JournalMenu.CRAFT_START);
                else if (i >= JournalMenu.HOTBAR_START && i < menu.bagStart())
                    cell = layout.hotbar(i - JournalMenu.HOTBAR_START);
                else if (i >= menu.bagStart() && i < menu.armorStart())
                    cell = layout.bagOnPage(i - menu.bagStart(), storagePages.first());
                else if (i >= menu.armorStart() && i < menu.offhandSlot())
                    cell = layout.armor(i - menu.armorStart());
                else if (i == menu.offhandSlot()) cell = layout.offhand();
                else if (i >= menu.curiosStart() && slot instanceof CurioSlot)
                    cell = layout.curio(i - menu.curiosStart());
                if (cell != null) { x = cell.x(); y = cell.y(); }
            }
            ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
            ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
        }
        updatePresentationButtons(layout);
    }

    private StorageBinding presentationBinding;
    private JournalPacking.Layout presentationLayout;
    private int bagCapacity() { return menu.bagCount(); }
    public int storagePage() { return storagePages.page(); }
    public int storagePageCount() { return storagePages.count(); }
    public int firstVisibleStorageSlot() { return menu.bagStart() + storagePages.first(); }
    public boolean storageSlotVisible(int absoluteMenuSlot) {
        return JournalClient.showInventory(this) && absoluteMenuSlot >= menu.bagStart()
            && absoluteMenuSlot < menu.armorStart() && storagePages.visible(absoluteMenuSlot - menu.bagStart());
    }
    public void changeStoragePage(int direction) {
        positionSlots();
        storageIntent.clear();
        if (storagePages.move(direction)) {
            clearPresentationInput();
            positionSlots();
        }
    }
    /** Network owner calls only after an explicit pending action's first positive authoritative bag diff. */
    public void revealStorageSlot(int absoluteMenuSlot) {
        if (absoluteMenuSlot < menu.bagStart() || absoluteMenuSlot >= menu.armorStart()) return;
        positionSlots();
        storagePages.reveal(absoluteMenuSlot - menu.bagStart());
        storageIntent.clear();
        JournalClient.revealInventoryPage(this);
        clearPresentationInput();
        positionSlots();
    }
    private java.util.List<StorageIntent.Item> observeStorage() {
        var observations = new java.util.ArrayList<StorageIntent.Item>();
        for (int index = 0; index < menu.bagCount(); index++)
            observations.add(JournalClient.storageObservation(menu.getSlot(menu.bagStart() + index).getItem()));
        return observations;
    }
    public void noteStorageIntent() { storageIntent.begin(menu.binding(), observeStorage(), 100); }
    public boolean hasPendingStorageIntent() { return storageIntent.pending(); }
    public void clearStorageIntent() { storageIntent.clear(); }
    /** Called by the ordered Counts packet AFTER vanilla item/NBT plus full-count updates. */
    public void authoritativeStorageChanged() {
        positionSlots();
        if (!storageIntent.pending()) return;
        int index = storageIntent.firstPositive(menu.binding(), observeStorage());
        if (index >= 0) revealStorageSlot(menu.bagStart() + index);
    }
    private void clearPresentationInput() {
        hoveredSlot = null;
        clearDraggingState();
        quickCraftSlots.clear();
        isQuickCrafting = false;
    }
    private void updatePresentationButtons(JournalPacking.Layout layout) {
        boolean inventory = JournalClient.showInventory(this);
        if (recipeButton != null) {
            recipeButton.setPosition(leftPos + imageWidth - 24, topPos + 4);
            recipeButton.visible = inventory;
        }
        if (previousPage == null || nextPage == null) return;
        previousPage.setPosition(leftPos + imageWidth - 100, topPos + layout.storageY() - 18);
        nextPage.setPosition(leftPos + imageWidth - 82, topPos + layout.storageY() - 18);
        previousPage.visible = nextPage.visible = inventory && bagCapacity() > 0 && storagePages.count() > 1;
        previousPage.active = storagePages.page() > 0;
        nextPage.active = storagePages.page() + 1 < storagePages.count();
    }
    private boolean slotPresented(Slot slot) {
        return JournalClient.showInventory(this) && slot.x >= 0 && slot.y >= 0
            && (slot.index < menu.bagStart() || slot.index >= menu.armorStart() || storageSlotVisible(slot.index));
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
        storageIntent.tick();
        positionSlots(); // Authoritative binding and late Curios sync may change frame/page geometry.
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
                i >= menu.armorStart() && i <= menu.offhandSlot() ? JournalClient.equipmentSlotFill() : SLOT);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!JournalClient.showInventory(this) && !JournalClient.showTools(this)) return;
        graphics.drawString(font, "INVENTORY / EQUIPMENT", 12, 8, INK, false);
        if (JournalClient.showTools(this)) return;
        var layout = JournalClient.centerLayout(this);
        graphics.drawString(font, "HOTBAR", hotbarX(), layout.hotbarY() - 13, INK, false);
        graphics.drawString(font, "CRAFT", layout.craftX(), layout.craftY() - 13, INK, false);
        graphics.drawString(font, "ARMOR", layout.armorX(), layout.craftY() - 13, INK, false);
        if (bagCapacity() > 0) {
            int labelWidth = (storagePages.count() > 1 ? imageWidth - 104 : imageWidth - 16) - bagGridLeft();
            graphics.drawString(font, font.plainSubstrByWidth("BACKPACK / " + bagCapacity() + " SLOTS", labelWidth),
                bagGridLeft(), bagGridTop() - 13, INK, false);
        }
        if (bagCapacity() > 0 && storagePages.count() > 1)
            graphics.drawString(font, (storagePages.page() + 1) + "/" + storagePages.count(),
                imageWidth - 62, bagGridTop() - 13, INK, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        positionSlots();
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
        if (!JournalClient.showInventory(this) || slot != null && !slotPresented(slot)
            || slotId >= 0 && (slotId >= menu.slots.size() || !slotPresented(menu.getSlot(slotId)))) return;
        noteStorageIntent();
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

    private int hotbarX() { return JournalClient.centerLayout(this).hotbarX(); }
    private int bagGridLeft() { return JournalClient.centerLayout(this).bagX(); }
    private int bagGridTop() { return JournalClient.centerLayout(this).storageY(); }
}
