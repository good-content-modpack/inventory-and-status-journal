package com.goodcontent.statusjournal.mixin;

import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EditBox.class)
public interface EditBoxStyleAccessor {
    @Accessor("bordered")
    boolean statusjournal$isBordered();

    @Accessor("textColor")
    int statusjournal$getTextColor();
}
