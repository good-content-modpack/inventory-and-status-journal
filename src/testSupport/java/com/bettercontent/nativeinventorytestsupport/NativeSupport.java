package com.bettercontent.nativeinventorytestsupport;

import com.google.gson.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;

/** Isolated disposable-fixture utilities. Never shipped with presentation. */
@Mod("better_native_inventory_test_support")
public final class NativeSupport {
    public static final Gson JSON=new Gson();
    public static final String PREFIX="bc.native.inventory.";
    public static String property(String name){return System.getProperty(PREFIX+name,"");}
    public static Path root(){Path p=Path.of(property("dir"));require(p.isAbsolute(),"absolute fixture root required");return p;}
    public static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
    public static void atomic(Path path,JsonElement value)throws Exception{
        Files.createDirectories(path.getParent());Path temporary=path.resolveSibling(path.getFileName()+".new");
        Files.writeString(temporary,JSON.toJson(value));Files.move(temporary,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
    public static JsonObject read(Path path)throws Exception{
        require(Files.isRegularFile(path)&&Files.size(path)<=4*1024*1024,"missing/oversized fixture message");return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
    public static String canonical(Tag tag){
        if(tag instanceof CompoundTag c){List<String> out=new ArrayList<>();for(String k:new TreeSet<>(c.getAllKeys()))out.add(JSON.toJson(k)+":"+canonical(c.get(k)));return "{"+String.join(",",out)+"}";}
        if(tag instanceof ListTag l){List<String> out=new ArrayList<>();for(Tag t:l)out.add(canonical(t));return "["+String.join(",",out)+"]";}return tag.toString();
    }
    public static JsonObject stack(ItemStack item){
        // FriendlyByteBuf writes only false for isEmpty(): tags on a shared EMPTY
        // singleton are not wire data or stored items. Never normalize nonempty NBT.
        JsonObject v=new JsonObject();v.addProperty("item",item.isEmpty()?"minecraft:air":BuiltInRegistries.ITEM.getKey(item.getItem()).toString());v.addProperty("count",item.isEmpty()?0:item.getCount());
        v.addProperty("nbt",item.isEmpty()||item.getTag()==null?"":canonical(item.getTag()));return v;
    }
    public static JsonObject snapshot(AbstractContainerMenu menu){
        JsonObject result=new JsonObject();result.addProperty("menu_id",menu.containerId);result.addProperty("menu_class",menu.getClass().getName());
        JsonArray slots=new JsonArray();for(var slot:menu.slots){JsonObject value=stack(slot.getItem());value.addProperty("index",slot.index);slots.add(value);}result.add("slots",slots);result.add("cursor",stack(menu.getCarried()));return result;
    }
    public static String key(ItemStack stack){ItemStack copy=stack.copy();copy.setCount(1);return BuiltInRegistries.ITEM.getKey(stack.getItem())+"|"+canonical(copy.save(new CompoundTag()));}
    public static net.minecraft.world.item.Item item(String id){ResourceLocation key=new ResourceLocation(id);require(BuiltInRegistries.ITEM.containsKey(key),"missing item "+id);return BuiltInRegistries.ITEM.get(key);}
}
