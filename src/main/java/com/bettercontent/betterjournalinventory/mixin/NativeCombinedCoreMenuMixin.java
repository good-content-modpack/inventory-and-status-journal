package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.NativeCombinedMenuHost;
import com.bettercontent.betterjournalinventory.InitialPersonalCraftingSelection;
import com.bettercontent.betterjournalinventory.NativeSavedTabVisibility;
import com.bettercontent.betterjournalinventory.NativeEquipmentSchema;
import com.bettercontent.betterjournalinventory.PersonalCraftingComponent;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.RecipeType;
import net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedcore.common.gui.ICraftingContainer;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.theillusivec4.curios.api.CuriosApi;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Uses native extra/upgrade registration and native click/network accounting, never replaces them. */
@Mixin(value = StorageContainerMenuBase.class, remap = false)
public abstract class NativeCombinedCoreMenuMixin extends AbstractContainerMenu implements NativeCombinedMenuHost {
    @Shadow @Final @Mutable private List<Slot> extraSlots;
    @Shadow private int extraSlotsSize;
    @Shadow private int inventorySlotsBeforeClickHandled;
    @Shadow @Final private Map<Integer, UpgradeContainerBase<?, ?>> upgradeContainers;
    @Invoker("refreshAllSlots") protected abstract void journal$refreshAllSlots();
    @Unique private PersonalCraftingComponent journal$personal;
    @Unique private List<Slot> journal$equipment = List.of();
    @Unique private UUID journal$openedUuid;
    @Unique private int journal$explicitCraftingTab = -1;
    @Unique private final InitialPersonalCraftingSelection journal$initialSelection = new InitialPersonalCraftingSelection();
    @Override public void journal$initialScreenReady() {
        if (journal$personal != null)
            journal$explicitCraftingTab = journal$initialSelection.afterScreenInitialization(journal$explicitCraftingTab);
    }
    @Shadow public abstract Optional<UpgradeContainerBase<?, ?>> getOpenContainer();
    protected NativeCombinedCoreMenuMixin(MenuType<?> type, int id) { super(type, id); }
    @Override public PersonalCraftingComponent personalCrafting() { return journal$personal; }
    @Override public List<Slot> equipmentSlots() { return journal$equipment; }

    @Override public void journal$attachCombined(Player player) {
        if (journal$personal != null || !((Object) this instanceof BackpackContainer backpack)) return;
        var uuid = backpack.getStorageWrapper().getContentsUuid();
        if (uuid.isEmpty()) return; // never initialize missing storage identity
        List<Slot> equipment = NativeEquipmentSchema.create(player);
        if (equipment.size() != 17) return; // capability schema must already exist
        journal$openedUuid = uuid.get();
        journal$equipment = equipment;
        journal$personal = new PersonalCraftingComponent((StorageContainerMenuBase<?>) (Object) this, player);
        extraSlots = equipment;
        journal$refreshAllSlots();
        inventorySlotsBeforeClickHandled = backpack.getInventorySlotsSize();
    }
    @Override public boolean journal$identityValid(Player player) {
        if (journal$personal == null) return true;
        return CuriosApi.getCuriosInventory(player).resolve().flatMap(handler -> handler.getStacksHandler("better_backpack"))
            .filter(handler -> handler.getSlots() == 1)
            .map(handler -> handler.getStacks().getStackInSlot(0))
            .flatMap(stack -> stack.getCapability(CapabilityBackpackWrapper.BACKPACK_WRAPPER_CAPABILITY).resolve())
            .flatMap(wrapper -> wrapper.getContentsUuid()).filter(journal$openedUuid::equals).isPresent();
    }
    @Inject(method = "initSlotsAndContainers", at = @At("HEAD"))
    private void journal$resetExtraCount(Player player, int slot, boolean lock, List<Slot> extras, CallbackInfo ci) {
        if (journal$personal != null) extraSlotsSize = 0;
    }
    @Inject(method = "addUpgradeSettingsContainers", at = @At(value = "INVOKE", target = "Ljava/util/Map;values()Ljava/util/Collection;"))
    private void journal$registerDescriptor(Player player, CallbackInfo ci) {
        if (journal$personal != null) upgradeContainers.put(PersonalCraftingComponent.DESCRIPTOR_ID, journal$personal);
    }
    @Inject(method = "setOpenTabId", at = @At("RETURN"))
    private void journal$explicitNativeTabSelection(int id, CallbackInfo ci) {
        if (journal$personal == null || NativeSavedTabVisibility.isRestoring()) return;
        var descriptor = upgradeContainers.get(id);
        journal$explicitCraftingTab = id >= 0 && descriptor instanceof ICraftingContainer ? id : -1;
    }
    @Inject(method = "getOpenOrFirstCraftingContainer", at = @At("HEAD"), cancellable = true)
    private void journal$personalDefault(RecipeType<?> recipeType, CallbackInfoReturnable<Optional<UpgradeContainerBase<?, ?>>> cir) {
        if (journal$personal == null || recipeType != RecipeType.CRAFTING) return;
        // isOpen is a GUI flag: native setOpenTabId does not update it on the server.
        // Follow the existing native tab selection on both sides, without persisting a personal id.
        // A saved native tab's initial visibility alone does not override the personal default.
        var selected = journal$explicitCraftingTab < 0 ? Optional.<UpgradeContainerBase<?, ?>>empty() : getOpenContainer();
        if (selected.isPresent() && selected.get().getUpgradeContainerId() == journal$explicitCraftingTab
                && selected.get() instanceof ICraftingContainer crafting && crafting.getRecipeType() == recipeType) {
            cir.setReturnValue(selected);
            return;
        }
        cir.setReturnValue(Optional.of(journal$personal));
    }
    // Core inherits this MC method; an actual override (not an injection into a missing method)
    // is required for the transient vanilla matrix's change callback.
    @Override public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (journal$personal != null) journal$personal.matrixChanged(container);
    }
    @Inject(method = "removed", at = @At("HEAD"), remap = true)
    private void journal$returnPersonalGrid(Player player, CallbackInfo ci) {
        if (journal$personal != null) journal$personal.close();
    }
}
