package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.StorageClientNetwork;
import dev.emi.emi.network.FillRecipeC2SPacket;
import dev.emi.emi.platform.forge.EmiPacketHandler;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.network.simple.SimpleChannel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Read-only intent observation at Forge's actual outbound typed-message boundary. */
@Mixin(value=SimpleChannel.class, remap=false)
public abstract class StorageEmiPacketIntentMixin {
    @Inject(method="sendToServer(Ljava/lang/Object;)V", at=@At("HEAD"), remap=false)
    private void betterjournalinventory$observeEmiFill(Object message, CallbackInfo ci) {
        if(!ModList.get().isLoaded("emi") || !Minecraft.getInstance().isSameThread()
            || !(message instanceof FillRecipeC2SPacket fill)
            || message.getClass()!=FillRecipeC2SPacket.class || (Object)this!=EmiPacketHandler.CHANNEL)return;
        FriendlyByteBuf observation=null;
        try {
            observation=new FriendlyByteBuf(Unpooled.buffer(128,1_048_576));
            // Pinned EMI 8081375: public write starts with writeInt(syncId), then writeByte(action).
            // Use its own codec, never private fields or a guessed slot/payload schema.
            fill.write(observation);
            if(observation.readableBytes()<Integer.BYTES)return;
            StorageClientNetwork.noteEmiPacketIntent(observation.readInt());
        } catch(RuntimeException ignored) {
            // Fail open for the original native send, including serializer/capacity failures.
            // This non-cancellable observer neither changes the message nor sends a replacement.
        } finally {
            if(observation!=null)observation.release();
        }
    }
}
