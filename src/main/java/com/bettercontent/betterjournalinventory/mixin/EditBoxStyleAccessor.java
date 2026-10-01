package com.bettercontent.betterjournalinventory.mixin;

import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EditBox.class)
public interface EditBoxStyleAccessor {
    @Accessor("bordered")
    boolean betterjournalinventory$isBordered();

    @Accessor("textColor")
    int betterjournalinventory$getTextColor();
}
