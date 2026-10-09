package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.CombinedInventoryLayout;
import com.bettercontent.betterjournalinventory.CombinedMenuAccess;
import com.bettercontent.betterjournalinventory.JournalClient;
import com.bettercontent.betterjournalinventory.JournalPresentationConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Position native extra slots and personal grid beside, not over, the untouched native bag grid. */
@Mixin(value = StorageScreenBase.class, remap = false)
public abstract class NativeCombinedScreenMixin extends AbstractContainerScreen<StorageContainerMenuBase<?>> {
    protected NativeCombinedScreenMixin(StorageContainerMenuBase<?> menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    private CombinedMenuAccess combined() {
        return menu instanceof CombinedMenuAccess access && access.personalCrafting() != null ? access : null;
    }
    @Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;init()V", shift = At.Shift.AFTER, remap = true), remap = true)
    private void positionBeforeNativeWidgets(CallbackInfo ci) {
        if (combined() == null) return;
        var center = JournalClient.availableCenterBounds(width, height);
        leftPos = CombinedInventoryLayout.nativeLeft(center, imageWidth);
        topPos = CombinedInventoryLayout.nativeTop(height, imageHeight);
        positionPersonalSlots();
    }
    @Inject(method = "init", at = @At("RETURN"), remap = true)
    private void journal$initialScreenReady(CallbackInfo ci) {
        var access = combined();
        if (access != null) access.journal$initialScreenReady();
    }
    // Core recomputes background coordinates rather than reading its positioned screen origin.
    // Adapt only these two arguments; its native texture/grid/scroll renderer remains untouched.
    @ModifyVariable(method = "renderBg", at = @At("STORE"), index = 5, remap = true, require = 1)
    private int journal$backgroundLeft(int centered) { return combined() == null ? centered : leftPos; }
    @ModifyVariable(method = "renderBg", at = @At("STORE"), index = 6, remap = true, require = 1)
    private int journal$backgroundTop(int centered) { return combined() == null ? centered : topPos; }
    // Core appends extra slots after player inventory, but its screen positions the last 36.
    // Adapt the count ONLY in that positioning routine; leave menu indices/slot groups untouched.
    @Redirect(method = "updatePlayerSlotsPositions", at = @At(value = "INVOKE", target = "Lnet/p3pp3rf1y/sophisticatedcore/common/gui/StorageContainerMenuBase;getInventorySlotsSize()I"), require = 2)
    private int journal$playerLayoutInventorySize(StorageContainerMenuBase<?> nativeMenu) {
        var access = combined();
        return access == null ? nativeMenu.getInventorySlotsSize()
            : CombinedInventoryLayout.playerLayoutInventorySize(nativeMenu.getInventorySlotsSize(), access.equipmentSlots().size());
    }
    @Inject(method = {"updateExtraSlotsPositions", "updateUpgradeSlotsPositions"}, at = @At("RETURN"))
    private void positionAfterNativeReconstruction(CallbackInfo ci) { positionPersonalSlots(); }
    private void positionPersonalSlots() {
        var access = combined();
        if (access == null) return;
        var equipment = access.equipmentSlots();
        boolean small = height < 360;
        for (int i = 0; i < 4; i++) position(equipment.get(i), -130, (small ? 18 : 26) + i * 18);
        position(equipment.get(4), small ? -40 : -130, small ? 74 : 100);
        int columns = small ? 6 : 4;
        for (int i = 0; i < 12; i++) position(equipment.get(5 + i), -130 + (i % columns) * 18, (small ? 113 : 140) + (i / columns) * 18);
        var crafting = access.personalCrafting().getSlots();
        for (int i = 0; i < 4; i++) position(crafting.get(i), -126 + (i % 2) * 18, (small ? 176 : 227) + (i / 2) * 18);
        position(crafting.get(4), -68, small ? 185 : 236);
    }
    private static void position(Slot slot, int x, int y) { slot.x = x; slot.y = y; }
    @Inject(method = "renderBg", at = @At("HEAD"), remap = true)
    private void personalBackground(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        if (combined() == null) return;
        boolean themed = JournalPresentationConfig.ENABLED.get();
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        int panelHeight = CombinedInventoryLayout.equipmentHeight(height);
        int right = -CombinedInventoryLayout.EQUIPMENT_GUTTER;
        graphics.fill(-138, 0, right, panelHeight, themed ? 0xff182b26 : 0xffc6c6c6);
        int border = themed ? 0xff987750 : 0xff373737;
        graphics.fill(-138, 0, -136, panelHeight, border);
        graphics.fill(-138, 0, right, 2, border);
        graphics.fill(-138, panelHeight - 2, right, panelHeight, border);
        graphics.fill(right - 2, 0, right, panelHeight, border);
        int field = themed ? 0xff263a30 : 0xff8b8b8b;
        for (Slot slot : combined().equipmentSlots()) drawPersonalSlot(graphics, slot, border, field);
        for (Slot slot : combined().personalCrafting().getSlots()) drawPersonalSlot(graphics, slot, border, field);
        graphics.pose().popPose();
    }
    private static void drawPersonalSlot(GuiGraphics graphics, Slot slot, int border, int field) {
        graphics.fill(slot.x - 1, slot.y - 1, slot.x + 17, slot.y + 17, border);
        graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, field);
    }
    @Inject(method = "renderLabels", at = @At("HEAD"), remap = true)
    private void personalChrome(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (combined() == null) return;
        int ink = JournalPresentationConfig.ENABLED.get() ? 0xfff4e6c7 : 0xff404040;
        graphics.drawString(font, "PLAYER", -130, 10, ink, false);
        boolean small = height < 360;
        graphics.drawString(font, "CURIOS", -130, small ? 99 : 125, ink, false);
        graphics.drawString(font, "PERSONAL 2\u00d72", -130, small ? 158 : 208, ink, false);
        graphics.drawString(font, ">", -88, small ? 189 : 240, ink, false);
        // Native player inventory already renders its slots; this view has exactly one entity model.
        if (minecraft != null && minecraft.player != null)
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, small ? -76 : -62, small ? 94 : 110, small ? 24 : 30,
                leftPos - 62 - mouseX, topPos + 60 - mouseY, minecraft.player);
    }
    @Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true, remap = true)
    private void extraSlotsAreInsideMenu(double x, double y, int guiLeft, int guiTop, int button, CallbackInfoReturnable<Boolean> ci) {
        if (combined() != null && CombinedInventoryLayout.equipment(leftPos, topPos, height).contains(x, y)) ci.setReturnValue(false);
    }
}
