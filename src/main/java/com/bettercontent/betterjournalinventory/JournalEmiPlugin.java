package com.bettercontent.betterjournalinventory;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.widget.Bounds;

/** Presentation exclusion only. EMI's native handlers own every fill and transfer. */
@EmiEntrypoint
public final class JournalEmiPlugin implements EmiPlugin {
    @Override public void register(EmiRegistry registry){
        registry.addGenericExclusionArea((screen,consumer)->{
            var r=JournalClient.panelBounds(screen);
            if(r.width>0 && r.height>0)consumer.accept(new Bounds(r.x,r.y,r.width,r.height));
        });
    }
}
