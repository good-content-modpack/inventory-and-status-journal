package com.bettercontent.betterjournalinventory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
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
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.common.inventory.CurioSlot;
import java.util.*;

@Mod(JournalUi.ID)
public class JournalUi {
    static final String ID = "better_journal_inventory";
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(ID,"actions"),()->"1","1"::equals,"1"::equals);
    static final Map<UUID, ItemStack> TRASH = new HashMap<>();
    public JournalUi() {
        CHANNEL.messageBuilder(Action.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->{b.writeEnum(a.kind);b.writeEnum(a.scope);})
            .decoder(b->new Action(b.readEnum(Kind.class),b.readEnum(Scope.class)))
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->handle(c.get().getSender(),a));c.get().setPacketHandled(true);}).add();
        CHANNEL.messageBuilder(CurioClick.class,1,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->{b.writeUtf(a.type);b.writeVarInt(a.index);b.writeVarInt(a.button);})
            .decoder(b->new CurioClick(b.readUtf(64),b.readVarInt(),b.readVarInt()))
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->handleCurioClick(c.get().getSender(),a));c.get().setPacketHandled(true);}).add();
        CHANNEL.messageBuilder(EquipmentClick.class,2,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->{b.writeVarInt(a.row);b.writeVarInt(a.button);})
            .decoder(b->new EquipmentClick(b.readVarInt(),b.readVarInt()))
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->handleEquipmentClick(c.get().getSender(),a));c.get().setPacketHandled(true);}).add();
        MinecraftForge.EVENT_BUS.register(this);
    }
    enum Kind { SORT, STACK, TRASH, RESTORE }
    enum Scope { INVENTORY, BACKPACK, BOTH }
    record Action(Kind kind,Scope scope) {}
    record CurioClick(String type,int index,int button) {}
    record EquipmentClick(int row,int button) {}
    static void clickCurio(String type,int index,int button) { CHANNEL.sendToServer(new CurioClick(type,index,button)); }
    static void clickEquipment(int row,int button) { CHANNEL.sendToServer(new EquipmentClick(row,button)); }
    static void handleCurioClick(ServerPlayer player,CurioClick click) {
        if (player==null || !(player.containerMenu instanceof InventoryMenu || player.containerMenu instanceof BackpackContainer)
            || !player.containerMenu.stillValid(player) || (click.button!=0&&click.button!=1)) return;
        AbstractContainerMenu menu=player.containerMenu;
        if (menu instanceof BackpackContainer backpack) {
            var context=backpack.getBackpackContext();
            if (click.type.equals("better_backpack") && click.index==context.getBackpackSlotIndex()
                && context.shouldLockBackpackSlot(player)) return;
        }
        CuriosApi.getCuriosInventory(player).ifPresent(handler -> handler.getStacksHandler(click.type).ifPresent(stacks -> {
            if (click.index<0 || click.index>=stacks.getStacks().getSlots()) return;
            CurioSlot slot=new CurioSlot(player,stacks.getStacks(),click.index,click.type,0,0,
                stacks.getRenders(),stacks.canToggleRendering());
            if (!slot.allowModification(player)) return;
            ItemStack held=menu.getCarried();
            ItemStack present=slot.getItem();
            if (held.isEmpty()) {
                if (present.isEmpty()||!slot.mayPickup(player)) return;
                int amount=click.button==0?present.getCount():(present.getCount()+1)/2;
                ItemStack taken=present.copy();taken.setCount(amount);
                ItemStack rest=present.copy();rest.shrink(amount);
                slot.set(rest);menu.setCarried(taken);
            } else if (present.isEmpty()) {
                if (!slot.mayPlace(held)) return;
                int amount=click.button==0?Math.min(held.getCount(),slot.getMaxStackSize(held)):1;
                ItemStack placed=held.copy();placed.setCount(amount);
                slot.set(placed);ItemStack rest=held.copy();rest.shrink(amount);menu.setCarried(rest);
            } else if (ItemStack.isSameItemSameTags(held,present) && slot.mayPlace(held)) {
                int space=Math.min(slot.getMaxStackSize(held),present.getMaxStackSize())-present.getCount();
                int amount=Math.min(space,click.button==0?held.getCount():1);
                if (amount<=0) return;
                ItemStack merged=present.copy();merged.grow(amount);slot.set(merged);
                ItemStack rest=held.copy();rest.shrink(amount);menu.setCarried(rest);
            } else if (click.button==0 && slot.mayPickup(player) && slot.mayPlace(held)
                && held.getCount()<=slot.getMaxStackSize(held)) {
                slot.set(held.copy());menu.setCarried(present.copy());
            }
            menu.broadcastChanges();
        }));
    }
    static void handleEquipmentClick(ServerPlayer player, EquipmentClick click) {
        if (player==null || !(player.containerMenu instanceof InventoryMenu || player.containerMenu instanceof BackpackContainer)
            || !player.containerMenu.stillValid(player) || click.row<0 || click.row>4
            || (click.button!=0 && click.button!=1)) return;
        EquipmentSlot equipment=new EquipmentSlot[]{EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET,EquipmentSlot.OFFHAND}[click.row];
        int index=click.row==4?40:39-click.row;
        AbstractContainerMenu menu=player.containerMenu;
        ItemStack present=player.getInventory().getItem(index);
        ItemStack held=menu.getCarried();
        if (held.isEmpty()) {
            if (present.isEmpty()) return;
            int amount=click.button==0?present.getCount():(present.getCount()+1)/2;
            ItemStack taken=present.copy();taken.setCount(amount);
            ItemStack remainder=present.copy();remainder.shrink(amount);
            player.getInventory().setItem(index,remainder);menu.setCarried(taken);
        } else if (present.isEmpty()) {
            if (!held.canEquip(equipment,player)) return;
            int amount=equipment==EquipmentSlot.OFFHAND && click.button==0?held.getCount():1;
            ItemStack placed=held.copy();placed.setCount(amount);
            ItemStack remainder=held.copy();remainder.shrink(amount);
            player.getInventory().setItem(index,placed);menu.setCarried(remainder);
        } else if (click.button==0 && held.canEquip(equipment,player)
            && (equipment==EquipmentSlot.OFFHAND || held.getCount()==1)) {
            player.getInventory().setItem(index,held.copy());menu.setCarried(present.copy());
        } else return;
        player.getInventory().setChanged();menu.broadcastChanges();
    }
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
            boolean inventory=menu instanceof BackpackContainer b
                ? backpackHotbarIndex(b,i)>=0
                : menu instanceof InventoryMenu && i>=36 && i<45;
            boolean pack=menu instanceof BackpackContainer b&&b.isStorageInventorySlot(i);
            if((scope!=Scope.BACKPACK&&inventory)||(scope!=Scope.INVENTORY&&pack)) result.add(slot);
        }
        return result;
    }
    private static int backpackHotbarIndex(BackpackContainer backpack, int menuIndex) {
        int first = backpack.getNumberOfStorageInventorySlots() + 27;
        int beforeControls = 9 - backpack.upgradeSlots.size();
        if (menuIndex >= first && menuIndex < first + beforeControls) return menuIndex - first;
        int afterControls = ((JournalBackpackMenuAccess) backpack).betterjournalinventory$craftResultSlot() + 10;
        if (menuIndex >= afterControls && menuIndex < afterControls + backpack.upgradeSlots.size())
            return beforeControls + menuIndex - afterControls;
        return -1;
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
