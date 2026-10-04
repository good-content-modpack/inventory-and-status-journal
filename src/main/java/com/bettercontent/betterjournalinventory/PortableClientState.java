package com.bettercontent.betterjournalinventory;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Client prediction is disposable; every server snapshot replaces it. */
final class PortableClientState {
    private static UUID backpackId;
    private static long revision;
    private static long sequence;
    private static List<ItemStack> slots = List.of();
    private record Pending(long sequence, int slot, int button, boolean transfer, int[] dragSlots) {}
    private static final List<Pending> pending = new ArrayList<>();
    private static final List<Integer> dragging = new ArrayList<>();
    private static int dragButton = -1;

    private PortableClientState() {}

    static void apply(UUID id, long serverRevision, List<ItemStack> contents, int menuId, ItemStack carried,
                      long ackSequence, boolean rejected) {
        var player = Minecraft.getInstance().player;
        if (player == null || player.containerMenu.containerId != menuId) return;
        if (id == null) { clear(); return; }
        if (!id.equals(backpackId)) pending.clear();
        boolean reconcileCursor = !pending.isEmpty();
        backpackId = id;
        revision = serverRevision;
        slots = new ArrayList<>(contents.stream().map(ItemStack::copy).toList());
        if (reconcileCursor) player.containerMenu.setCarried(carried.copy());
        if (rejected) pending.clear();
        else pending.removeIf(action -> action.sequence() <= ackSequence);
        for (Pending action : pending) if (!action.transfer()) {
            if (action.dragSlots() == null) predict(action.slot(), action.button());
            else predictDrag(action.dragSlots(),action.button());
        }
    }

    static void clear() {
        backpackId = null;
        revision = 0;
        slots = List.of();
        pending.clear();
        dragging.clear(); dragButton = -1;
    }

    static void disconnect() { clear(); sequence = 0; }

    static UUID id() { return backpackId; }
    static long revision() { return revision; }
    static int size() { return slots.size(); }
    static ItemStack get(int slot) { return slot >= 0 && slot < slots.size() ? slots.get(slot) : ItemStack.EMPTY; }

    static void click(int slot, int button) {
        var player = Minecraft.getInstance().player;
        if (player == null || backpackId == null || slot < 0 || slot >= slots.size() || button < 0 || button > 1) return;
        long next = ++sequence;
        long expected = revision + pending.size();
        pending.add(new Pending(next, slot, button, false, null));
        predict(slot, button);
        JournalUi.CHANNEL.sendToServer(new JournalUi.BagClick(player.containerMenu.containerId,
            backpackId, expected, next, slot, button));
    }

    static void transfer(boolean intoBag, int slot) {
        var player = Minecraft.getInstance().player;
        if (player == null || backpackId == null || slot < 0 || !player.containerMenu.getCarried().isEmpty()) return;
        long next = ++sequence;
        long expected = revision + pending.size();
        pending.add(new Pending(next, slot, 0, true, null));
        JournalUi.CHANNEL.sendToServer(new JournalUi.BagTransfer(player.containerMenu.containerId,
            backpackId, expected, next, intoBag, slot));
    }

    static void swapHotbar(int bagSlot, int hotbarSlot) {
        var player = Minecraft.getInstance().player;
        if (player == null || backpackId == null || bagSlot < 0 || bagSlot >= slots.size()
            || hotbarSlot < 0 || hotbarSlot >= 9 || !player.containerMenu.getCarried().isEmpty()) return;
        long next = ++sequence;
        long expected = revision + pending.size();
        pending.add(new Pending(next, bagSlot, 0, true, null));
        JournalUi.CHANNEL.sendToServer(new JournalUi.BagHotbarSwap(player.containerMenu.containerId,
            backpackId, expected, next, bagSlot, hotbarSlot));
    }

    static boolean beginDrag(int slot, int button) {
        if (backpackId == null || slot < 0 || slot >= slots.size() || button < 0 || button > 1) return false;
        dragging.clear(); dragging.add(slot); dragButton = button;
        return true;
    }

    static boolean dragging(int button) { return dragButton == button; }

    static void cancelDrag() { dragging.clear(); dragButton = -1; }

    static void addDrag(int slot) {
        if (dragButton >= 0 && slot >= 0 && slot < slots.size() && !dragging.contains(slot)) dragging.add(slot);
    }

    static void endDrag(int button) {
        if (dragButton != button) return;
        dragButton = -1;
        var player = Minecraft.getInstance().player;
        if (player == null || dragging.isEmpty()) { dragging.clear(); return; }
        int first = dragging.get(0);
        if (dragging.size() == 1 || player.containerMenu.getCarried().isEmpty()) click(first,button);
        else {
            int[] targets = dragging.stream().mapToInt(Integer::intValue).toArray();
            long next = ++sequence;
            long expected = revision + pending.size();
            pending.add(new Pending(next,first,button,false,targets));
            predictDrag(targets,button);
            JournalUi.CHANNEL.sendToServer(new JournalUi.BagDrag(player.containerMenu.containerId,
                backpackId,expected,next,button,targets));
        }
        dragging.clear();
    }

    private static void predictDrag(int[] targets, int button) {
        var player = Minecraft.getInstance().player;
        if (player == null || targets.length == 0) return;
        ItemStack cursor = player.containerMenu.getCarried().copy();
        if (cursor.isEmpty()) return;
        int each = button == 1 ? 1 : cursor.getCount() / targets.length;
        for (int slot : targets) {
            if (slot < 0 || slot >= slots.size() || cursor.isEmpty() || each <= 0) continue;
            ItemStack current = slots.get(slot).copy();
            if (!current.isEmpty() && !ItemStack.isSameItemSameTags(current,cursor)) continue;
            int amount = Math.min(Math.min(each,cursor.getCount()),cursor.getMaxStackSize()-current.getCount());
            if (amount <= 0) continue;
            if (current.isEmpty()) { current = cursor.copy(); current.setCount(amount); }
            else current.grow(amount);
            slots.set(slot,current); cursor.shrink(amount);
        }
        player.containerMenu.setCarried(cursor);
    }

    private static void predict(int slot, int button) {
        var player = Minecraft.getInstance().player;
        if (player == null || slot < 0 || slot >= slots.size()) return;
        ItemStack stored = slots.get(slot).copy();
        ItemStack held = player.containerMenu.getCarried().copy();
        if (held.isEmpty() && !stored.isEmpty()) {
            int amount = button == 0 ? stored.getCount() : (stored.getCount() + 1) / 2;
            ItemStack taken = stored.split(amount);
            slots.set(slot, stored);
            player.containerMenu.setCarried(taken);
        } else if (!held.isEmpty()) {
            if (stored.isEmpty() || ItemStack.isSameItemSameTags(stored, held)) {
                int room = Math.max(0, held.getMaxStackSize() - stored.getCount());
                int amount = Math.min(room, button == 0 ? held.getCount() : 1);
                if (amount > 0) {
                    if (stored.isEmpty()) { stored = held.copy(); stored.setCount(0); }
                    stored.grow(amount);
                    held.shrink(amount);
                    slots.set(slot, stored);
                    player.containerMenu.setCarried(held);
                }
            } else if (button == 0 && stored.getCount() <= stored.getMaxStackSize()) {
                slots.set(slot, held);
                player.containerMenu.setCarried(stored);
            }
        }
    }
}
