package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.UpgradeSettingsTabControl;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Presentation only: native Core owns dimensions, scrolling and every native slot binding. */
@Mixin(value = StorageScreenBase.class, remap = false)
public abstract class NativeCombinedScreenMixin extends AbstractContainerScreen<StorageContainerMenuBase<?>> implements NativeInventoryPresentationAccess {
    @Shadow private UpgradeSettingsTabControl settingsTabControl;
    protected NativeCombinedScreenMixin(StorageContainerMenuBase<?> menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    private CombinedMenuAccess combined() { return menu instanceof CombinedMenuAccess access && access.personalCrafting() != null ? access : null; }
    private int equipmentLeft() { return CombinedInventoryLayout.equipmentLeft(leftPos, imageWidth); }
    private int equipmentTop() { return CombinedInventoryLayout.equipmentTop(topPos, imageHeight); }
    public int journal$nativeDecorationLeft() { return leftPos - (((StorageScreenBase<?>)(Object)this).getUpgradeHeight() > 0 ? 26 : 0); }
    public int journal$nativeDecorationRight() { return settingsTabControl == null ? leftPos + imageWidth : Math.max(leftPos + imageWidth, settingsTabControl.getX() + settingsTabControl.getWidth()); }
    @ModifyArg(method = {"<init>", "resize"}, at = @At(value = "INVOKE", target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;updateDimensionsAndSlotPositions(I)V", remap = false), index = 0, require = 2, remap = true)
    private int journal$reserveLowerSection(int available) { return combined() == null ? available : CombinedInventoryLayout.nativeAvailableHeight(available); }
    @Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;init()V", shift = At.Shift.AFTER, remap = true), remap = true)
    private void positionBeforeNativeWidgets(CallbackInfo ci) {
        if (combined() == null) return;
        leftPos = CombinedInventoryLayout.nativeLeft(JournalClient.availableCenterBounds(width, height), imageWidth);
        topPos = CombinedInventoryLayout.nativeTop(height, imageHeight);
        positionPersonalSlots();
    }
    @Inject(method = "init", at = @At("RETURN"), remap = true)
    private void journal$initialScreenReady(CallbackInfo ci) { var access = combined(); if (access != null) access.journal$initialScreenReady(); }
    @ModifyVariable(method = "renderBg", at = @At("STORE"), index = 5, remap = true, require = 1)
    private int journal$backgroundLeft(int centered) { return combined() == null ? centered : leftPos; }
    @ModifyVariable(method = "renderBg", at = @At("STORE"), index = 6, remap = true, require = 1)
    private int journal$backgroundTop(int centered) { return combined() == null ? centered : topPos; }
    @Redirect(method = "updatePlayerSlotsPositions", at = @At(value = "INVOKE", target = "Lnet/p3pp3rf1y/sophisticatedcore/common/gui/StorageContainerMenuBase;getInventorySlotsSize()I"), require = 2)
    private int journal$playerLayoutInventorySize(StorageContainerMenuBase<?> nativeMenu) {
        var access = combined(); return access == null ? nativeMenu.getInventorySlotsSize() : CombinedInventoryLayout.playerLayoutInventorySize(nativeMenu.getInventorySlotsSize(), access.equipmentSlots().size());
    }
    @Inject(method = {"updateExtraSlotsPositions", "updateUpgradeSlotsPositions"}, at = @At("RETURN"))
    private void positionAfterNativeReconstruction(CallbackInfo ci) { positionPersonalSlots(); }
    private void positionPersonalSlots() {
        var access = combined(); if (access == null) return;
        int x = equipmentLeft() - leftPos, y = equipmentTop() - topPos;
        for (int i = 0; i < access.equipmentSlots().size(); i++) {
            var p = CombinedInventoryLayout.equipmentSlot(i); position(access.equipmentSlots().get(i), x + p.x, y + p.y);
        }
        var crafting = access.personalCrafting().getSlots();
        for (int i = 0; i < crafting.size(); i++) { var p = CombinedInventoryLayout.craftingSlot(i); position(crafting.get(i), x + p.x, y + p.y); }
    }
    private static void position(Slot slot, int x, int y) { slot.x = x; slot.y = y; }
    @Inject(method = "renderBg", at = @At("HEAD"), remap = true)
    private void personalBackground(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        if (combined() == null) return;
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(equipmentLeft(), equipmentTop(), 0);
            graphics.fill(0, 0, 320, 128, 0xff182b26);
            graphics.fill(0, 0, 320, 2, 0xff987750); graphics.fill(0, 126, 320, 128, 0xff987750);
            graphics.fill(0, 0, 2, 128, 0xff987750); graphics.fill(318, 0, 320, 128, 0xff987750);
        } finally { graphics.pose().popPose(); }
        for (Slot slot : combined().equipmentSlots()) drawPersonalSlot(graphics, slot);
        for (Slot slot : combined().personalCrafting().getSlots()) drawPersonalSlot(graphics, slot);
    }
    private void drawPersonalSlot(GuiGraphics graphics, Slot slot) {
        int x = leftPos + slot.x, y = topPos + slot.y;
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xff987750); graphics.fill(x, y, x + 16, y + 16, 0xff263a30);
    }
    @Inject(method = "renderLabels", at = @At("HEAD"), remap = true)
    private void personalChrome(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (combined() == null) return;
        int x = equipmentLeft() - leftPos, y = equipmentTop() - topPos;
        graphics.drawString(font, "PLAYER", x + 8, y + 8, 0xfff4e6c7, false);
        graphics.drawString(font, "CURIOS", x + 104, y + 8, 0xfff4e6c7, false);
        graphics.drawString(font, "PERSONAL 2\u00d72", x + 228, y + 8, 0xfff4e6c7, false);
        if (minecraft != null && minecraft.player != null)
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x + 64, y + 113, 30, leftPos + x + 64 - mouseX, topPos + y + 60 - mouseY, minecraft.player);
    }
    @Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true, remap = true)
    private void extraSlotsAreInsideMenu(double x, double y, int guiLeft, int guiTop, int button, CallbackInfoReturnable<Boolean> ci) {
        if (combined() != null && CombinedInventoryLayout.equipment(equipmentLeft(), equipmentTop(), height).contains(x, y)) ci.setReturnValue(false);
    }
}
