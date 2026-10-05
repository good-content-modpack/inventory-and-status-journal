package com.bettercontent.betterjournalinventory;

import com.bettercontent.bettercompatfixes.compat.CuriosSlotPolicy;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Curios equipment as plain menu slots with live rebinding, like
 * {@link JournalBagContainer}. The slot block is fixed-size and the
 * (type, index) enumeration is sorted deterministically, so both peers append
 * identical slot counts even while Curios is still syncing; a transiently
 * different binding shows server truth through vanilla slot sync.
 */
public final class JournalCurioContainer implements Container {
    public static final int MAX_CURIO_SLOTS = 24;

    public record Ref(String type, int index, boolean render) {}

    private final Player player;
    private final List<Ref> refs;

    public JournalCurioContainer(Player player, List<Ref> refs) {
        this.player = player;
        this.refs = List.copyOf(refs);
    }

    /** Deterministic enumeration: slot types sorted by name, then slot index. */
    public static List<Ref> enumerate(Player player) {
        List<Ref> result = new ArrayList<>();
        CuriosApi.getCuriosInventory(player).ifPresent(handler -> {
            List<String> types = new ArrayList<>(handler.getCurios().keySet());
            Collections.sort(types);
            for (String type : types) {
                var stacks = handler.getCurios().get(type);
                if (stacks == null) continue;
                for (int index = 0; index < stacks.getStacks().getSlots() && result.size() < MAX_CURIO_SLOTS; index++) {
                    boolean render = index < stacks.getRenders().size() && stacks.getRenders().get(index);
                    result.add(new Ref(type, index, render));
                }
            }
        });
        return result;
    }

    private IDynamicStackHandler handlerFor(Ref ref) {
        return CuriosApi.getCuriosInventory(player)
            .map(handler -> handler.getCurios().get(ref.type()))
            .map(stacks -> stacks == null || ref.index() >= stacks.getStacks().getSlots()
                ? null : stacks.getStacks())
            .orElse(null);
    }

    @Override public int getContainerSize() { return MAX_CURIO_SLOTS; }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < refs.size(); i++) if (!getItem(i).isEmpty()) return false;
        return true;
    }

    @Override
    public ItemStack getItem(int index) {
        if (index < 0 || index >= refs.size()) return ItemStack.EMPTY;
        IDynamicStackHandler handler = handlerFor(refs.get(index));
        return handler == null ? ItemStack.EMPTY : handler.getStackInSlot(refs.get(index).index());
    }

    @Override
    public ItemStack removeItem(int index, int amount) {
        if (index < 0 || index >= refs.size()) return ItemStack.EMPTY;
        IDynamicStackHandler handler = handlerFor(refs.get(index));
        return handler == null ? ItemStack.EMPTY : handler.extractItem(refs.get(index).index(), amount, false);
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        if (index < 0 || index >= refs.size()) return ItemStack.EMPTY;
        IDynamicStackHandler handler = handlerFor(refs.get(index));
        if (handler == null) return ItemStack.EMPTY;
        int slot = refs.get(index).index();
        ItemStack stack = handler.getStackInSlot(slot);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        handler.setStackInSlot(slot, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int index, ItemStack stack) {
        if (index < 0 || index >= refs.size()) return;
        IDynamicStackHandler handler = handlerFor(refs.get(index));
        if (handler != null) handler.setStackInSlot(refs.get(index).index(), stack);
    }

    @Override public void setChanged() { }
    @Override public void clearContent() { }
    @Override public boolean stillValid(Player player) { return player.isAlive(); }
    @Override public void startOpen(Player player) { }
    @Override public void stopOpen(Player player) { }

    @Override
    public boolean canPlaceItem(int index, ItemStack stack) {
        if (index < 0 || index >= refs.size()) return false;
        Ref ref = refs.get(index);
        IDynamicStackHandler handler = handlerFor(ref);
        return handler != null && handler.isItemValid(ref.index(), stack) && CuriosSlotPolicy.valid(ref.type(), stack);
    }

    public List<Ref> refs() { return refs; }
}
