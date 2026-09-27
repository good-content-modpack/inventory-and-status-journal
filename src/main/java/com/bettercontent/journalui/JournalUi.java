package com.bettercontent.journalui;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import java.util.*;

@Mod(JournalUi.ID)
public class JournalUi {
    static final String ID = "better_content_journal_ui";
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(ID,"actions"),()->"1","1"::equals,"1"::equals);
    static final Map<UUID, ItemStack> TRASH = new HashMap<>();
    public JournalUi() {
        CHANNEL.messageBuilder(Action.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->{b.writeEnum(a.kind);b.writeEnum(a.scope);})
            .decoder(b->new Action(b.readEnum(Kind.class),b.readEnum(Scope.class)))
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->handle(c.get().getSender(),a));c.get().setPacketHandled(true);}).add();
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(JournalClient.class);
    }
    enum Kind { SORT, STACK, TRASH, RESTORE }
    enum Scope { INVENTORY, BACKPACK, BOTH }
    record Action(Kind kind,Scope scope) {}
    static void send(Kind kind, Scope scope) { CHANNEL.sendToServer(new Action(kind,scope)); }
    static void handle(ServerPlayer player, Action action) {
        if (player==null || !(player.containerMenu instanceof InventoryMenu || player.containerMenu instanceof BackpackContainer)
            || !player.containerMenu.stillValid(player)) return;
        List<Slot> slots = selected(player,action.scope);
        switch(action.kind) {
            case SORT -> sort(player,slots);
            case STACK -> quickStack(player,slots);
            case TRASH -> {
                ItemStack carried=player.containerMenu.getCarried();
                if (!carried.isEmpty()) {
                    if (!TRASH.containsKey(player.getUUID())) {
                        TRASH.put(player.getUUID(),carried.copy());
                        player.containerMenu.setCarried(ItemStack.EMPTY);
                    }
                }
            }
            case RESTORE -> {
                if (player.containerMenu.getCarried().isEmpty()) {
                    ItemStack old=TRASH.remove(player.getUUID());
                    if(old!=null&&!old.isEmpty()) player.containerMenu.setCarried(old);
                }
            }
        }
        player.containerMenu.broadcastChanges();
    }
    static List<Slot> selected(ServerPlayer player,Scope scope) {
        List<Slot> result=new ArrayList<>();
        AbstractContainerMenu menu=player.containerMenu;
        for(int i=0;i<menu.slots.size();i++) {
            Slot slot=menu.slots.get(i);
            boolean inventory=slot.container==player.getInventory()&&slot.getContainerSlot()>=9&&slot.getContainerSlot()<36;
            boolean pack=menu instanceof BackpackContainer b&&b.isStorageInventorySlot(i);
            if((scope!=Scope.BACKPACK&&inventory)||(scope!=Scope.INVENTORY&&pack)) result.add(slot);
        }
        return result;
    }
    static void sort(ServerPlayer player,List<Slot> slots) {
        List<ItemStack> items=new ArrayList<>();
        List<Slot> movable=slots.stream().filter(s->s.mayPickup(player)).toList();
        for(Slot s:movable) { ItemStack stack=s.getItem();if(!stack.isEmpty()) items.add(stack.copy()); }
        items.sort(Comparator.comparing((ItemStack s)->BuiltInRegistries.ITEM.getKey(s.getItem()).toString()).thenComparing(s->s.getTag()==null?"":s.getTag().toString()));
        for (int i=0;i<items.size();i++) if (!movable.get(i).mayPlace(items.get(i))
            || items.get(i).getCount()>Math.min(movable.get(i).getMaxStackSize(),items.get(i).getMaxStackSize())) return;
        int index=0;
        for(Slot s:movable) s.set(index<items.size()?items.get(index++):ItemStack.EMPTY);
    }
    static void quickStack(ServerPlayer player,List<Slot> slots) {
        BlockPos center=player.blockPosition();
        List<Container> targets=new ArrayList<>();
        for(BlockPos pos:BlockPos.betweenClosed(center.offset(-6,-3,-6),center.offset(6,3,6))) {
            if (!player.level().hasChunkAt(pos)) continue;
            var entity=player.level().getBlockEntity(pos);
            if((entity instanceof ChestBlockEntity || entity instanceof BarrelBlockEntity)
                && entity instanceof Container c && c.stillValid(player)
                && !entity.saveWithoutMetadata().contains("Lock")) targets.add(c);
        }
        for(Slot slot:slots) {
            if (!slot.mayPickup(player)) continue;
            ItemStack source=slot.getItem().copy(); if(source.isEmpty()) continue;
            for(Container target:targets) for(int i=0;i<target.getContainerSize()&&source.getCount()>0;i++) {
                ItemStack dest=target.getItem(i);
                if(dest.isEmpty()||!ItemStack.isSameItemSameTags(source,dest)) continue;
                int moved=Math.min(source.getCount(),Math.min(dest.getMaxStackSize(),target.getMaxStackSize())-dest.getCount());
                if(moved>0 && target.canPlaceItem(i,source)) {
                    ItemStack updated=dest.copy();updated.grow(moved);
                    target.setItem(i,updated);source.shrink(moved);target.setChanged();
                }
            }
            slot.set(source);
        }
    }
    @SubscribeEvent public void menuClosed(PlayerContainerEvent.Close e) {
        if(e.getEntity() instanceof ServerPlayer p && !(p.containerMenu instanceof BackpackContainer)) TRASH.remove(p.getUUID());
    }
    @SubscribeEvent public void loggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) TRASH.remove(p.getUUID());
    }
}
