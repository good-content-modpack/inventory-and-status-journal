package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.JournalInventoryScreen;
import com.bettercontent.betterjournalinventory.JournalMenu;
import com.bettercontent.betterjournalinventory.JournalMenus;
import com.bettercontent.betterjournalinventory.JournalSurfaceChrome;
import com.bettercontent.betterjournalinventory.StorageTransfers;
import com.bettercontent.betterjournalinventory.core.StorageCountText;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Presentation-only, real descriptor-backed storage cells. Never changes a stack/count or native GUI. */
@Mixin(GuiGraphics.class)
public abstract class StorageCountTextMixin {
    @Shadow(remap = false) private ItemStack tooltipStack; // Forge stack-aware wrapper's current tooltip context.
    @Unique
    private static AbstractContainerScreen<?> betterjournalinventory$countScreen() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isCreative() || mc.player.isSpectator()
            || !(mc.screen instanceof AbstractContainerScreen<?> screen)
            || screen instanceof CreativeModeInventoryScreen || screen instanceof BackpackScreen
            || screen.getMenu() != mc.player.containerMenu) return null;
        var binding = StorageTransfers.binding(screen.getMenu());
        if (binding == null || binding.capacity() == 0) return null;
        if (!(screen instanceof JournalInventoryScreen)) {
            var extras = JournalMenus.surplus(screen.getMenu());
            if (extras.betterjournalinventory$surplusStart() < 0
                || (long) extras.betterjournalinventory$surplusStart() + extras.betterjournalinventory$surplusCount() > screen.getMenu().slots.size()
                || (long) extras.betterjournalinventory$surplusBagStart() + extras.betterjournalinventory$surplusCount() != binding.capacity()) return null;
        }
        return screen;
    }
    @Unique
    private static boolean betterjournalinventory$realStorageSlot(AbstractContainerScreen<?> screen, Slot slot, ItemStack stack) {
        if (slot == null || !slot.isActive() || stack.isEmpty()) return false;
        var menu = screen.getMenu();
        int bagIndex = StorageTransfers.bagIndex(menu, Minecraft.getInstance().player, slot.index);
        if (bagIndex < 0 || bagIndex >= StorageTransfers.binding(menu).capacity()) return false;
        if (screen instanceof JournalInventoryScreen journal) {
            if (!journal.storageSlotVisible(slot.index)) return false;
        } else if (!JournalSurfaceChrome.storageSlotPresented(screen, slot.index)) return false;
        int x = screen.getGuiLeft() + slot.x, y = screen.getGuiTop() + slot.y;
        ItemStack actual = slot.getItem();
        return x >= 0 && y >= 0 && x + 16 <= screen.width && y + 16 <= screen.height
            && actual.getCount() == stack.getCount() && ItemStack.isSameItemSameTags(actual, stack);
    }

    @ModifyVariable(method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
        at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private String betterjournalinventory$compactStoredCount(String label, Font font, ItemStack stack, int x, int y, String originalLabel) {
        // Preserve upstream custom/quick-craft labels. A floating cursor or EMI icon is not a bag cell.
        if (label != null || stack.isEmpty() || stack.getCount() <= 64) return label;
        var screen = betterjournalinventory$countScreen();
        if (screen == null) return label;
        var pose = ((GuiGraphics) (Object) this).pose().last().pose();
        // Vanilla renderSlot uses local x/y at GUI origin and z=100; carried stacks use z=232.
        if (pose.m30() != screen.getGuiLeft() || pose.m31() != screen.getGuiTop() || pose.m32() != 100.0F) return label;
        for (Slot slot : screen.getMenu().slots) {
            if (slot.x != x || slot.y != y || !betterjournalinventory$realStorageSlot(screen, slot, stack)) continue;
            int pitch = 20;
            if (!(screen.getMenu() instanceof JournalMenu)) {
                var extras = JournalMenus.surplus(screen.getMenu());
                if (slot.index < extras.betterjournalinventory$surplusStart()) pitch = 18; // Untouched native alias grid.
            }
            String compact = StorageCountText.format(stack.getCount());
            if (font.width(compact) <= pitch) return compact;
            // Native aliases/custom fonts may be narrower than the journal's 20px pitch.
            String scientific = StorageCountText.scientific(stack.getCount());
            if (font.width(scientific) <= pitch) return scientific;
            // Do not claim a false numeric quantity when even a three-character label cannot fit.
            return font.width("+") <= pitch ? "+" : "";
        }
        return label;
    }

    // Both vanilla's item wrapper and Forge's stack-aware overload set tooltipStack before this list path.
    // Scoped to the exact hovered bag cell; never hooks ItemStack.getTooltipLines globally.
    @ModifyVariable(method = "renderTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;II)V",
        at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private List<Component> betterjournalinventory$exactStoredCount(List<Component> lines, Font font, List<Component> originalLines,
        Optional<TooltipComponent> image, int mouseX, int mouseY) {
        ItemStack stack = tooltipStack;
        if (stack == null || stack.isEmpty() || stack.getCount() <= 64) return lines;
        var screen = betterjournalinventory$countScreen();
        if (screen == null) return lines;
        Slot slot = screen.getSlotUnderMouse();
        if (!betterjournalinventory$realStorageSlot(screen, slot, stack)) return lines;
        int x = screen.getGuiLeft() + slot.x, y = screen.getGuiTop() + slot.y;
        if (mouseX < x || mouseX >= x + 16 || mouseY < y || mouseY >= y + 16) return lines;
        var result = new ArrayList<>(lines);
        result.add(Component.literal("Stored count: " + Integer.toString(stack.getCount())).withStyle(ChatFormatting.GRAY));
        return result;
    }
}
