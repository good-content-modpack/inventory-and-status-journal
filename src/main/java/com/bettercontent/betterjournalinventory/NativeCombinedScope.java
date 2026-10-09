package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.mixin.NativeBackpackContextAccess;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;

/** The only native context augmented by the combined view. Nested/block/ordinary opens stay native. */
public final class NativeCombinedScope {
    private NativeCombinedScope() { }
    public static boolean matches(BackpackContext context) {
        return context != null && context.getClass() == BackpackContext.Item.class
            && context.wasOpenFromInventory() && context.getBackpackSlotIndex() == 0
            && context instanceof NativeBackpackContextAccess access
            && "curios".equals(access.journal$handlerName())
            && "better_backpack".equals(access.journal$identifier());
    }
}
