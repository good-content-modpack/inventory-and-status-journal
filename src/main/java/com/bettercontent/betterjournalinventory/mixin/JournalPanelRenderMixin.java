package com.bettercontent.betterjournalinventory.mixin;

import com.bettercontent.betterjournalinventory.JournalClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Modal record decoration precedes native carried stacks and tooltips. No slot/input mutation. */
@Mixin(AbstractContainerScreen.class)
public abstract class JournalPanelRenderMixin {
    @Inject(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V",shift=At.Shift.AFTER))
    private void journal$panel(GuiGraphics graphics,int mouseX,int mouseY,float delta,CallbackInfo callback){
        var screen=(AbstractContainerScreen<?>)(Object)this;
        graphics.pose().pushPose();
        try{graphics.pose().translate(-screen.getGuiLeft(),-screen.getGuiTop(),0);JournalClient.renderPersistentPanels(screen,graphics);}
        finally{graphics.pose().popPose();}
    }
}
