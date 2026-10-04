package com.bettercontent.betterjournalinventory;

import com.bettercontent.bettercompatfixes.compat.CuriosSlotPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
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
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.common.inventory.CurioSlot;
import java.util.*;

@Mod(JournalUi.ID)
public class JournalUi {
    static final String ID = "better_journal_inventory";
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(ID,"actions"),()->"3","3"::equals,"3"::equals);
    static final Map<UUID, ItemStack> TRASH = new HashMap<>();
    private static final Map<UUID, Long> BAG_REVISIONS = new HashMap<>();
    private static final Map<UUID, Long> LAST_BAG_ACTION = new HashMap<>();
    private static final Map<UUID, String> LAST_BAG_STATE = new HashMap<>();
    private static final Set<UUID> OPEN_BAG_SESSIONS = new HashSet<>();
    public JournalUi() {
        JournalSounds.SOUNDS.register(FMLJavaModLoadingContext.get().getModEventBus());
        CHANNEL.messageBuilder(Action.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->b.writeEnum(a.kind))
            .decoder(b->new Action(b.readEnum(Kind.class)))
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->handle(c.get().getSender(),a));c.get().setPacketHandled(true);}).add();
        CHANNEL.messageBuilder(CurioClick.class,1,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->{b.writeUtf(a.type);b.writeVarInt(a.index);b.writeVarInt(a.button);})
            .decoder(b->new CurioClick(b.readUtf(64),b.readVarInt(),b.readVarInt()))
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->handleCurioClick(c.get().getSender(),a));c.get().setPacketHandled(true);}).add();
        CHANNEL.messageBuilder(EquipmentClick.class,2,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->{b.writeVarInt(a.row);b.writeVarInt(a.button);})
            .decoder(b->new EquipmentClick(b.readVarInt(),b.readVarInt()))
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->handleEquipmentClick(c.get().getSender(),a));c.get().setPacketHandled(true);}).add();
        CHANNEL.messageBuilder(BagClick.class,3,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->{b.writeVarInt(a.menuId);b.writeUUID(a.backpackId);b.writeLong(a.revision);
                b.writeLong(a.sequence);b.writeVarInt(a.slot);b.writeVarInt(a.button);})
            .decoder(b->new BagClick(b.readVarInt(),b.readUUID(),b.readLong(),b.readLong(),b.readVarInt(),b.readVarInt()))
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->handleBagClick(c.get().getSender(),a));c.get().setPacketHandled(true);}).add();
        CHANNEL.messageBuilder(BagSnapshot.class,4,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(JournalUi::encodeBagSnapshot)
            .decoder(JournalUi::decodeBagSnapshot)
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> PortableClientState.apply(a.id,a.revision,a.slots,a.menuId,a.carried,a.ackSequence,a.rejected)));
                c.get().setPacketHandled(true);}).add();
        CHANNEL.messageBuilder(BagSyncRequest.class,5,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->{})
            .decoder(b->new BagSyncRequest())
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->openBag(c.get().getSender()));c.get().setPacketHandled(true);}).add();
        CHANNEL.messageBuilder(BagTransfer.class,6,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->{b.writeVarInt(a.menuId);b.writeUUID(a.backpackId);b.writeLong(a.revision);
                b.writeLong(a.sequence);b.writeBoolean(a.intoBag);b.writeVarInt(a.slot);})
            .decoder(b->new BagTransfer(b.readVarInt(),b.readUUID(),b.readLong(),b.readLong(),b.readBoolean(),b.readVarInt()))
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->handleBagTransfer(c.get().getSender(),a));c.get().setPacketHandled(true);}).add();
        CHANNEL.messageBuilder(BagHotbarSwap.class,7,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->{b.writeVarInt(a.menuId);b.writeUUID(a.backpackId);b.writeLong(a.revision);
                b.writeLong(a.sequence);b.writeVarInt(a.bagSlot);b.writeVarInt(a.hotbarSlot);})
            .decoder(b->new BagHotbarSwap(b.readVarInt(),b.readUUID(),b.readLong(),b.readLong(),b.readVarInt(),b.readVarInt()))
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->handleBagHotbarSwap(c.get().getSender(),a));c.get().setPacketHandled(true);}).add();
        CHANNEL.messageBuilder(CreativeInsert.class,8,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->b.writeItem(a.stack))
            .decoder(b->new CreativeInsert(b.readItem()))
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->handleCreativeInsert(c.get().getSender(),a));c.get().setPacketHandled(true);}).add();
        CHANNEL.messageBuilder(BagDrag.class,9,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->{b.writeVarInt(a.menuId);b.writeUUID(a.backpackId);b.writeLong(a.revision);
                b.writeLong(a.sequence);b.writeVarInt(a.button);b.writeVarIntArray(a.slots);})
            .decoder(b->new BagDrag(b.readVarInt(),b.readUUID(),b.readLong(),b.readLong(),b.readVarInt(),b.readVarIntArray(512)))
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->handleBagDrag(c.get().getSender(),a));c.get().setPacketHandled(true);}).add();
        CHANNEL.messageBuilder(BagClose.class,10,NetworkDirection.PLAY_TO_SERVER)
            .encoder((a,b)->{})
            .decoder(b->new BagClose())
            .consumerMainThread((a,c)->{c.get().enqueueWork(()->closeBag(c.get().getSender()));c.get().setPacketHandled(true);}).add();
        MinecraftForge.EVENT_BUS.register(this);
    }
    enum Kind { SORT, STACK, TRASH, RESTORE }
    record Action(Kind kind) {}
    record CurioClick(String type,int index,int button) {}
    record EquipmentClick(int row,int button) {}
    record BagClick(int menuId, UUID backpackId, long revision, long sequence, int slot, int button) {}
    record BagTransfer(int menuId, UUID backpackId, long revision, long sequence, boolean intoBag, int slot) {}
    record BagHotbarSwap(int menuId, UUID backpackId, long revision, long sequence, int bagSlot, int hotbarSlot) {}
    record CreativeInsert(ItemStack stack) {}
    record BagDrag(int menuId, UUID backpackId, long revision, long sequence, int button, int[] slots) {}
    record BagSyncRequest() {}
    record BagClose() {}
    record BagSnapshot(UUID id, long revision, int menuId, ItemStack carried, List<ItemStack> slots,
                       long ackSequence, boolean rejected) {}
    private static void encodeBagSnapshot(BagSnapshot a, FriendlyByteBuf b) {
        b.writeBoolean(a.id != null);
        if (a.id != null) b.writeUUID(a.id);
        b.writeLong(a.revision); b.writeVarInt(a.menuId); b.writeItem(a.carried);
        b.writeLong(a.ackSequence); b.writeBoolean(a.rejected);
        b.writeVarInt(a.slots.size());
        for (ItemStack stack : a.slots) b.writeItem(stack);
    }
    private static BagSnapshot decodeBagSnapshot(FriendlyByteBuf b) {
        UUID id = b.readBoolean() ? b.readUUID() : null;
        long revision = b.readLong(); int menuId = b.readVarInt();
        ItemStack carried = b.readItem(); long ackSequence = b.readLong(); boolean rejected = b.readBoolean();
        int count = b.readVarInt();
        if (count < 0 || count > 512) throw new IllegalArgumentException("Invalid backpack slot count: " + count);
        List<ItemStack> slots = new ArrayList<>(count);
        for (int i = 0; i < count; i++) slots.add(b.readItem());
        return new BagSnapshot(id, revision, menuId, carried, slots, ackSequence, rejected);
    }
    static void requestBagSync() { CHANNEL.sendToServer(new BagSyncRequest()); }
    static void closeBagSession() { CHANNEL.sendToServer(new BagClose()); }
    private static void openBag(ServerPlayer player) {
        if (player == null) return;
        OPEN_BAG_SESSIONS.add(player.getUUID());
        syncBag(player);
    }
    private static void closeBag(ServerPlayer player) {
        if (player == null) return;
        OPEN_BAG_SESSIONS.remove(player.getUUID());
        syncBag(player);
    }
    private static String bagState(PortableBackpack.Access bag) {
        int fingerprint = 1;
        InventoryHandler handler = bag.slots();
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack stack = handler.getStackInSlot(i);
            fingerprint = 31 * fingerprint + net.minecraft.world.item.Item.getId(stack.getItem());
            fingerprint = 31 * fingerprint + stack.getCount();
            fingerprint = 31 * fingerprint + (stack.getTag() == null ? 0 : stack.getTag().hashCode());
        }
        return bag.id() + ":" + fingerprint;
    }
    private static void sendBagSnapshot(ServerPlayer player, PortableBackpack.Access bag, long ackSequence, boolean rejected) {
        List<ItemStack> slots = new ArrayList<>();
        InventoryHandler handler = bag.slots();
        for (int i = 0; i < handler.getSlots(); i++) slots.add(handler.getStackInSlot(i).copy());
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BagSnapshot(bag.id(),
            BAG_REVISIONS.getOrDefault(player.getUUID(), 0L), player.containerMenu.containerId,
            player.containerMenu.getCarried().copy(), slots, ackSequence, rejected));
        LAST_BAG_STATE.put(player.getUUID(), bagState(bag));
    }
    private static void syncBag(ServerPlayer player) {
        if (player == null) return;
        var bag = PortableBackpack.equipped(player);
        if (bag.isPresent()) sendBagSnapshot(player, bag.get(), LAST_BAG_ACTION.getOrDefault(player.getUUID(), 0L), false);
        else CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BagSnapshot(null,
            BAG_REVISIONS.getOrDefault(player.getUUID(), 0L), player.containerMenu.containerId,
            player.containerMenu.getCarried().copy(), List.of(), LAST_BAG_ACTION.getOrDefault(player.getUUID(), 0L), false));
    }
    private static void handleBagClick(ServerPlayer player, BagClick click) {
        if (player == null) return;
        var optional = PortableBackpack.equipped(player);
        if (optional.isEmpty()) { syncBag(player); return; }
        var bag = optional.get();
        InventoryHandler slots = bag.slots();
        long revision = BAG_REVISIONS.getOrDefault(player.getUUID(), 0L);
        long lastSequence = LAST_BAG_ACTION.getOrDefault(player.getUUID(), 0L);
        if (!OPEN_BAG_SESSIONS.contains(player.getUUID())
            || player.containerMenu.containerId != click.menuId || !player.containerMenu.stillValid(player)
            || !bag.id().equals(click.backpackId) || click.revision != revision
            || click.sequence <= lastSequence || click.slot < 0 || click.slot >= slots.getSlots()
            || click.button < 0 || click.button > 1) {
            sendBagSnapshot(player, bag, click.sequence, true);
            return;
        }
        LAST_BAG_ACTION.put(player.getUUID(), click.sequence);
        ItemStack held = player.containerMenu.getCarried();
        ItemStack stored = slots.getStackInSlot(click.slot);
        if (held.isEmpty() && !stored.isEmpty()) {
            int amount = click.button == 0 ? Math.min(stored.getCount(), stored.getMaxStackSize()) :
                Math.min((stored.getCount() + 1) / 2, stored.getMaxStackSize());
            player.containerMenu.setCarried(slots.extractItem(click.slot, amount, false));
        } else if (!held.isEmpty()) {
            if (stored.isEmpty() || ItemStack.isSameItemSameTags(stored, held)) {
                int amount = click.button == 0 ? held.getCount() : 1;
                ItemStack offered = held.copy(); offered.setCount(amount);
                ItemStack rest = slots.insertItem(click.slot, offered, false);
                ItemStack cursor = held.copy(); cursor.shrink(amount - rest.getCount());
                player.containerMenu.setCarried(cursor);
            } else if (click.button == 0 && slots.isItemValid(click.slot, held)
                && held.getCount() <= slots.getSlotLimit(click.slot)
                && stored.getCount() <= stored.getMaxStackSize()) {
                slots.setStackInSlot(click.slot, held.copy());
                player.containerMenu.setCarried(stored.copy());
            }
        }
        BAG_REVISIONS.put(player.getUUID(), revision + 1);
        player.containerMenu.broadcastChanges();
        sendBagSnapshot(player, bag, click.sequence, false);
    }
    private static void handleBagTransfer(ServerPlayer player, BagTransfer transfer) {
        if (player == null) return;
        var optional = PortableBackpack.equipped(player);
        if (optional.isEmpty()) { syncBag(player); return; }
        var bag = optional.get();
        long revision = BAG_REVISIONS.getOrDefault(player.getUUID(), 0L);
        long lastSequence = LAST_BAG_ACTION.getOrDefault(player.getUUID(), 0L);
        if (!OPEN_BAG_SESSIONS.contains(player.getUUID())
            || player.containerMenu.containerId != transfer.menuId || !player.containerMenu.stillValid(player)
            || !bag.id().equals(transfer.backpackId) || transfer.revision != revision
            || transfer.sequence <= lastSequence || !player.containerMenu.getCarried().isEmpty()) {
            sendBagSnapshot(player, bag, transfer.sequence, true);
            return;
        }
        LAST_BAG_ACTION.put(player.getUUID(), transfer.sequence);
        if (transfer.intoBag) PortableTransfer.fromMenu(player, transfer.slot, bag.slots());
        else PortableTransfer.intoMenu(player, transfer.slot, bag.slots());
        BAG_REVISIONS.put(player.getUUID(), revision + 1);
        sendBagSnapshot(player, bag, transfer.sequence, false);
    }
    private static void handleBagHotbarSwap(ServerPlayer player, BagHotbarSwap swap) {
        if (player == null) return;
        var optional = PortableBackpack.equipped(player);
        if (optional.isEmpty()) { syncBag(player); return; }
        var bag = optional.get();
        long revision = BAG_REVISIONS.getOrDefault(player.getUUID(),0L);
        if (!OPEN_BAG_SESSIONS.contains(player.getUUID())
            || player.containerMenu.containerId != swap.menuId || !player.containerMenu.stillValid(player)
            || !bag.id().equals(swap.backpackId) || swap.revision != revision
            || swap.sequence <= LAST_BAG_ACTION.getOrDefault(player.getUUID(),0L)
            || swap.bagSlot < 0 || swap.bagSlot >= bag.slots().getSlots()
            || swap.hotbarSlot < 0 || swap.hotbarSlot >= 9 || !player.containerMenu.getCarried().isEmpty()) {
            sendBagSnapshot(player,bag,swap.sequence,true); return;
        }
        LAST_BAG_ACTION.put(player.getUUID(),swap.sequence);
        ItemStack stored = bag.slots().getStackInSlot(swap.bagSlot).copy();
        ItemStack hotbar = player.getInventory().getItem(swap.hotbarSlot).copy();
        if ((hotbar.isEmpty() || bag.slots().isItemValid(swap.bagSlot,hotbar)
            && hotbar.getCount() <= bag.slots().getSlotLimit(swap.bagSlot))
            && stored.getCount() <= stored.getMaxStackSize()) {
            bag.slots().setStackInSlot(swap.bagSlot,hotbar);
            player.getInventory().setItem(swap.hotbarSlot,stored);
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
        BAG_REVISIONS.put(player.getUUID(),revision+1);
        sendBagSnapshot(player,bag,swap.sequence,false);
    }
    static void creativeInsert(ItemStack stack) { CHANNEL.sendToServer(new CreativeInsert(stack.copy())); }
    private static void handleCreativeInsert(ServerPlayer player, CreativeInsert insert) {
        if (player == null || !player.gameMode.isCreative() || insert.stack.isEmpty()
            || insert.stack.getCount() > 64 || insert.stack.getDamageValue() < 0
            || !insert.stack.isItemEnabled(player.level().enabledFeatures())) return;
        ItemStack offered = insert.stack.copy();
        player.getInventory().add(-1,offered);
        player.inventoryMenu.broadcastChanges();
        syncBag(player);
    }
    private static void handleBagDrag(ServerPlayer player, BagDrag drag) {
        if (player == null) return;
        var optional = PortableBackpack.equipped(player);
        if (optional.isEmpty()) { syncBag(player); return; }
        var bag = optional.get();
        long revision = BAG_REVISIONS.getOrDefault(player.getUUID(),0L);
        if (!OPEN_BAG_SESSIONS.contains(player.getUUID())
            || player.containerMenu.containerId != drag.menuId || !player.containerMenu.stillValid(player)
            || !bag.id().equals(drag.backpackId) || drag.revision != revision
            || drag.sequence <= LAST_BAG_ACTION.getOrDefault(player.getUUID(),0L)
            || drag.button < 0 || drag.button > 1 || drag.slots.length < 2
            || drag.slots.length > bag.slots().getSlots()) {
            sendBagSnapshot(player,bag,drag.sequence,true); return;
        }
        LinkedHashSet<Integer> targetSlots = new LinkedHashSet<>();
        ItemStack held = player.containerMenu.getCarried();
        if (held.isEmpty()) { sendBagSnapshot(player,bag,drag.sequence,true); return; }
        for (int slot : drag.slots) {
            if (slot < 0 || slot >= bag.slots().getSlots() || !targetSlots.add(slot)) {
                sendBagSnapshot(player,bag,drag.sequence,true); return;
            }
        }
        LAST_BAG_ACTION.put(player.getUUID(),drag.sequence);
        int each = drag.button == 1 ? 1 : held.getCount() / targetSlots.size();
        ItemStack cursor = held.copy();
        for (int slot : targetSlots) {
            if (cursor.isEmpty() || each <= 0) break;
            ItemStack offered = cursor.copy(); offered.setCount(Math.min(each,cursor.getCount()));
            ItemStack remainder = bag.slots().insertItem(slot,offered,false);
            cursor.shrink(offered.getCount()-remainder.getCount());
        }
        player.containerMenu.setCarried(cursor);
        BAG_REVISIONS.put(player.getUUID(),revision+1);
        player.containerMenu.broadcastChanges();
        sendBagSnapshot(player,bag,drag.sequence,false);
    }
    static void clickCurio(String type,int index,int button) { CHANNEL.sendToServer(new CurioClick(type,index,button)); }
    static void clickEquipment(int row,int button) { CHANNEL.sendToServer(new EquipmentClick(row,button)); }
    public static ItemStack insertOverflow(ServerPlayer player, ItemStack input) {
        return PortableBackpack.insert(player, input);
    }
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
            if (!held.isEmpty() && !CuriosSlotPolicy.valid(click.type, held)) return;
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
            syncBag(player);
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
    static void send(Kind kind) { CHANNEL.sendToServer(new Action(kind)); }
    static void handle(ServerPlayer player, Action action) {
        if (player==null || !(player.containerMenu instanceof InventoryMenu || player.containerMenu instanceof BackpackContainer)
            || !player.containerMenu.stillValid(player)) return;
        var equipped = player.containerMenu instanceof BackpackContainer
            ? Optional.<PortableBackpack.Access>empty() : PortableBackpack.equipped(player);
        List<Slot> slots = selected(player);
        switch(action.kind) {
            case SORT -> {
                if (equipped.isPresent()) sortBag(equipped.get().slots());
                else sort(player,slots);
            }
            case STACK -> {
                if (equipped.isPresent()) quickStackBag(player,equipped.get().slots());
                else quickStack(player,slots);
            }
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
        if (equipped.isPresent()) {
            BAG_REVISIONS.merge(player.getUUID(), 1L, Long::sum);
            sendBagSnapshot(player,equipped.get(),LAST_BAG_ACTION.getOrDefault(player.getUUID(),0L),false);
        }
    }
    private static void sortBag(InventoryHandler bag) {
        List<ItemStack> entries = new ArrayList<>();
        for (int i = 0; i < bag.getSlots(); i++) {
            ItemStack stack = bag.getStackInSlot(i);
            if (!stack.isEmpty()) entries.add(stack.copy());
        }
        entries.sort(Comparator.comparing((ItemStack s)->BuiltInRegistries.ITEM.getKey(s.getItem()).toString())
            .thenComparing(s->s.getTag()==null?"":s.getTag().toString()));
        List<ItemStack> arranged = new ArrayList<>();
        for (int i = 0; i < bag.getSlots(); i++) arranged.add(ItemStack.EMPTY);
        for (ItemStack entry : entries) {
            int remaining = entry.getCount();
            for (int i = 0; i < arranged.size() && remaining > 0; i++) {
                ItemStack current = arranged.get(i);
                if (!bag.isItemValid(i,entry) || !current.isEmpty() && !ItemStack.isSameItemSameTags(current,entry)) continue;
                int limit = Math.min(bag.getSlotLimit(i),entry.getMaxStackSize());
                int move = Math.min(remaining,limit-current.getCount());
                if (move <= 0) continue;
                ItemStack next = current.isEmpty() ? entry.copy() : current.copy();
                if (current.isEmpty()) next.setCount(move); else next.grow(move);
                arranged.set(i,next);
                remaining -= move;
            }
            if (remaining > 0) return;
        }
        for (int i = 0; i < arranged.size(); i++) bag.setStackInSlot(i,arranged.get(i));
    }
    private static void quickStackBag(ServerPlayer player, InventoryHandler bag) {
        BlockPos center = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6,-3,-6),center.offset(6,3,6))) {
            if (!player.level().hasChunkAt(pos)) continue;
            var entity = player.level().getBlockEntity(pos);
            if (!(entity instanceof ChestBlockEntity || entity instanceof BarrelBlockEntity)
                || !(entity instanceof Container target) || !target.stillValid(player)
                || entity.saveWithoutMetadata().contains("Lock")) continue;
            for (int slot = 0; slot < bag.getSlots(); slot++) {
                ItemStack source = bag.getStackInSlot(slot).copy();
                if (source.isEmpty()) continue;
                for (int i = 0; i < target.getContainerSize() && !source.isEmpty(); i++) {
                    ItemStack dest = target.getItem(i);
                    if (dest.isEmpty() || !ItemStack.isSameItemSameTags(source,dest) || !target.canPlaceItem(i,source)) continue;
                    int moved = Math.min(source.getCount(),Math.min(dest.getMaxStackSize(),target.getMaxStackSize())-dest.getCount());
                    if (moved <= 0) continue;
                    ItemStack updated = dest.copy(); updated.grow(moved);
                    target.setItem(i,updated); target.setChanged(); source.shrink(moved);
                }
                bag.setStackInSlot(slot,source);
            }
        }
    }
    static List<Slot> selected(ServerPlayer player) {
        List<Slot> result=new ArrayList<>();
        AbstractContainerMenu menu=player.containerMenu;
        for(int i=0;i<menu.slots.size();i++) {
            Slot slot=menu.slots.get(i);
            if(menu instanceof BackpackContainer backpack && backpack.isStorageInventorySlot(i)) result.add(slot);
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
        if(e.getEntity() instanceof ServerPlayer p) {
            OPEN_BAG_SESSIONS.remove(p.getUUID());
            if (!(p.containerMenu instanceof BackpackContainer)) TRASH.remove(p.getUUID());
        }
    }
    @SubscribeEvent public void loggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) {
            TRASH.remove(p.getUUID());
            BAG_REVISIONS.remove(p.getUUID());
            LAST_BAG_ACTION.remove(p.getUUID());
            LAST_BAG_STATE.remove(p.getUUID());
            OPEN_BAG_SESSIONS.remove(p.getUUID());
        }
    }
    @SubscribeEvent public void bagChanged(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
            || player.tickCount % 20 != 0) return;
        var bag = PortableBackpack.equipped(player);
        if (bag.isEmpty()) {
            if (LAST_BAG_STATE.remove(player.getUUID()) != null) syncBag(player);
            return;
        }
        String state = bagState(bag.get());
        if (!state.equals(LAST_BAG_STATE.get(player.getUUID()))) {
            BAG_REVISIONS.merge(player.getUUID(), 1L, Long::sum);
            sendBagSnapshot(player, bag.get(), LAST_BAG_ACTION.getOrDefault(player.getUUID(), 0L), false);
        }
    }
}
