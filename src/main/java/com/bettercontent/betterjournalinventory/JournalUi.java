package com.bettercontent.betterjournalinventory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.Container;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Mod entry point and the journal's explicit commands. All slot interaction
 * runs through vanilla menu semantics on real slots; the only messages are the
 * journal open request and the SORT/STACK/TRASH/UNDO actions.
 */
@Mod(JournalUi.ID)
public class JournalUi {
    static final String ID = "better_journal_inventory";
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(ID, "actions"),
        () -> "5", "5"::equals, "5"::equals);
    static final Map<UUID, ItemStack> TRASH = new HashMap<>();

    public JournalUi() {
        JournalSounds.SOUNDS.register(FMLJavaModLoadingContext.get().getModEventBus());
        CHANNEL.messageBuilder(Action.class, 0, NetworkDirection.PLAY_TO_SERVER)
            .encoder((a, b) -> b.writeEnum(a.kind))
            .decoder(b -> new Action(b.readEnum(Kind.class)))
            .consumerMainThread((a, c) -> {
                c.get().enqueueWork(() -> handle(c.get().getSender(), a));
                c.get().setPacketHandled(true);
            }).add();
        CHANNEL.messageBuilder(OpenJournal.class, 1, NetworkDirection.PLAY_TO_SERVER)
            .encoder((a, b) -> {})
            .decoder(b -> new OpenJournal())
            .consumerMainThread((a, c) -> {
                c.get().enqueueWork(() -> openJournal(c.get().getSender()));
                c.get().setPacketHandled(true);
            }).add();
        StorageNetwork.register();
        MinecraftForge.EVENT_BUS.register(this);
    }

    enum Kind { SORT, STACK, TRASH, RESTORE }
    record Action(Kind kind) {}
    record OpenJournal() {}

    static void send(Kind kind) { CHANNEL.sendToServer(new Action(kind)); }

    /** The inventory key: the journal opens as a normal networked menu. */
    static void openJournal() { CHANNEL.sendToServer(new OpenJournal()); }

    static void openJournal(ServerPlayer player) {
        if (player == null || player.isCreative() || player.isSpectator()) return;
        PortableStorageAccess.ensureInitialized(player);
        StorageBinding binding=PortableStorageAccess.binding(player);
        MenuProvider provider = new SimpleMenuProvider(
            (id, inventory, owner) -> new JournalMenu(id, inventory, binding),
            Component.literal("Field Journal"));
        net.minecraftforge.network.NetworkHooks.openScreen(player,provider,binding::write);
    }

    static void handle(ServerPlayer player, Action action) {
        if (player == null || !(player.containerMenu instanceof JournalMenu menu) || !menu.stillValid(player)) return;
        List<Slot> slots = bagSlots(menu);
        switch (action.kind) {
            case SORT -> sort(player, slots);
            case STACK -> quickStack(player, slots);
            case TRASH -> {
                ItemStack carried = menu.getCarried();
                if (!carried.isEmpty() && !TRASH.containsKey(player.getUUID())) {
                    TRASH.put(player.getUUID(), carried.copy());
                    menu.setCarried(ItemStack.EMPTY);
                }
            }
            case RESTORE -> {
                if (menu.getCarried().isEmpty()) {
                    ItemStack old = TRASH.remove(player.getUUID());
                    if (old != null && !old.isEmpty()) menu.setCarried(old);
                }
            }
        }
        menu.broadcastChanges();
    }

    /** Slots backing the player's portable storage in the journal menu. */
    static List<Slot> bagSlots(JournalMenu menu) {
        List<Slot> result = new ArrayList<>();
        for (int i = JournalMenu.BAG_START; i < JournalMenu.BAG_START + menu.bagCount(); i++)
            result.add(menu.getSlot(i));
        return result;
    }

    private static void sort(ServerPlayer player, List<Slot> slots) {
        List<ItemStack> items = new ArrayList<>();
        List<Slot> movable = new ArrayList<>();
        for (Slot slot : slots) if (slot.isActive() && slot.mayPickup(player)) movable.add(slot);
        for (Slot slot : movable) {
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty()) items.add(stack.copy());
        }
        items.sort(Comparator.comparing((ItemStack s) -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString())
            .thenComparing(s -> s.getTag() == null ? "" : s.getTag().toString()));
        for (int i = 0; i < items.size(); i++)
            if (!movable.get(i).mayPlace(items.get(i))
                || items.get(i).getCount() > movable.get(i).getMaxStackSize(items.get(i))) return;
        int index = 0;
        for (Slot slot : movable) slot.set(index < items.size() ? items.get(index++) : ItemStack.EMPTY);
    }

    private static void quickStack(ServerPlayer player, List<Slot> slots) {
        BlockPos center = player.blockPosition();
        List<Container> targets = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6, -3, -6), center.offset(6, 3, 6))) {
            if (!player.level().hasChunkAt(pos)) continue;
            var entity = player.level().getBlockEntity(pos);
            if ((entity instanceof ChestBlockEntity || entity instanceof BarrelBlockEntity)
                && entity instanceof Container c && c.stillValid(player)
                && !entity.saveWithoutMetadata().contains("Lock")) targets.add(c);
        }
        for (Slot slot : slots) {
            if (!slot.mayPickup(player)) continue;
            ItemStack source = slot.getItem().copy();
            if (source.isEmpty()) continue;
            for (Container target : targets)
                for (int i = 0; i < target.getContainerSize() && source.getCount() > 0; i++) {
                    ItemStack dest = target.getItem(i);
                    if (dest.isEmpty() || !ItemStack.isSameItemSameTags(source, dest)) continue;
                    int moved = Math.min(source.getCount(),
                        Math.min(dest.getMaxStackSize(), target.getMaxStackSize()) - dest.getCount());
                    if (moved > 0 && target.canPlaceItem(i, source)) {
                        ItemStack updated = dest.copy();
                        updated.grow(moved);
                        target.setItem(i, updated);
                        source.shrink(moved);
                        target.setChanged();
                    }
                }
            slot.set(source);
        }
    }

    @SubscribeEvent
    public void menuClosed(PlayerContainerEvent.Close event) {
        if (event.getEntity() instanceof ServerPlayer player
            && !(player.containerMenu instanceof JournalMenu))
            TRASH.remove(player.getUUID());
    }

    @SubscribeEvent
    public void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) TRASH.remove(player.getUUID());
    }
}
