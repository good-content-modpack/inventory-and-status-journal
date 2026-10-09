package com.bettercontent.betterjournalinventory.mixin;

import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = BackpackContext.Item.class, remap = false)
public interface NativeBackpackContextAccess {
    @Accessor("handlerName") String journal$handlerName();
    @Accessor("identifier") String journal$identifier();
}
