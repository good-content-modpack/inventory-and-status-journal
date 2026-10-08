package com.bettercontent.betterjournalinventory;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;

/** Server-authored identity of one portable storage generation; contains no item cache. */
public record StorageBinding(int schema, UUID bagId, long revision, int capacity) {
    public static final int SCHEMA = 1;
    public StorageBinding {
        if (schema != SCHEMA || revision < 0 || capacity < 0 || (bagId == null && capacity != 0))
            throw new IllegalArgumentException("invalid storage binding");
    }
    public void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(schema); buffer.writeBoolean(bagId != null);
        if (bagId != null) buffer.writeUUID(bagId);
        buffer.writeVarLong(revision); buffer.writeVarInt(capacity);
    }
    public static StorageBinding read(FriendlyByteBuf buffer) {
        int schema = buffer.readVarInt(); UUID id = buffer.readBoolean() ? buffer.readUUID() : null;
        return new StorageBinding(schema, id, buffer.readVarLong(), buffer.readVarInt());
    }
    public int bagStart() { return 14; }
    public int armorStart() { return Math.addExact(bagStart(), capacity); }
    public int offhandSlot() { return armorStart() + 4; }
    public int curiosStart() { return offhandSlot() + 1; }
    public int menuSize() { return curiosStart() + 24; }
}
