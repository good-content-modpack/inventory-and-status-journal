package com.goodcontent.statusjournal.presentation;

import com.goodcontent.statusjournal.JournalPresentationConfig;
import com.goodcontent.statusjournal.JournalPalette;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Render scope only. Finally restores even when a third-party renderer throws. */
public final class ContainerThemeContext {
    private static final ThreadLocal<State> CURRENT=new ThreadLocal<>();
    private static final class State {
        int tooltips;
        final AbstractContainerScreen<?> screen;
        SlotLabelIndex slotLabels;
        State(AbstractContainerScreen<?> screen) { this.screen = screen; }
        SlotLabelIndex slots() {
            if (slotLabels == null) {
                slotLabels = new SlotLabelIndex();
                for (var slot : screen.getMenu().slots) slotLabels.add(slot.x, slot.y);
            }
            return slotLabels;
        }
    }
    private ContainerThemeContext(){}
    public static void render(Screen screen,Runnable nativeRender){
        State previous=CURRENT.get();
        if(screen instanceof AbstractContainerScreen<?> container && (com.goodcontent.statusjournal.JournalClient.owned(screen) || JournalPresentationConfig.ENABLED.get()))CURRENT.set(new State(container));else CURRENT.remove();
        try{com.goodcontent.statusjournal.JournalClient.withPresentationFrame(screen,nativeRender);}finally{if(previous==null)CURRENT.remove();else CURRENT.set(previous);}
    }
    public static boolean mandatory(){State s=CURRENT.get();return s!=null && com.goodcontent.statusjournal.JournalClient.owned(s.screen);}
    public static boolean active(){State s=CURRENT.get();return s!=null && s.tooltips==0;}
    public static int labelColor(int color,float x,float y){
        State s=CURRENT.get();if(s==null||s.tooltips>0)return color;
        var c=s.screen;
        if(x<c.getGuiLeft()||x>=c.getGuiLeft()+c.getXSize()||y<c.getGuiTop()||y>=c.getGuiTop()+c.getYSize())return color;
        // Mandatory GUI chrome does not give this render scope ownership of widget labels.
        for(var child:c.children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget w && w.visible && x>=w.getX() && x<w.getX()+w.getWidth() && y>=w.getY() && y<w.getY()+w.getHeight())return color;
        // Counts/overlays in actual native item cells keep their native rendering colours.
        if(s.slots().contains(x-c.getGuiLeft(),y-c.getGuiTop()))return color;
        int r=(color>>>16)&255,g=(color>>>8)&255,b=color&255;
        if(Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))>255*.08)return color;
        return JournalPalette.withAlpha((r>=96 && r<192)?JournalPalette.MUTED_TEXT:JournalPalette.TEXT, color>>>24);
    }
    public static int transformedLabelColor(int color, float x, float y, org.joml.Matrix4fc pose) {
        var point = SlotLabelIndex.screenPosition(pose, x, y);
        return labelColor(color, point.x(), point.y());
    }
    public static void tooltipBegin(){State s=CURRENT.get();if(s!=null)s.tooltips++;}
    public static void tooltipEnd(){State s=CURRENT.get();if(s!=null)s.tooltips=Math.max(0,s.tooltips-1);}
}
