package com.goodcontent.statusjournal.presentation;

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
import java.util.HashMap;
import java.util.HashSet;

/** Private generated resources, never overrides the original texture identity. */
@Mod.EventBusSubscriber(modid="status_journal",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class GuiTextureThemeCache {
    private record Key(ResourceLocation original, boolean mandatory){}
    private static final TextureThemeBudget BUDGET=new TextureThemeBudget();
    private static final HashMap<Key,ResourceLocation> CACHE=new HashMap<>();
    private static final HashSet<Key> SKIP=new HashSet<>();
    private static long generation,serial;
    private GuiTextureThemeCache(){}
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event){
        event.registerReloadListener((ResourceManagerReloadListener)manager->Minecraft.getInstance().execute(GuiTextureThemeCache::clear));
    }
    public static void clear(){
        var manager=Minecraft.getInstance().getTextureManager();
        for(ResourceLocation id:CACHE.values())manager.release(id);
        CACHE.clear();SKIP.clear();BUDGET.reset();generation++;
    }
    public static ResourceLocation substitute(ResourceLocation original){
        if(!ContainerThemeContext.active() || !NeutralGuiTheme.eligible(original.getPath()))return original;
        var key=new Key(original,ContainerThemeContext.mandatory());
        var mc=Minecraft.getInstance();if(!mc.isSameThread() || SKIP.contains(key))return original;
        ResourceLocation existing=CACHE.get(key);if(existing!=null)return existing;
        var mask=key.mandatory() ? InventoryBackgroundMasks.find(original.toString()) : null;
        if(key.mandatory() && mask==null){SKIP.add(key);return original;}
        NativeImage transformed=null;
        try{
            // Metadata may describe animated or otherwise special textures; do not flatten it.
            if(mc.getResourceManager().getResource(new ResourceLocation(original.getNamespace(),original.getPath()+".mcmeta")).isPresent()){SKIP.add(key);return original;}
            var resource=mc.getResourceManager().getResource(original);
            if(resource.isEmpty()){SKIP.add(key);return original;}
            byte[] encoded;
            try(var stream=resource.get().open()){encoded=stream.readNBytes(16*1024*1024+1);}
            if(encoded.length<24||encoded.length>16*1024*1024||ByteBuffer.wrap(encoded).getLong()!=0x89504e470d0a1a0aL){SKIP.add(key);return original;}
            int width=ByteBuffer.wrap(encoded,16,4).getInt(),height=ByteBuffer.wrap(encoded,20,4).getInt();
            if(width<1||height<1||width>4096||height>4096){SKIP.add(key);return original;}
            if (mask!=null && (width!=256 || height!=256)) {
                com.mojang.logging.LogUtils.getLogger().warn("Journal cannot safely theme replacement GUI {} of size {}x{}; retaining native texture",original,width,height);
                SKIP.add(key); return original;
            }
            long size=(long)width*height*4;
            if(!BUDGET.fits(key.mandatory(),size)){SKIP.add(key);return original;}
            try(var source=NativeImage.read(new ByteArrayInputStream(encoded))){
                if(source.getWidth()!=width||source.getHeight()!=height){SKIP.add(key);return original;}
                transformed=new NativeImage(width,height,true);
                for(int y=0;y<height;y++)for(int x=0;x<width;x++){
                    int pixel=source.getPixelRGBA(x,y);
                    transformed.setPixelRGBA(x,y,mask!=null ? mask.transform(x,y,pixel) : NeutralGuiTheme.transform(pixel));
                }
            }
            ResourceLocation generated=new ResourceLocation("status_journal","generated/gui/"+generation+"/"+(serial++));
            mc.getTextureManager().register(generated,new DynamicTexture(transformed));transformed=null;
            BUDGET.record(key.mandatory(),size);
            CACHE.put(key,generated);return generated;
        }catch(Exception failure){SKIP.add(key);return original;}
        finally{if(transformed!=null)transformed.close();}
    }
}
