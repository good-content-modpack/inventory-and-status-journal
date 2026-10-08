package com.bettercontent.betterjournalinventory.presentation;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import java.util.HashSet;

/** Private generated resources, never overrides the original texture identity. */
@Mod.EventBusSubscriber(modid="better_journal_inventory",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class GuiTextureThemeCache {
    private static final long BUDGET=64L*1024*1024;
    private record Entry(ResourceLocation generated,long bytes){}
    private static final LinkedHashMap<ResourceLocation,Entry> CACHE=new LinkedHashMap<>(16,.75f,true);
    private static final HashSet<ResourceLocation> SKIP=new HashSet<>();
    private static long bytes,generation,serial;
    private GuiTextureThemeCache(){}
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event){
        event.registerReloadListener((ResourceManagerReloadListener)manager->Minecraft.getInstance().execute(GuiTextureThemeCache::clear));
    }
    public static void clear(){
        var manager=Minecraft.getInstance().getTextureManager();
        for(Entry e:CACHE.values())manager.release(e.generated());
        CACHE.clear();SKIP.clear();bytes=0;generation++;
    }
    public static ResourceLocation substitute(ResourceLocation original){
        if(!ContainerThemeContext.active() || !NeutralGuiTheme.eligible(original.getPath()))return original;
        var mc=Minecraft.getInstance();if(!mc.isSameThread() || SKIP.contains(original))return original;
        Entry existing=CACHE.get(original);if(existing!=null)return existing.generated();
        NativeImage transformed=null;
        try{
            // Metadata may describe animated or otherwise special textures; do not flatten it.
            if(mc.getResourceManager().getResource(new ResourceLocation(original.getNamespace(),original.getPath()+".mcmeta")).isPresent()){SKIP.add(original);return original;}
            var resource=mc.getResourceManager().getResource(original);
            if(resource.isEmpty()){SKIP.add(original);return original;}
            byte[] encoded;
            try(var stream=resource.get().open()){encoded=stream.readNBytes(16*1024*1024+1);}
            if(encoded.length<24||encoded.length>16*1024*1024||ByteBuffer.wrap(encoded).getLong()!=0x89504e470d0a1a0aL){SKIP.add(original);return original;}
            int width=ByteBuffer.wrap(encoded,16,4).getInt(),height=ByteBuffer.wrap(encoded,20,4).getInt();
            if(width<1||height<1||width>4096||height>4096){SKIP.add(original);return original;}
            long size=(long)width*height*4;
            if(size>BUDGET){SKIP.add(original);return original;}
            try(var source=NativeImage.read(new ByteArrayInputStream(encoded))){
                if(source.getWidth()!=width||source.getHeight()!=height){SKIP.add(original);return original;}
                transformed=new NativeImage(width,height,true);
                for(int y=0;y<height;y++)for(int x=0;x<width;x++)transformed.setPixelRGBA(x,y,NeutralGuiTheme.transform(source.getPixelRGBA(x,y)));
            }
            while(bytes+size>BUDGET&&!CACHE.isEmpty()){
                var it=CACHE.entrySet().iterator();Entry oldest=it.next().getValue();it.remove();bytes-=oldest.bytes();mc.getTextureManager().release(oldest.generated());
            }
            ResourceLocation generated=new ResourceLocation("better_journal_inventory","generated/gui/"+generation+"/"+(serial++));
            mc.getTextureManager().register(generated,new DynamicTexture(transformed));transformed=null;
            CACHE.put(original,new Entry(generated,size));bytes+=size;return generated;
        }catch(Exception failure){SKIP.add(original);return original;}
        finally{if(transformed!=null)transformed.close();}
    }
}
