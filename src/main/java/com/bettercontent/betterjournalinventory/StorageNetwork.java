package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.OutboundCountSnapshot;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Descriptor readiness and paired integer counts, never client-authored item actions. */
public final class StorageNetwork {
    private StorageNetwork() {}
    private static final ThreadLocal<AbstractContainerMenu> WIRE = new ThreadLocal<>();
    public static void beginWire(AbstractContainerMenu menu) { WIRE.remove(); if(StorageTransfers.binding(menu)!=null)WIRE.set(menu); }
    public static boolean defer(AbstractContainerMenu menu) {
        if(StorageTransfers.owner(menu)==null) for(var slot:menu.slots) {
            if(slot.container instanceof net.minecraft.world.entity.player.Inventory inventory && inventory.player instanceof ServerPlayer server) {
                if(menu instanceof net.minecraft.world.inventory.InventoryMenu)StorageTransfers.bindOwner(menu,server);
                else SurplusInstaller.install(menu,server); break;
            }
        }
        if(menu instanceof net.minecraft.world.inventory.InventoryMenu && StorageTransfers.owner(menu) instanceof ServerPlayer server) {
            var access=(JournalMenus.SurplusAccess)menu;var binding=PortableStorageAccess.binding(server);
            if(!binding.equals(access.betterjournalinventory$binding())) {
                access.betterjournalinventory$setBinding(binding,0,0);READY.remove(menu);SENT.remove(menu);WAITING.put(menu,0);
                CONFIG_SENT.remove(menu);
            }
        }
        if(StorageTransfers.owner(menu) instanceof ServerPlayer server)sendConfiguration(server,menu);
        return StorageTransfers.owner(menu) instanceof ServerPlayer && StorageTransfers.binding(menu)!=null
            && !StorageTransfers.binding(menu).equals(READY.get(menu));
    }
    private static final Map<AbstractContainerMenu,Integer> WAITING=new WeakHashMap<>();
    public static boolean timedOut(AbstractContainerMenu menu) {
        return defer(menu) && WAITING.merge(menu,1,Integer::sum)==201;
    }
    public static void endWire() { WIRE.remove(); }
    public static ItemStack wireItem(int slot,ItemStack stack) {
        AbstractContainerMenu menu=WIRE.get();
        var owner=menu==null ? null : StorageTransfers.owner(menu);
        return owner!=null && StorageTransfers.bagIndex(menu,owner,slot)>=0 ? WireStacks.normalized(stack) : stack;
    }
    public static List<ItemStack> wireItems(List<ItemStack> items) {
        var copy=new ArrayList<ItemStack>(items.size());
        for(int i=0;i<items.size();i++)copy.add(wireItem(i,items.get(i)));
        return List.copyOf(copy);
    }
    public record OpenBinding(int menu, StorageBinding binding, SurplusInstaller.Allocation allocation,
                              net.minecraft.nbt.CompoundTag upgrades, net.minecraft.nbt.CompoundTag settings) {
        public OpenBinding { java.util.Objects.requireNonNull(allocation).validate(binding); }
    }
    public record Ready(int menu, StorageBinding binding) {}
    public record Count(int slot, ItemStack identity, int quantity) {}
    public record Counts(int menu, StorageBinding binding, int state, List<Count> slots) {}
    private static final Map<AbstractContainerMenu,StorageBinding> READY=new WeakHashMap<>();
    // Weak menu ownership, detached last outbound snapshot only; never an inventory authority.
    private static final Map<AbstractContainerMenu,OutboundCountSnapshot<Count>> SENT=new WeakHashMap<>();
    private static final Map<AbstractContainerMenu,String> CONFIG_SENT=new WeakHashMap<>();
    public static void register() {
        JournalUi.CHANNEL.messageBuilder(OpenBinding.class,2,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((p,b)->{b.writeVarInt(p.menu);p.binding.write(b);
                b.writeVarInt(p.allocation.start());b.writeVarInt(p.allocation.first());b.writeVarInt(p.allocation.count());b.writeBoolean(p.allocation.nativeOwnBag());
                b.writeNbt(p.upgrades);b.writeNbt(p.settings);})
            .decoder(b->new OpenBinding(b.readVarInt(),StorageBinding.read(b),
                new SurplusInstaller.Allocation(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean()),
                java.util.Objects.requireNonNull(b.readNbt()),java.util.Objects.requireNonNull(b.readNbt())))
            .consumerMainThread((p,c)->{StorageClientNetwork.open(p);c.get().setPacketHandled(true);}).add();
        JournalUi.CHANNEL.messageBuilder(Ready.class,3,NetworkDirection.PLAY_TO_SERVER)
            .encoder((p,b)->{b.writeVarInt(p.menu);p.binding.write(b);})
            .decoder(b->new Ready(b.readVarInt(),StorageBinding.read(b)))
            .consumerMainThread((p,c)->{
                ServerPlayer player=c.get().getSender();
                AbstractContainerMenu menu=player==null ? null : p.menu==0 ? player.inventoryMenu : player.containerMenu;
                if(menu!=null && menu.containerId==p.menu && p.binding.equals(StorageTransfers.binding(menu))
                    && p.binding.equals(PortableStorageAccess.binding(player)) && !p.binding.equals(READY.get(menu))) {
                    READY.put(menu,p.binding);SENT.remove(menu);
                    menu.broadcastFullState(); // Initial synchronization after descriptor readiness only.
                }
                c.get().setPacketHandled(true);
            }).add();
        JournalUi.CHANNEL.messageBuilder(Counts.class,4,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(StorageNetwork::writeCounts).decoder(StorageNetwork::readCounts)
            .consumerMainThread((p,c)->{StorageClientNetwork.counts(p);c.get().setPacketHandled(true);}).add();
    }
    public static void opened(ServerPlayer player) {
        var menu=player.containerMenu;var binding=StorageTransfers.binding(menu);
        if(binding!=null) { WAITING.put(menu,0); sendConfiguration(player,menu); }
    }
    private static void sendConfiguration(ServerPlayer player,AbstractContainerMenu menu) {
        StorageBinding binding=StorageTransfers.binding(menu);
        if(binding==null || !binding.equals(PortableStorageAccess.binding(player)))return;
        var allocation=SurplusInstaller.allocation(menu,player,binding);
        var config=NativeStorageConfiguration.capture(player,binding);
        String fingerprint;
        try { fingerprint=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
            .digest((binding.toString()+"|"+allocation+"|"+config.upgrades()+"|"+config.settings()).getBytes(java.nio.charset.StandardCharsets.UTF_8))); }
        catch(java.security.NoSuchAlgorithmException exception){throw new IllegalStateException(exception);}
        if(fingerprint.equals(CONFIG_SENT.get(menu)))return;
        CONFIG_SENT.put(menu,fingerprint);
        JournalUi.CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new OpenBinding(menu.containerId,binding,allocation,config.upgrades(),config.settings()));
    }
    public static void sendCounts(AbstractContainerMenu menu) {
        if(!(StorageTransfers.owner(menu) instanceof ServerPlayer player))return;
        StorageBinding binding=StorageTransfers.binding(menu);
        if(binding==null || !binding.equals(READY.get(menu)) || !binding.equals(PortableStorageAccess.binding(player)))return;
        int state=menu.getStateId();
        var slots=new ArrayList<Count>();
        for(int i=0;i<menu.slots.size();i++) if(StorageTransfers.bagIndex(menu,player,i)>=0 && StorageTransfers.bagIndex(menu,player,i)<binding.capacity()) {
            ItemStack item=menu.slots.get(i).getItem();
            ItemStack identity=item.copy();if(!identity.isEmpty())identity.setCount(Math.min(identity.getCount(),identity.getMaxStackSize()));
            slots.add(new Count(i,identity,item.getCount()));
        }
        // Correct native click prediction can change real contents without advancing the vanilla
        // state ID. Compare the complete existing payload before dedup, including binding/config.
        // ItemStack.copy detaches native tag/serialized capabilities; matches uses native item,
        // bounded identity count, structural tag and Forge capability compatibility, not equals.
        // Full native tags can conservatively resend when an item's share tag is unchanged. We
        // keep the existing writeItem/readItem semantics, never invent capability serialization.
        var snapshot=OutboundCountSnapshot.capture(binding,CONFIG_SENT.get(menu),state,slots,
            c->new Count(c.slot(),c.identity().copy(),c.quantity()));
        if(snapshot.sameAs(SENT.get(menu),Count::slot,Count::quantity,
            (a,b)->ItemStack.matches(a.identity(),b.identity())))return;
        SENT.put(menu,snapshot);
        JournalUi.CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new Counts(menu.containerId,binding,state,List.copyOf(slots)));
    }
    private static void writeCounts(Counts p,FriendlyByteBuf b) {
        b.writeVarInt(p.menu);p.binding.write(b);b.writeVarInt(p.state);b.writeVarInt(p.slots.size());
        for(Count c:p.slots){b.writeVarInt(c.slot);b.writeItem(c.identity);b.writeVarInt(c.quantity);}
    }
    private static Counts readCounts(FriendlyByteBuf b) {
        int menu=b.readVarInt();StorageBinding binding=StorageBinding.read(b);int state=b.readVarInt(),n=b.readVarInt();
        // One pair per exact menu ID, not per unique bag index: a same-bag native menu can expose
        // all N native cells AND the existing 27 player-main aliases. Never allocate from capacity alone.
        if(n<0 || (long)n>(long)binding.capacity()+27L || n>b.readableBytes()/3)
            throw new IllegalArgumentException("invalid count metadata length");
        var slots=new ArrayList<Count>(n);
        var seen=new java.util.HashSet<Integer>();
        for(int i=0;i<n;i++){
            int slot=b.readVarInt();ItemStack item=b.readItem();int count=b.readVarInt();
            if(slot<0 || !seen.add(slot) || count<0 || (item.isEmpty() && count!=0))
                throw new IllegalArgumentException("invalid or duplicate native count metadata slot");
            slots.add(new Count(slot,item,count));
        }
        return new Counts(menu,binding,state,List.copyOf(slots));
    }
}
