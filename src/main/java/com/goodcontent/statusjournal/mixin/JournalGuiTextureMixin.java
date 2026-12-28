package com.goodcontent.statusjournal.mixin;

import com.goodcontent.statusjournal.presentation.GuiTextureThemeCache;
import com.goodcontent.statusjournal.presentation.ContainerThemeContext;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native UVs and geometry are unchanged; only the private texture resource differs. */
@Mixin(GuiGraphics.class)
public abstract class JournalGuiTextureMixin {
    // Accelerated Rendering may bypass innerBlit while batching. Substitute before that native optimization.
    @ModifyVariable(method="blit(Lnet/minecraft/resources/ResourceLocation;IIIIIIIFFII)V",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private ResourceLocation journal$beforeBatch(ResourceLocation original){return GuiTextureThemeCache.substitute(original);}
    @ModifyVariable(method={"innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFF)V","innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFFFFFF)V"},at=@At("HEAD"),argsOnly=true,ordinal=0)
    private ResourceLocation journal$texture(ResourceLocation original){return GuiTextureThemeCache.substitute(original);}
    // Float-coordinate overload is added by Forge, not a mapped vanilla method.
    @ModifyVariable(method="drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;FFIZ)I",at=@At("HEAD"),argsOnly=true,ordinal=0,remap=false)
    private int journal$label(int color,net.minecraft.client.gui.Font font,net.minecraft.util.FormattedCharSequence text,float x,float y,int original,boolean shadow){
        return journal$colorAt(color, x, y);
    }
    @ModifyVariable(method="drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;FFIZ)I",at=@At("HEAD"),argsOnly=true,ordinal=0,remap=false)
    private int journal$stringLabel(int color,net.minecraft.client.gui.Font font,String text,float x,float y,int original,boolean shadow){
        return journal$colorAt(color, x, y);
    }
    @Unique private int journal$colorAt(int color, float x, float y) {
        if (!ContainerThemeContext.active()) return color;
        var graphics = (GuiGraphics) (Object) this;
        return ContainerThemeContext.transformedLabelColor(color, x, y, graphics.pose().last().pose());
    }
    @Inject(method="renderTooltipInternal",at=@At("HEAD"))
    private void journal$tooltipBegin(CallbackInfo callback){ContainerThemeContext.tooltipBegin();}
    @Inject(method="renderTooltipInternal",at=@At("RETURN"))
    private void journal$tooltipEnd(CallbackInfo callback){ContainerThemeContext.tooltipEnd();}
}
